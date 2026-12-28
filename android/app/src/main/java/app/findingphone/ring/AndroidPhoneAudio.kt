package app.findingphone.ring

import android.app.NotificationManager
import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

class AndroidPhoneAudio(private val context: Context) : PhoneAudio {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val notifications = context.getSystemService(NotificationManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null
    private val sounds = SoundChoice(context)
    private var rampStep = 0
    // Starts gently and reaches full volume after RAMP_STEPS * RAMP_STEP_MS.
    private val ramp = object : Runnable {
        override fun run() {
            rampStep++
            val level = RAMP_START + (1f - RAMP_START) * minOf(1f, rampStep.toFloat() / RAMP_STEPS)
            player?.setVolume(level, level)
            if (rampStep < RAMP_STEPS) handler.postDelayed(this, RAMP_STEP_MS)
        }
    }
    private var torchOn = false
    private val blink = object : Runnable {
        override fun run() {
            torchOn = !torchOn
            setTorch(torchOn)
            handler.postDelayed(this, TORCH_HALF_PERIOD_MS)
        }
    }

    override val maxAlarmVolume: Int get() = audio.getStreamMaxVolume(AudioManager.STREAM_ALARM)

    override var alarmVolume: Int
        get() = audio.getStreamVolume(AudioManager.STREAM_ALARM)
        set(value) {
            audio.setStreamVolume(AudioManager.STREAM_ALARM, value, 0)
        }

    override val hasPolicyAccess: Boolean get() = notifications.isNotificationPolicyAccessGranted

    override var interruptionFilter: Int
        get() = notifications.currentInterruptionFilter
        set(value) {
            notifications.setInterruptionFilter(value)
        }

    override fun startSound() {
        stopSound()
        // USAGE_ALARM plays on the alarm stream, which silent and vibrate do not mute.
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val speaker = audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            .firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
        // No audio focus request: we keep ringing even if focus is refused.
        player = MediaPlayer().apply {
            setAudioAttributes(attrs)
            context.resources.openRawResourceFd(sounds.selected.res).use {
                setDataSource(it.fileDescriptor, it.startOffset, it.length)
            }
            isLooping = true
            setVolume(RAMP_START, RAMP_START)
            prepare()
            if (speaker != null) setPreferredDevice(speaker) // not into earbuds
            start()
        }
        rampStep = 0
        handler.postDelayed(ramp, RAMP_STEP_MS)
    }

    override fun stopSound() {
        handler.removeCallbacks(ramp)
        player?.let {
            runCatching { it.stop() }
            it.release()
        }
        player = null
    }

    override fun startAttention() {
        runCatching {
            val effect = VibrationEffect.createWaveform(longArrayOf(0, 600, 300), 0)
            @Suppress("DEPRECATION")
            vibrator().vibrate(
                effect,
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build(),
            )
        }
        torchOn = false
        handler.post(blink)
    }

    override fun stopAttention() {
        runCatching { vibrator().cancel() }
        handler.removeCallbacks(blink)
        torchOn = false
        setTorch(false)
    }

    private fun vibrator(): Vibrator =
        if (Build.VERSION.SDK_INT >= 31) {
            context.getSystemService(VibratorManager::class.java).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }

    private fun setTorch(on: Boolean) {
        runCatching {
            val cameras = context.getSystemService(CameraManager::class.java)
            val id = cameras.cameraIdList.firstOrNull {
                cameras.getCameraCharacteristics(it)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return
            cameras.setTorchMode(id, on)
        }
    }

    private companion object {
        const val TORCH_HALF_PERIOD_MS = 250L // about 2 Hz
        const val RAMP_START = 0.35f
        const val RAMP_STEPS = 10
        const val RAMP_STEP_MS = 400L // 4 seconds from gentle to full
    }
}
