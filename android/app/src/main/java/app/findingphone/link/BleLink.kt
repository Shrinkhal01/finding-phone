package app.findingphone.link

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothGattServer
import android.bluetooth.BluetoothGattServerCallback
import android.bluetooth.BluetoothGattService
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.AdvertiseCallback
import android.bluetooth.le.AdvertiseData
import android.bluetooth.le.AdvertiseSettings
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.ParcelUuid
import java.util.UUID

/**
 * The phone's side of protocol.md: broadcasts the tag, serves challenge, command and status.
 * Android calls the callbacks on its own threads, so every callback hands its work to the main thread
 * at once; after that, all state is touched from the main thread only.
 * A command is answered as soon as its signature is checked, and only then carried out, so a slow or
 * failing ring can never leave the Mac waiting. Needs the Bluetooth permissions before [start].
 * Accepted commands go to [onCommand]. [onAdvertising] reports whether the broadcast really runs.
 */
@SuppressLint("MissingPermission") // the service starts this only after the permissions are granted
class BleLink(
    private val context: Context,
    key: ByteArray,
    private val isRinging: () -> Boolean,
    private val onCommand: (Command) -> Unit,
    private val onAdvertising: (Boolean) -> Unit,
    private val onSilentLink: () -> Unit,
) {
    private val handler = Handler(Looper.getMainLooper())
    private val manager = context.getSystemService(BluetoothManager::class.java)
    private var server: BluetoothGattServer? = null
    var key: ByteArray = key
        private set
    private val connections = ConnectionRegistry(key)
    private val dropTimers = HashMap<String, Runnable>()
    private var started = false

    /** True while the phone is meant to be reachable (started and not idle). */
    val active: Boolean get() = started
    private lateinit var statusChar: BluetoothGattCharacteristic

    private var currentAdvertise: Advertise? = null
    private var advertiseFailures = 0
    private val retryAdvertise = Runnable { if (started) advertise() }

    private val silenceTimers = HashMap<String, Runnable>()
    private var pendingStart: Runnable? = null

    /** True once the broadcast has really started. */
    var advertising = false
        private set

    private fun onMain(what: String, block: () -> Unit) {
        handler.post { runGuarded(what, BleLog::add, block) }
    }

    fun start() {
        if (started) return
        val adapter = manager.adapter ?: return
        if (!adapter.isEnabled) return
        started = true
        BleLog.add("starting")
        // A server closed a moment ago may not be gone from the Bluetooth stack yet; its entries would collide.
        val wait = CLOSE_SETTLE_MS - (SystemClock.elapsedRealtime() - lastClosedAt)
        val go = Runnable {
            pendingStart = null
            if (!started) return@Runnable
            if (server == null) openServer()
            advertise()
        }
        if (server == null && wait > 0) {
            BleLog.add("waiting ${wait} ms for the old Bluetooth server to close")
            pendingStart = go
            handler.postDelayed(go, wait)
        } else {
            go.run()
        }
    }

    /**
     * Stops broadcasting and drops every Mac but keeps the Bluetooth service registered. Registering it
     * again moves its entries, and a Mac that remembers the old ones then talks to nothing.
     */
    fun idle() {
        if (!started) return
        started = false
        BleLog.add("idle: not broadcasting, service kept")
        stopBroadcast()
        dropAll()
    }

    /** A new pairing: new tag and new secret, same registered service. */
    fun rekey(newKey: ByteArray) {
        if (key.contentEquals(newKey)) return
        BleLog.add("new pairing key, service kept")
        key = newKey
        connections.rekey(newKey)
        dropAll()
        if (started) advertise()
    }

    private fun stopBroadcast() {
        handler.removeCallbacks(retryAdvertise)
        currentAdvertise?.let { manager.adapter?.bluetoothLeAdvertiser?.stopAdvertising(it) }
        currentAdvertise = null
        advertising = false
    }

    private fun dropAll() {
        dropTimers.values.forEach(handler::removeCallbacks)
        dropTimers.clear()
        silenceTimers.values.forEach(handler::removeCallbacks)
        silenceTimers.clear()
        connections.clear()
        manager.getConnectedDevices(BluetoothProfile.GATT_SERVER).forEach { server?.cancelConnection(it) }
    }

    fun stop() {
        if (!started && server == null) return
        started = false
        BleLog.add("stopping")
        pendingStart?.let(handler::removeCallbacks)
        pendingStart = null
        stopBroadcast()
        dropTimers.values.forEach(handler::removeCallbacks)
        dropTimers.clear()
        silenceTimers.values.forEach(handler::removeCallbacks)
        silenceTimers.clear()
        connections.clear()
        server?.let { gattServer ->
            runGuarded("closing the server", BleLog::add) {
                gattServer.clearServices()
                gattServer.close()
            }
            lastClosedAt = SystemClock.elapsedRealtime()
        }
        server = null
    }

    /** Tells every subscribed Mac that ringing started or stopped. */
    fun notifyStatus() {
        val gattServer = server ?: return
        val value = statusValue()
        statusChar.value = value
        for (address in connections.subscribers()) {
            runGuarded("status update", BleLog::add) {
                val device = manager.adapter.getRemoteDevice(address)
                gattServer.notifyCharacteristicChanged(device, statusChar, false)
            }
        }
    }

    /** Sends the answer to a request and logs it, so the log shows whether the phone's app answered. */
    private fun respond(what: String, device: BluetoothDevice, requestId: Int, status: Int, offset: Int, value: ByteArray?) {
        val sent = server?.sendResponse(device, requestId, status, offset, value) ?: false
        BleLog.add(if (sent) "answered $what" else "could not answer $what")
    }

    private fun statusValue() = byteArrayOf(if (isRinging()) Wire.STATUS_RINGING else Wire.STATUS_IDLE)

    private fun openServer() {
        val gattServer = manager.openGattServer(context, callback)
        if (gattServer == null) {
            BleLog.add("could not open the Bluetooth server")
            return
        }
        server = gattServer
        val service = BluetoothGattService(UUID.fromString(Wire.SERVICE), BluetoothGattService.SERVICE_TYPE_PRIMARY)
        service.addCharacteristic(
            BluetoothGattCharacteristic(
                UUID.fromString(Wire.CHALLENGE),
                BluetoothGattCharacteristic.PROPERTY_READ,
                BluetoothGattCharacteristic.PERMISSION_READ,
            ),
        )
        service.addCharacteristic(
            BluetoothGattCharacteristic(
                UUID.fromString(Wire.COMMAND),
                BluetoothGattCharacteristic.PROPERTY_WRITE,
                BluetoothGattCharacteristic.PERMISSION_WRITE,
            ),
        )
        statusChar = BluetoothGattCharacteristic(
            UUID.fromString(Wire.STATUS),
            BluetoothGattCharacteristic.PROPERTY_READ or BluetoothGattCharacteristic.PROPERTY_NOTIFY,
            BluetoothGattCharacteristic.PERMISSION_READ,
        ).apply {
            addDescriptor(
                BluetoothGattDescriptor(
                    UUID.fromString(Wire.CLIENT_CONFIG),
                    BluetoothGattDescriptor.PERMISSION_READ or BluetoothGattDescriptor.PERMISSION_WRITE,
                ),
            )
        }
        service.addCharacteristic(statusChar)
        val accepted = gattServer.addService(service)
        BleLog.add("service requested, accepted=$accepted")
    }

    /** Each start gets its own callback, so a late result from an old start is ignored. */
    private inner class Advertise : AdvertiseCallback() {
        override fun onStartSuccess(settingsInEffect: AdvertiseSettings?) {
            onMain("advertise result") {
                if (this !== currentAdvertise || !started) return@onMain
                advertiseFailures = 0
                advertising = true
                BleLog.add("broadcast started")
                onAdvertising(true)
            }
        }

        override fun onStartFailure(errorCode: Int) {
            onMain("advertise result") {
                if (this !== currentAdvertise || !started) return@onMain
                advertiseFailed("broadcast failed to start, code $errorCode")
            }
        }
    }

    private fun advertiseFailed(reason: String) {
        advertiseFailures++
        advertising = false
        val delay = AdvertiseRetry.delayMs(advertiseFailures)
        BleLog.add("$reason; trying again in ${delay / 1000} s")
        onAdvertising(false)
        handler.removeCallbacks(retryAdvertise)
        handler.postDelayed(retryAdvertise, delay)
    }

    private fun advertise() {
        val advertiser = manager.adapter?.bluetoothLeAdvertiser
        if (advertiser == null) return advertiseFailed("no Bluetooth broadcaster available")
        currentAdvertise?.let { advertiser.stopAdvertising(it) }
        val settings = AdvertiseSettings.Builder()
            .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_POWER)
            .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_HIGH)
            .setConnectable(true)
            .setTimeout(0)
            .build()
        val data = AdvertiseData.Builder()
            .setIncludeDeviceName(false)
            .addServiceUuid(ParcelUuid(UUID.fromString(Wire.SERVICE)))
            .build()
        val scanResponse = AdvertiseData.Builder()
            .setIncludeDeviceName(false)
            .addManufacturerData(Wire.COMPANY_ID, Wire.tag(key))
            .build()
        val callback = Advertise()
        currentAdvertise = callback
        advertiser.startAdvertising(settings, data, scanResponse, callback)
    }

    /**
     * A Mac that connects always sends a request within a second or two (it reads or subscribes). If none
     * arrives, requests are probably not reaching this app, and the service is rebuilt by the caller.
     */
    private fun armSilenceTimer(id: String) {
        silenceTimers.remove(id)?.let(handler::removeCallbacks)
        val task = Runnable {
            silenceTimers.remove(id)
            if (started && !connections.hasHeard(id)) onSilentLink()
        }
        silenceTimers[id] = task
        handler.postDelayed(task, SILENCE_MS)
    }

    /** Drops the connection if no valid command arrives in time. */
    private fun armDropTimer(device: BluetoothDevice, ms: Long) {
        dropTimers.remove(device.address)?.let(handler::removeCallbacks)
        val task = Runnable { server?.cancelConnection(device) }
        dropTimers[device.address] = task
        handler.postDelayed(task, ms)
    }

    private val callback = object : BluetoothGattServerCallback() {
        override fun onServiceAdded(status: Int, service: BluetoothGattService?) {
            onMain("service added") { BleLog.add("service added, status $status") }
        }

        override fun onConnectionStateChange(device: BluetoothDevice, status: Int, newState: Int) {
            onMain("connection change") {
                if (newState == BluetoothProfile.STATE_CONNECTED) {
                    BleLog.add("Mac connected")
                    connections.opened(device.address)
                    armDropTimer(device, Wire.FIRST_COMMAND_TIMEOUT_MS)
                    armSilenceTimer(device.address)
                } else {
                    // A late "disconnected" for an old link must not wipe a newer link from the same Mac.
                    val stillConnected = manager.getConnectionState(device, BluetoothProfile.GATT_SERVER) ==
                        BluetoothProfile.STATE_CONNECTED
                    BleLog.add("Mac disconnected (status $status)${if (stillConnected) ", newer link kept" else ""}")
                    if (connections.closed(device.address, stillConnected)) {
                        dropTimers.remove(device.address)?.let(handler::removeCallbacks)
                        silenceTimers.remove(device.address)?.let(handler::removeCallbacks)
                    }
                    // Some phones stop broadcasting while connected: always resume.
                    if (started) advertise()
                }
            }
        }

        override fun onCharacteristicReadRequest(
            device: BluetoothDevice, requestId: Int, offset: Int, characteristic: BluetoothGattCharacteristic,
        ) {
            onMain("read request") {
                connections.heard(device.address)
                val value = when (characteristic.uuid) {
                    UUID.fromString(Wire.CHALLENGE) -> connections.verifier(device.address)?.issueChallenge()
                    UUID.fromString(Wire.STATUS) -> statusValue()
                    else -> null
                }
                val what = if (characteristic.uuid == UUID.fromString(Wire.CHALLENGE)) "challenge read" else "status read"
                if (value == null) {
                    respond("$what (refused)", device, requestId, BluetoothGatt.GATT_FAILURE, 0, null)
                } else {
                    respond(what, device, requestId, BluetoothGatt.GATT_SUCCESS, offset, value.copyOfRange(offset.coerceAtMost(value.size), value.size))
                }
            }
        }

        override fun onCharacteristicWriteRequest(
            device: BluetoothDevice, requestId: Int, characteristic: BluetoothGattCharacteristic,
            preparedWrite: Boolean, responseNeeded: Boolean, offset: Int, value: ByteArray,
        ) {
            val data = value.copyOf()
            onMain("write request") {
                connections.heard(device.address)
                val accepted = if (characteristic.uuid == UUID.fromString(Wire.COMMAND) && !preparedWrite && offset == 0) {
                    connections.verifier(device.address)?.verify(data)
                } else {
                    null
                }
                // Answer first. Ringing is only started afterwards, and the Mac waits for the phone's own status.
                if (responseNeeded) {
                    respond(
                        "command write", device, requestId,
                        if (accepted != null) BluetoothGatt.GATT_SUCCESS else Wire.ERROR_REJECTED,
                        0, null,
                    )
                }
                if (accepted == null) {
                    BleLog.add("command rejected")
                } else {
                    BleLog.add("command accepted: $accepted")
                    armDropTimer(device, Wire.IDLE_TIMEOUT_MS)
                    runGuarded("command $accepted", BleLog::add) { onCommand(accepted) }
                }
            }
        }

        override fun onDescriptorReadRequest(
            device: BluetoothDevice, requestId: Int, offset: Int, descriptor: BluetoothGattDescriptor,
        ) {
            onMain("descriptor read") {
                connections.heard(device.address)
                val on = connections.isSubscribed(device.address)
                val value = if (on) BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE else BluetoothGattDescriptor.DISABLE_NOTIFICATION_VALUE
                respond("descriptor read", device, requestId, BluetoothGatt.GATT_SUCCESS, 0, value)
            }
        }

        override fun onDescriptorWriteRequest(
            device: BluetoothDevice, requestId: Int, descriptor: BluetoothGattDescriptor,
            preparedWrite: Boolean, responseNeeded: Boolean, offset: Int, value: ByteArray,
        ) {
            val data = value.copyOf()
            onMain("descriptor write") {
                connections.heard(device.address)
                val on = data.contentEquals(BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
                connections.subscribe(device.address, on)
                BleLog.add(if (on) "Mac asked for status updates" else "Mac stopped status updates")
                if (responseNeeded) respond("status subscription", device, requestId, BluetoothGatt.GATT_SUCCESS, 0, null)
            }
        }
    }

    private companion object {
        /** After closing a server, wait this long before opening the next one. */
        const val CLOSE_SETTLE_MS = 1_500L

        /** A connected Mac that sends no request for this long is treated as not reaching the app. */
        const val SILENCE_MS = 4_000L

        @Volatile var lastClosedAt = -CLOSE_SETTLE_MS * 10
    }
}
