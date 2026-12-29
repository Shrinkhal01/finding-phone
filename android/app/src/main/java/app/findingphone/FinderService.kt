package app.findingphone

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import app.findingphone.link.BleLink
import app.findingphone.link.BleLog
import app.findingphone.link.HealLimiter
import app.findingphone.link.LinkRestart
import app.findingphone.link.Command
import app.findingphone.link.PairingStore
import app.findingphone.ring.AndroidPhoneAudio
import app.findingphone.ring.HandlerTimeout
import app.findingphone.ring.PrefsSettingsStore
import app.findingphone.ring.Ringer
import app.findingphone.ui.RingingActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** What the setup screen shows about the Bluetooth side. */
enum class LinkState { NOT_RUNNING, READY, BLUETOOTH_OFF, ADVERTISE_FAILED }

/**
 * Owns [Ringer] and, once paired, [BleLink]. While paired it stays up as a foreground service
 * with a quiet "Ready to be found" notification, so the Mac can ring the phone at any time.
 */
class FinderService : Service() {
    companion object {
        private const val ACTION_RING = "app.findingphone.RING"
        private const val ACTION_STOP = "app.findingphone.STOP"
        private const val ACTION_LINK = "app.findingphone.LINK"
        private const val ACTION_UNPAIR = "app.findingphone.UNPAIR"
        private const val ACTION_ENSURE = "app.findingphone.ENSURE"
        private const val EXTRA_DELAY_MS = "delay_ms"
        private const val CH_RINGING = "ringing"
        private const val CH_READY = "ready"
        private const val NOTIFICATION_ID = 1

        private val ringing = MutableStateFlow(false)
        val isRinging: StateFlow<Boolean> = ringing
        private val link = MutableStateFlow(LinkState.NOT_RUNNING)
        val linkState: StateFlow<LinkState> = link
        private val ready = MutableStateFlow<Long?>(null)
        /** When the link last became ready, for the health line. */
        val readySince: StateFlow<Long?> = ready

        fun bluetoothPermissions(): Array<String> =
            if (Build.VERSION.SDK_INT >= 31) {
                arrayOf(Manifest.permission.BLUETOOTH_ADVERTISE, Manifest.permission.BLUETOOTH_CONNECT)
            } else {
                emptyArray() // the older permissions are install-time
            }

        fun hasBluetoothPermissions(context: Context) = bluetoothPermissions().all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }

        fun ring(context: Context, delayMs: Long = 0) = send(context, ACTION_RING, foreground = true) {
            putExtra(EXTRA_DELAY_MS, delayMs)
        }

        fun stop(context: Context) = send(context, ACTION_STOP)

        /** Call after pairing, after a new pairing, and when the app opens while paired. */
        fun startLink(context: Context) = send(context, ACTION_LINK, foreground = true)

        /** Starts the finder if it is not running, and leaves it alone if it is (boot, update). */
        fun ensureRunning(context: Context) = send(context, ACTION_ENSURE, foreground = true)

        fun unpair(context: Context) = send(context, ACTION_UNPAIR)

        private fun send(context: Context, action: String, foreground: Boolean = false, extras: Intent.() -> Unit = {}) {
            val intent = Intent(context, FinderService::class.java).setAction(action).apply(extras)
            if (foreground) context.startForegroundService(intent) else context.startService(intent)
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var ringer: Ringer
    private lateinit var pairing: PairingStore
    private var ble: BleLink? = null
    private var ringPending = false
    private var destroyed = false

    private val begin = Runnable {
        ringPending = false
        ringer.start()
    }

    private val bluetoothState = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            // Off: the notification says so. On: broadcast again.
            refreshLink()
            if (linkWanted()) postNotification()
        }
    }

    override fun onCreate() {
        super.onCreate()
        BleLog.init(this)
        BleLog.add("finder service created")
        pairing = PairingStore(this)
        ringer = Ringer(AndroidPhoneAudio(this), PrefsSettingsStore(this), HandlerTimeout()).apply {
            onChanged = { isRinging ->
                ringing.value = isRinging
                ble?.notifyStatus()
                if (isRinging) postNotification() else idleOrQuit()
            }
        }
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CH_RINGING, "Ringing", NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(null, null) // the ring itself is the sound
                description = "Shown while the phone is ringing, with a Stop button"
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_READY, "Ready to be found", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Quiet reminder that your Mac can ring this phone"
            },
        )
        ContextCompat.registerReceiver(
            this, bluetoothState, IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_RING -> {
                ringPending = true
                postNotification()
                val delay = intent.getLongExtra(EXTRA_DELAY_MS, 0)
                handler.removeCallbacks(begin)
                if (delay > 0) handler.postDelayed(begin, delay) else begin.run()
            }
            ACTION_STOP -> stopRinging()
            ACTION_LINK -> {
                // Rebuild the Bluetooth server only for a dead broadcast. A new pairing re-keys it, an unpair idles it,
                // and opening the app leaves it alone: re-registering the service breaks a Mac that remembers it.
                if (LinkRestart.needed(ble?.active == true, ble?.advertising == true)) {
                    BleLog.add("restarting the Bluetooth server")
                    ble?.stop()
                    ble = null
                }
                if (linkWanted()) { postNotification(); refreshLink() } else idleOrQuit()
            }
            ACTION_UNPAIR -> {
                stopRinging()
                refreshLink() // not paired now, so this stops the link
                idleOrQuit()
            }
            else -> { // ACTION_ENSURE, the system restarting us, or an old intent
                if (linkWanted()) { postNotification(); refreshLink() } else idleOrQuit()
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        destroyed = true
        unregisterReceiver(bluetoothState)
        handler.removeCallbacks(begin)
        ble?.stop()
        ble = null
        ringer.stop()
        ringing.value = false
        setLink(LinkState.NOT_RUNNING)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun stopRinging() {
        handler.removeCallbacks(begin)
        ringPending = false
        ringer.stop()
        idleOrQuit()
    }

    /** Runs on the main thread, after the Mac has already been given its answer. */
    private fun onCommand(command: Command) {
        when (command) {
            Command.RING -> { handler.removeCallbacks(begin); begin.run() }
            Command.STOP -> stopRinging()
            Command.PING -> Unit
        }
    }

    private val healer = HealLimiter()

    /** A Mac connected but sent no request: rebuild the Bluetooth service, a limited number of times. */
    private fun onSilentLink() {
        if (destroyed) return
        if (!healer.allow(SystemClock.elapsedRealtime())) {
            BleLog.add("Mac connected but sent no request; not rebuilding (limit reached)")
            return
        }
        BleLog.add("Mac connected but sent no request in 4 s: rebuilding the Bluetooth service")
        ble?.stop()
        ble = null
        refreshLink()
    }

    private fun linkWanted() = pairing.isPaired && hasBluetoothPermissions(this)

    private fun bluetoothOn() = getSystemService(BluetoothManager::class.java).adapter?.isEnabled == true

    /** Starts or stops the BLE side to match: paired, allowed, Bluetooth on. */
    private fun refreshLink() {
        if (destroyed) return
        val key = pairing.key
        if (!linkWanted() || key == null) {
            ble?.idle()
            setLink(LinkState.NOT_RUNNING)
        } else if (bluetoothOn()) {
            val l = ble ?: BleLink(this, key, { ringer.isRinging }, ::onCommand, ::onAdvertising, ::onSilentLink).also { ble = it }
            l.rekey(key)
            l.start()
            // Ready only once the broadcast really runs; the link reports that itself.
            setLink(if (l.advertising) LinkState.READY else if (link.value == LinkState.ADVERTISE_FAILED) LinkState.ADVERTISE_FAILED else LinkState.NOT_RUNNING)
        } else {
            ble?.stop()
            setLink(LinkState.BLUETOOTH_OFF)
        }
    }

    private fun onAdvertising(ok: Boolean) {
        if (!destroyed) setLink(if (ok) LinkState.READY else LinkState.ADVERTISE_FAILED)
    }

    private fun setLink(state: LinkState) {
        if (state == LinkState.READY) {
            if (link.value != LinkState.READY) ready.value = System.currentTimeMillis()
        } else {
            ready.value = null
        }
        link.value = state
    }

    /** Back to the quiet notification when paired, otherwise the service is not needed. */
    private fun idleOrQuit() {
        if (destroyed || ringer.isRinging || ringPending) return
        if (linkWanted()) {
            postNotification()
        } else {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun foregroundType(): Int {
        var type = 0
        if (hasBluetoothPermissions(this)) type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
        if (ringer.isRinging || ringPending) type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        return type
    }

    private fun postNotification() {
        startForeground(NOTIFICATION_ID, notification(), foregroundType())
    }

    private fun notification(): Notification {
        val ringingNow = ringer.isRinging
        if (!ringingNow && !ringPending) {
            val text = if (bluetoothOn()) "Ready to be found" else "Bluetooth is off, so this phone can't be found"
            return Notification.Builder(this, CH_READY)
                .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
                .setContentTitle(text)
                .setOngoing(true)
                .build()
        }
        val stop = PendingIntent.getService(
            this, 0,
            Intent(this, FinderService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = Notification.Builder(this, CH_RINGING)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(if (ringingNow) "Phone is ringing" else "Ringing soon")
            .setCategory(Notification.CATEGORY_ALARM)
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, "Stop", stop).build())
        if (ringingNow && canUseFullScreenIntent()) {
            val open = PendingIntent.getActivity(
                this, 1, Intent(this, RingingActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
            )
            builder.setFullScreenIntent(open, true)
        }
        return builder.build()
    }

    private fun canUseFullScreenIntent(): Boolean =
        Build.VERSION.SDK_INT < 34 ||
            getSystemService(NotificationManager::class.java).canUseFullScreenIntent()
}
