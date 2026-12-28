package app.findingphone

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import app.findingphone.ring.AndroidPhoneAudio
import app.findingphone.ring.HandlerTimeout
import app.findingphone.ring.PrefsSettingsStore
import app.findingphone.ring.Ringer
import app.findingphone.ui.RingingActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Owns [Ringer]. In phase 1 it runs only while ringing (or counting down to ring). */
class FinderService : Service() {
    companion object {
        private const val ACTION_RING = "app.findingphone.RING"
        private const val ACTION_STOP = "app.findingphone.STOP"
        private const val EXTRA_DELAY_MS = "delay_ms"
        private const val CHANNEL = "ringing"
        private const val NOTIFICATION_ID = 1

        private val ringing = MutableStateFlow(false)
        val isRinging: StateFlow<Boolean> = ringing

        fun ring(context: Context, delayMs: Long = 0) {
            context.startForegroundService(
                Intent(context, FinderService::class.java)
                    .setAction(ACTION_RING)
                    .putExtra(EXTRA_DELAY_MS, delayMs),
            )
        }

        fun stop(context: Context) {
            context.startService(Intent(context, FinderService::class.java).setAction(ACTION_STOP))
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var ringer: Ringer
    private val begin = Runnable {
        ringer.start()
        ringing.value = true
        // Posting again, now with the full-screen Stop, so the lock screen shows it.
        startForeground(NOTIFICATION_ID, notification(ringingNow = true), foregroundType())
    }

    override fun onCreate() {
        super.onCreate()
        ringer = Ringer(AndroidPhoneAudio(this), PrefsSettingsStore(this), HandlerTimeout())
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "Ringing", NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(null, null) // the ring itself is the sound
                description = "Shown while the phone is ringing, with a Stop button"
            },
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_RING -> {
                startForeground(NOTIFICATION_ID, notification(ringingNow = false), foregroundType())
                val delay = intent.getLongExtra(EXTRA_DELAY_MS, 0)
                handler.removeCallbacks(begin)
                if (delay > 0) handler.postDelayed(begin, delay) else begin.run()
            }
            else -> shutDown() // ACTION_STOP, or a restart with no intent
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(begin)
        ringer.stop()
        ringing.value = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun shutDown() {
        handler.removeCallbacks(begin)
        ringer.stop()
        ringing.value = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun foregroundType() = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK

    private fun notification(ringingNow: Boolean): Notification {
        val stop = PendingIntent.getService(
            this, 0,
            Intent(this, FinderService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = Notification.Builder(this, CHANNEL)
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
