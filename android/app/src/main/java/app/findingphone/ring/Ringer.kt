package app.findingphone.ring

/** The only place that makes noise. Changes are saved first and always put back by [stop]. */
class Ringer(
    private val audio: PhoneAudio,
    private val store: SettingsStore,
    private val timeout: Timeout,
) {
    companion object {
        const val AUTO_STOP_MS = 2 * 60 * 1000L
    }

    var isRinging = false
        private set

    /** Told after every start and stop, including the automatic stop. */
    var onChanged: ((ringing: Boolean) -> Unit)? = null
    private var cancelAutoStop: (() -> Unit)? = null

    fun start() {
        if (isRinging) { // ringing already: only push the automatic stop back
            cancelAutoStop?.invoke()
            cancelAutoStop = timeout.after(AUTO_STOP_MS) { stop() }
            return
        }
        restore() // the app may have been killed while ringing last time
        isRinging = true
        val filter = audio.interruptionFilter
        val liftDnd = audio.hasPolicyAccess && filter != Filter.ALL && filter != Filter.UNKNOWN
        store.save(Saved(audio.alarmVolume, if (liftDnd) filter else null))
        audio.alarmVolume = audio.maxAlarmVolume
        if (liftDnd) audio.interruptionFilter = Filter.ALL
        audio.startSound()
        audio.startAttention()
        cancelAutoStop = timeout.after(AUTO_STOP_MS) { stop() }
        onChanged?.invoke(true)
    }

    fun stop() {
        cancelAutoStop?.invoke()
        cancelAutoStop = null
        if (isRinging) {
            audio.stopSound()
            audio.stopAttention()
            isRinging = false
            onChanged?.invoke(false)
        }
        restore()
    }

    /** Idempotent: restores only while something is saved. */
    private fun restore() {
        val saved = store.load() ?: return
        audio.alarmVolume = saved.alarmVolume
        saved.filter?.let { audio.interruptionFilter = it }
        store.clear()
    }
}
