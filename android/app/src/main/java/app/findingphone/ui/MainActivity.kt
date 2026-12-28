package app.findingphone.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import app.findingphone.FinderService
import app.findingphone.link.PairingStore

class MainActivity : ComponentActivity() {
    // Bumped on every resume so permission rows re-read their status after Settings.
    private var resumes by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { FinderTheme { SetupScreen(refresh = resumes) } }
    }

    override fun onResume() {
        super.onResume()
        resumes++
        // Paired and allowed: make sure the finder is running (it may have been stopped).
        if (PairingStore(this).isPaired && FinderService.hasBluetoothPermissions(this)) FinderService.startLink(this)
    }
}
