package app.findingphone.ring

import android.content.Context

/** Device-protected storage, so it can be read before the first unlock after a restart. */
class PrefsSettingsStore(context: Context) : SettingsStore {
    private val prefs = context.createDeviceProtectedStorageContext()
        .getSharedPreferences("saved_settings", Context.MODE_PRIVATE)

    override fun load(): Saved? {
        if (!prefs.contains(VOLUME)) return null
        return Saved(
            alarmVolume = prefs.getInt(VOLUME, 0),
            filter = if (prefs.contains(FILTER)) prefs.getInt(FILTER, Filter.ALL) else null,
        )
    }

    override fun save(saved: Saved) {
        prefs.edit().apply {
            putInt(VOLUME, saved.alarmVolume)
            if (saved.filter != null) putInt(FILTER, saved.filter) else remove(FILTER)
        }.commit() // synchronous: this must be on disk before we get loud
    }

    override fun clear() {
        prefs.edit().clear().commit()
    }

    private companion object {
        const val VOLUME = "alarm_volume"
        const val FILTER = "filter"
    }
}
