package app.findingphone.ring

/** What the phone looked like before we got loud. [filter] is null when we did not change it. */
data class Saved(val alarmVolume: Int, val filter: Int?)

/** Must survive the app being killed while ringing, so it lives on disk. */
interface SettingsStore {
    fun load(): Saved?
    fun save(saved: Saved)
    fun clear()
}
