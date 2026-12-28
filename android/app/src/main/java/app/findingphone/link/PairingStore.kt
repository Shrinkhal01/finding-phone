package app.findingphone.link

import android.content.Context
import android.util.Base64

/**
 * The shared key. Device-protected storage, so it can be read before the first unlock after a
 * restart (overview section 5). The key can only ring this phone.
 */
class PairingStore(context: Context) {
    private val prefs = context.createDeviceProtectedStorageContext()
        .getSharedPreferences("pairing", Context.MODE_PRIVATE)

    val key: ByteArray?
        get() = prefs.getString(KEY, null)?.let { Base64.decode(it, Base64.NO_WRAP) }

    val isPaired: Boolean get() = key != null

    /** A new pairing replaces the old key. */
    fun save(key: ByteArray) {
        prefs.edit().putString(KEY, Base64.encodeToString(key, Base64.NO_WRAP)).commit()
    }

    fun clear() {
        prefs.edit().clear().commit()
    }

    private companion object { const val KEY = "key" }
}
