package app.findingphone.ui

import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import java.text.DateFormat
import java.util.Date
import app.findingphone.Health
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
import app.findingphone.LinkState
import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.text.font.FontFamily
import app.findingphone.link.BleLog
import app.findingphone.link.PairingStore
import app.findingphone.link.Pairing
import app.findingphone.ring.RingSound
import app.findingphone.ring.SoundChoice
import app.findingphone.ring.SoundPreview
import androidx.compose.material3.RadioButton
import androidx.compose.runtime.DisposableEffect
import androidx.compose.material3.OutlinedTextField
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions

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

    val store = remember { PairingStore(context) }
    var paired by remember { mutableStateOf(store.isPaired) }
    var typed by remember { mutableStateOf("") }
    var pairError by remember { mutableStateOf<String?>(null) }
    val linkState by FinderService.linkState.collectAsState()
    val bluetoothOk = refresh >= 0 && FinderService.hasBluetoothPermissions(context)
    val readySince by FinderService.readySince.collectAsState()
    val health = Health.evaluate(paired, bluetoothOk, linkState, readySince)
    val batteryOk = refresh >= 0 &&
        context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)

    fun applyKey(text: String) {
        val key = Pairing.parse(text)
        if (key == null) {
            pairError = "That is not a Finding Phone code."
        } else {
            store.save(key)
            paired = true
            pairError = null
            typed = ""
            FinderService.startLink(context)
        }
    }
    // Pairing needs Bluetooth permission first, so the service can start right after.
    var keyWaitingForPermission by remember { mutableStateOf<String?>(null) }
    val askBluetooth = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        val text = keyWaitingForPermission
        keyWaitingForPermission = null
        val granted = result.values.all { it }
        if (text != null) {
            if (granted) applyKey(text) else pairError = "Bluetooth permission is needed so your Mac can find this phone."
        } else if (granted) {
            FinderService.startLink(context) // the health line's fix button
        }
    }
    fun pairWith(text: String) {
        if (Pairing.parse(text) == null || FinderService.hasBluetoothPermissions(context)) {
            applyKey(text)
        } else {
            keyWaitingForPermission = text
            askBluetooth.launch(FinderService.bluetoothPermissions())
        }
    }
    val scan = rememberLauncherForActivityResult(ScanContract()) { result ->
        result.contents?.let { pairWith(it) }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Palette.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Finding Phone", fontSize = 22.sp, color = Palette.text)

        HealthCard(
            health = health,
            onAllowBluetooth = { askBluetooth.launch(FinderService.bluetoothPermissions()) },
            onBluetoothSettings = { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) },
            onStart = { FinderService.startLink(context) },
        )

        PairingCard(
            paired = paired,
            bluetoothOk = bluetoothOk,
            linkState = linkState,
            typed = typed,
            onTyped = { typed = it },
            error = pairError,
            onScan = {
                scan.launch(
                    ScanOptions().setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                        .setPrompt("Scan the code in the Finding Phone window on your Mac")
                        .setBeepEnabled(false).setOrientationLocked(false),
                )
            },
            onUseTyped = { pairWith(typed) },
            onUnpair = {
                store.clear()
                paired = false
                FinderService.unpair(context)
            },
        )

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

        PermissionRow(
            title = "Battery: don't put this app to sleep",
            reason = "Without this, the phone may stop the finder after a few days idle.",
            granted = batteryOk,
            action = "Allow",
            hint = "If Allow does nothing, tap \"Open app settings\", choose Battery, then Unrestricted.",
            fallback = "Open app settings" to { openAppSettings(context) },
        ) {
            // The direct request is not shown on every phone; fall back to the list of apps, then to this app's page.
            val pkg = Uri.parse("package:${context.packageName}")
            val asks = listOf(
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkg),
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
            )
            if (asks.none { startOrFalse(context, it) }) openAppSettings(context)
        }
        BrandStepsCard(Build.MANUFACTURER)

        SoundCard()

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

        BluetoothLogCard(refresh)
    }
}

/** The phone's own Bluetooth log: times and events only, no keys or names. To read or copy when something fails. */
@Composable
private fun BluetoothLogCard(refresh: Int) {
    val context = LocalContext.current
    remember { BleLog.init(context) }
    var shown by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf("") }
    fun reload() { text = BleLog.text() }
    Surface(
        color = Palette.card,
        border = BorderStroke(1.dp, Palette.border),
        shape = androidx.compose.material3.MaterialTheme.shapes.small,
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Bluetooth log", color = Palette.text, fontSize = 16.sp)
            Text(
                "Times and events only, never keys or names. If the Mac can't reach this phone, copy it and send it on.",
                color = Palette.textSecondary, fontSize = 13.sp,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { shown = !shown; if (shown) reload() }) {
                    Text(if (shown) "Hide" else "Show", color = Palette.text)
                }
                OutlinedButton(onClick = {
                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                    clipboard.setPrimaryClip(ClipData.newPlainText("Finding Phone log", BleLog.text()))
                }) { Text("Copy", color = Palette.text) }
                OutlinedButton(onClick = { BleLog.clear(); reload() }) { Text("Clear", color = Palette.text) }
            }
            if (shown && refresh >= 0) {
                SelectionContainer {
                    Text(text, color = Palette.textSecondary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                }
            }
        }
    }
}

/** The one-line status at the top: green when the Mac can find this phone, otherwise what to fix. */
@Composable
private fun HealthCard(health: Health, onAllowBluetooth: () -> Unit, onBluetoothSettings: () -> Unit, onStart: () -> Unit) {
    val (text, ok) = when (health) {
        is Health.Ready -> "Ready since ${DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(health.sinceMillis))}" to true
        Health.NotPaired -> "Not paired yet. Pair with your Mac below." to false
        Health.NeedsBluetoothPermission -> "Bluetooth permission is off, so your Mac can't find this phone." to false
        Health.BluetoothOff -> "Bluetooth is off, so your Mac can't find this phone." to false
        Health.NotBroadcasting -> "Bluetooth is on, but this phone isn't broadcasting yet. It keeps trying. See the Bluetooth log below." to false
        Health.NotRunning -> "The finder is not running." to false
    }
    val fix: Pair<String, () -> Unit>? = when (health) {
        Health.NeedsBluetoothPermission -> "Allow" to onAllowBluetooth
        Health.BluetoothOff -> "Bluetooth settings" to onBluetoothSettings
        Health.NotRunning, Health.NotBroadcasting -> "Start it" to onStart
        else -> null
    }
    Surface(
        color = Palette.card,
        border = BorderStroke(1.dp, if (ok) Palette.success else Palette.error),
        shape = androidx.compose.material3.MaterialTheme.shapes.small,
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(text, color = if (ok) Palette.success else Palette.error, fontSize = 16.sp)
            if (fix != null) OutlinedButton(onClick = fix.second) { Text(fix.first, color = Palette.text) }
        }
    }
}

/** The extra step many phone makers hide: dontkillmyapp.com lists them. */
private fun brandSteps(manufacturer: String): String? = when (manufacturer.lowercase()) {
    "samsung" -> "Samsung also needs this: Settings → Battery → Background usage limits. Turn off " +
        "\"Put unused apps to sleep\", and make sure Finding Phone is not in Sleeping apps or Deep sleeping apps. " +
        "You can add it to Never sleeping apps."
    else -> null
}

@Composable
private fun BrandStepsCard(manufacturer: String) {
    val steps = brandSteps(manufacturer) ?: return
    Surface(
        color = Palette.card,
        border = BorderStroke(1.dp, Palette.border),
        shape = androidx.compose.material3.MaterialTheme.shapes.small,
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Extra step for your phone", color = Palette.text, fontSize = 16.sp)
            Text(steps, color = Palette.textSecondary, fontSize = 13.sp)
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    reason: String,
    granted: Boolean,
    action: String,
    hint: String? = null,
    fallback: Pair<String, () -> Unit>? = null,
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
                if (hint != null) Text(hint, color = Palette.textSecondary, fontSize = 13.sp)
                if (fallback != null) OutlinedButton(onClick = fallback.second) { Text(fallback.first, color = Palette.text) }
            }
        }
    }
}

/** Starts a settings screen; false when this phone has no such screen or refuses it. */
private fun startOrFalse(context: android.content.Context, intent: Intent): Boolean = try {
    context.startActivity(intent)
    true
} catch (e: Exception) {
    false
}

/** This app's own page in Settings, where Battery → Unrestricted can be chosen. */
private fun openAppSettings(context: android.content.Context) {
    startOrFalse(context, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
}


@Composable
private fun PairingCard(
    paired: Boolean,
    bluetoothOk: Boolean,
    linkState: LinkState,
    typed: String,
    onTyped: (String) -> Unit,
    error: String?,
    onScan: () -> Unit,
    onUseTyped: () -> Unit,
    onUnpair: () -> Unit,
) {
    Surface(
        color = Palette.card,
        border = BorderStroke(1.dp, Palette.border),
        shape = androidx.compose.material3.MaterialTheme.shapes.small,
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Mac pairing", color = Palette.text, fontSize = 16.sp)
            if (paired) {
                Text("Paired", color = Palette.success)
                Text(
                    when {
                        !bluetoothOk -> "Bluetooth permission is missing, so the Mac cannot find this phone."
                        linkState == LinkState.BLUETOOTH_OFF -> "Bluetooth is off, so this phone can't be found."
                        linkState == LinkState.READY -> "Ready to be found by your Mac."
                        else -> "Starting…"
                    },
                    color = if (linkState == LinkState.READY && bluetoothOk) Palette.textSecondary else Palette.warning,
                    fontSize = 13.sp,
                )
                OutlinedButton(onClick = onUnpair) { Text("Unpair", color = Palette.text) }
            } else {
                Text(
                    "Open Finding Phone on your Mac, choose Pair a phone, then scan its code.",
                    color = Palette.textSecondary, fontSize = 13.sp,
                )
                Button(onClick = onScan, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text("Scan the code") }
                OutlinedTextField(
                    value = typed, onValueChange = onTyped, singleLine = true,
                    label = { Text("or type the code") }, modifier = Modifier.fillMaxWidth(),
                )
                OutlinedButton(onClick = onUseTyped, enabled = typed.isNotBlank()) { Text("Pair", color = Palette.text) }
                if (error != null) Text(error, color = Palette.error, fontSize = 13.sp)
            }
        }
    }
}

/** Pick the ring sound. Preview plays a few seconds quietly; the real ring is loud at full alarm volume. */
@Composable
private fun SoundCard() {
    val context = LocalContext.current
    val choice = remember { SoundChoice(context) }
    val preview = remember { SoundPreview(context) }
    var selected by remember { mutableStateOf(choice.selected) }
    DisposableEffect(Unit) { onDispose { preview.stop() } }
    Surface(
        color = Palette.card,
        border = BorderStroke(1.dp, Palette.border),
        shape = androidx.compose.material3.MaterialTheme.shapes.small,
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Ring sound", color = Palette.text, fontSize = 16.sp)
            Text(
                "Used for Test ring and when your Mac rings the phone. Preview is quiet.",
                color = Palette.textSecondary, fontSize = 13.sp,
            )
            RingSound.entries.forEach { sound ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = selected == sound, onClick = {
                        selected = sound
                        choice.selected = sound
                    })
                    Text(sound.label, color = Palette.text, modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = { preview.play(sound) }) { Text("Preview", color = Palette.text) }
                }
            }
        }
    }
}
