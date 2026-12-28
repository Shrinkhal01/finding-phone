package app.findingphone.ring

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper

/** Plays a few seconds of a sound quietly on the media stream. Never touches the alarm volume or Do Not Disturb. */
class SoundPreview(private val context: Context) {
    private val handler = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null
    private val stopper = Runnable { stop() }

    fun play(sound: RingSound) {
        stop()
        player = MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            context.resources.openRawResourceFd(sound.res).use {
                setDataSource(it.fileDescriptor, it.startOffset, it.length)
            }
            setVolume(QUIET, QUIET)
            prepare()
            start()
        }
        handler.postDelayed(stopper, PREVIEW_MS)
    }

    fun stop() {
        handler.removeCallbacks(stopper)
        player?.let {
            runCatching { it.stop() }
            it.release()
        }
        player = null
    }

    private companion object {
        const val QUIET = 0.3f
        const val PREVIEW_MS = 4_000L
    }
}
