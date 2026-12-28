package app.findingphone

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.findingphone.link.PairingStore

/**
 * Starts the finder after a restart (even before the first unlock) and after an update.
 * Reads only device-protected storage, so it works while the phone is still locked.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!PairingStore(context).isPaired || !FinderService.hasBluetoothPermissions(context)) return
        try {
            FinderService.ensureRunning(context)
        } catch (e: RuntimeException) {
            // Android refused a background start (it can after an update). Opening the app starts it.
        }
    }
}
