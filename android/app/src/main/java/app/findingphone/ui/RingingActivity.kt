package app.findingphone.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import app.findingphone.FinderService

/** Full-screen Stop over the lock screen. Closes itself when the ringing ends. */
class RingingActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // showWhenLocked and turnScreenOn are set in the manifest.
        setContent {
            FinderTheme {
                LaunchedEffect(Unit) {
                    FinderService.isRinging.collect { if (!it) finish() }
                }
                Box(
                    Modifier.fillMaxSize().background(Palette.background).padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Button(
                        onClick = { FinderService.stop(this@RingingActivity) },
                        modifier = Modifier.fillMaxWidth().height(160.dp),
                    ) { Text("Stop", fontSize = 40.sp) }
                }
            }
        }
    }
}
