package app.findingphone.ring

import android.content.Context
import app.findingphone.R

/** The sounds the phone can ring with. [id] is what gets saved, so never rename one. */
enum class RingSound(val id: String, val label: String, val res: Int) {
    FIND_PINGS("find_pings", "Find pings (soft)", R.raw.find_pings),
    FUR_ELISE("fur_elise", "Für Elise (music box)", R.raw.fur_elise),
    RONDO_ALLA_TURCA("rondo_alla_turca", "Rondo alla Turca (marimba)", R.raw.rondo_alla_turca),
    GRAN_VALS("gran_vals", "Gran Vals (soft ringtone)", R.raw.gran_vals);

    companion object {
        val DEFAULT = FIND_PINGS
        fun fromId(id: String?): RingSound = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

/** The chosen sound. Device-protected storage, so a ring after a restart still uses it. */
class SoundChoice(context: Context) {
    private val prefs = context.createDeviceProtectedStorageContext()
        .getSharedPreferences("sound_choice", Context.MODE_PRIVATE)

    var selected: RingSound
        get() = RingSound.fromId(prefs.getString(KEY, null))
        set(value) {
            prefs.edit().putString(KEY, value.id).apply()
        }

    private companion object {
        const val KEY = "sound"
    }
}
