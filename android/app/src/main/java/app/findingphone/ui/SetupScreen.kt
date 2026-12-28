package app.findingphone.ui

import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import app.findingphone.FinderService

private const val DELAY_MS = 10_000L

@Composable
fun SetupScreen(refresh: Int) {
    val context = LocalContext.current
    val ringing by FinderService.isRinging.collectAsState()
    var delayed by remember { mutableStateOf(false) }

    // Reading [refresh] makes these re-run after returning from Settings.
    val notificationsOk = refresh >= 0 && (
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        )
    val nm = context.getSystemService(NotificationManager::class.java)
    val dndOk = refresh >= 0 && nm.isNotificationPolicyAccessGranted
    val fullScreenOk = refresh >= 0 && (Build.VERSION.SDK_INT < 34 || nm.canUseFullScreenIntent())

    val askNotifications = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }

    Column(
        Modifier
            .fillMaxSize()
            .background(Palette.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Finding Phone", fontSize = 22.sp, color = Palette.text)

        PermissionRow(
            title = "Notifications",
            reason = "Shows the Stop button while the phone rings.",
            granted = notificationsOk,
            action = "Allow",
        ) {
            if (Build.VERSION.SDK_INT >= 33) askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        PermissionRow(
            title = "Do Not Disturb access",
            reason = "Lets the ring get through Do Not Disturb, and puts it back afterwards.",
            granted = dndOk,
            action = "Open settings",
        ) {
            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
        }
        PermissionRow(
            title = "Full-screen notifications",
            reason = "Shows a big Stop button over the lock screen.",
            granted = fullScreenOk,
            action = "Open settings",
        ) {
            if (Build.VERSION.SDK_INT >= 34) {
                context.startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                        Uri.parse("package:${context.packageName}"),
                    ),
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = delayed, onCheckedChange = { delayed = it })
            Text("Wait 10 seconds first, so I can lock the phone", color = Palette.text)
        }

        Button(
            onClick = { FinderService.ring(context, if (delayed) DELAY_MS else 0) },
            enabled = !ringing,
            modifier = Modifier.fillMaxWidth().height(56.dp),
        ) { Text("Test ring", fontSize = 18.sp) }

        OutlinedButton(
            onClick = { FinderService.stop(context) },
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) { Text("Stop", color = Palette.text) }

        Text(
            if (ringing) "Ringing. It stops by itself after 2 minutes." else "Not ringing.",
            color = if (ringing) Palette.warning else Palette.textSecondary,
        )
    }
}

@Composable
private fun PermissionRow(
    title: String,
    reason: String,
    granted: Boolean,
    action: String,
    onClick: () -> Unit,
) {
    Surface(
        color = Palette.card,
        border = BorderStroke(1.dp, Palette.border),
        shape = androidx.compose.material3.MaterialTheme.shapes.small,
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, color = Palette.text, fontSize = 16.sp)
            Text(reason, color = Palette.textSecondary, fontSize = 13.sp)
            if (granted) {
                Text("On", color = Palette.success)
            } else {
                Text("Off", color = Palette.warning)
                OutlinedButton(onClick = onClick) { Text(action, color = Palette.text) }
            }
        }
    }
}
