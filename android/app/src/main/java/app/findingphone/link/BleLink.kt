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
import android.os.ParcelUuid
import java.util.UUID

/**
 * The phone's side of protocol.md: broadcasts the tag, serves challenge, command and status.
 * Everything runs on the main thread. Needs the Bluetooth permissions before [start].
 * Accepted commands go to [onCommand]; the answer is whether the command succeeded.
 */
@SuppressLint("MissingPermission") // the service starts this only after the permissions are granted
class BleLink(
    private val context: Context,
    private val key: ByteArray,
    private val isRinging: () -> Boolean,
    private val onCommand: (Command) -> Unit,
) {
    private val handler = Handler(Looper.getMainLooper())
    private val manager = context.getSystemService(BluetoothManager::class.java)
    private var server: BluetoothGattServer? = null
    private val verifiers = HashMap<String, CommandVerifier>()
    private val dropTimers = HashMap<String, Runnable>()
    private val subscribers = HashSet<String>()
    private var started = false
    private lateinit var statusChar: BluetoothGattCharacteristic

    private val advertiseCallback = object : AdvertiseCallback() {}

    fun start() {
        if (started) return
        val adapter = manager.adapter ?: return
        if (!adapter.isEnabled) return
        started = true
        openServer()
        advertise()
    }

    fun stop() {
        if (!started) return
        started = false
        manager.adapter?.bluetoothLeAdvertiser?.stopAdvertising(advertiseCallback)
        dropTimers.values.forEach(handler::removeCallbacks)
        dropTimers.clear()
        verifiers.clear()
        subscribers.clear()
        server?.close()
        server = null
    }

    /** Tells every subscribed Mac that ringing started or stopped. */
    fun notifyStatus() {
        val gattServer = server ?: return
        val value = statusValue()
        statusChar.value = value
        for (address in subscribers) {
            val device = manager.adapter.getRemoteDevice(address)
            gattServer.notifyCharacteristicChanged(device, statusChar, false)
        }
    }

    private fun statusValue() = byteArrayOf(if (isRinging()) Wire.STATUS_RINGING else Wire.STATUS_IDLE)

    private fun openServer() {
        val gattServer = manager.openGattServer(context, callback) ?: return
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
        gattServer.addService(service)
    }

    private fun advertise() {
        val advertiser = manager.adapter?.bluetoothLeAdvertiser ?: return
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
        advertiser.stopAdvertising(advertiseCallback)
        advertiser.startAdvertising(settings, data, scanResponse, advertiseCallback)
    }

    /** Drops the connection if no valid command arrives in time. */
    private fun armDropTimer(device: BluetoothDevice, ms: Long) {
        dropTimers.remove(device.address)?.let(handler::removeCallbacks)
        val task = Runnable { server?.cancelConnection(device) }
        dropTimers[device.address] = task
        handler.postDelayed(task, ms)
    }

    private val callback = object : BluetoothGattServerCallback() {
        override fun onConnectionStateChange(device: BluetoothDevice, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                verifiers[device.address] = CommandVerifier(key)
                armDropTimer(device, Wire.FIRST_COMMAND_TIMEOUT_MS)
            } else {
                verifiers.remove(device.address)
                subscribers.remove(device.address)
                dropTimers.remove(device.address)?.let(handler::removeCallbacks)
                // Some phones stop broadcasting while connected: always resume.
                if (started) advertise()
            }
        }

        override fun onCharacteristicReadRequest(
            device: BluetoothDevice, requestId: Int, offset: Int, characteristic: BluetoothGattCharacteristic,
        ) {
            val value = when (characteristic.uuid) {
                UUID.fromString(Wire.CHALLENGE) -> verifiers[device.address]?.issueChallenge()
                UUID.fromString(Wire.STATUS) -> statusValue()
                else -> null
            }
            if (value == null) {
                server?.sendResponse(device, requestId, BluetoothGatt.GATT_FAILURE, 0, null)
            } else {
                server?.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, offset, value.copyOfRange(offset.coerceAtMost(value.size), value.size))
            }
        }

        override fun onCharacteristicWriteRequest(
            device: BluetoothDevice, requestId: Int, characteristic: BluetoothGattCharacteristic,
            preparedWrite: Boolean, responseNeeded: Boolean, offset: Int, value: ByteArray,
        ) {
            val accepted = if (characteristic.uuid == UUID.fromString(Wire.COMMAND) && !preparedWrite && offset == 0) {
                verifiers[device.address]?.verify(value)
            } else {
                null
            }
            if (accepted != null) {
                armDropTimer(device, Wire.IDLE_TIMEOUT_MS)
                onCommand(accepted)
            }
            if (responseNeeded) {
                server?.sendResponse(
                    device, requestId,
                    if (accepted != null) BluetoothGatt.GATT_SUCCESS else Wire.ERROR_REJECTED,
                    0, null,
                )
            }
        }

        override fun onDescriptorReadRequest(
            device: BluetoothDevice, requestId: Int, offset: Int, descriptor: BluetoothGattDescriptor,
        ) {
            val on = device.address in subscribers
            val value = if (on) BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE else BluetoothGattDescriptor.DISABLE_NOTIFICATION_VALUE
            server?.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, 0, value)
        }

        override fun onDescriptorWriteRequest(
            device: BluetoothDevice, requestId: Int, descriptor: BluetoothGattDescriptor,
            preparedWrite: Boolean, responseNeeded: Boolean, offset: Int, value: ByteArray,
        ) {
            if (value.contentEquals(BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)) {
                subscribers.add(device.address)
            } else {
                subscribers.remove(device.address)
            }
            if (responseNeeded) server?.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, 0, null)
        }
    }
}
