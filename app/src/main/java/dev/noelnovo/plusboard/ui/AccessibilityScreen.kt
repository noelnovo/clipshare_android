package dev.noelnovo.plusboard.ui

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.noelnovo.plusboard.settings.Prefs
import dev.noelnovo.plusboard.state.AppState

@Composable
fun AccessibilityScreen(context: Context) {
    val connected by AppState.accessibilityConnected.collectAsState()

    var enabledInSettings by remember { mutableStateOf(isAccessibilityEnabled(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                enabledInSettings = isAccessibilityEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var consent by remember { mutableStateOf(Prefs.captureConsent(context)) }
    var showDisclosure by remember { mutableStateOf(false) }
    val openAndroidSettings = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }

    val capturing = connected && enabledInSettings && consent
    val indicatorColor = when {
        capturing -> Color(0xFF2E7D32)
        enabledInSettings -> Color(0xFFF9A825)
        else -> Color(0xFF9E9E9E)
    }
    val status = when {
        capturing -> "Capturing clipboard in the background"
        enabledInSettings && !consent -> "Paused until you allow background capture"
        enabledInSettings -> "Enabled in system settings, but the service is not running"
        else -> "Disabled"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(12.dp)
                            .background(indicatorColor, CircleShape)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(status, style = MaterialTheme.typography.titleSmall)
                }
                if (enabledInSettings && consent && !capturing) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "The service can be silently dropped when the app is updated. " +
                            "Open Android's Accessibility settings and toggle Plusboard off and on.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else if (!enabledInSettings) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Android 10+ hides the clipboard from background apps. An accessibility " +
                            "service lets Plusboard capture copies made in other apps.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { if (consent) openAndroidSettings() else showDisclosure = true },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (consent) "Open Android accessibility settings" else "Set up background capture") }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("How capture works", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                Text(
                    "With this setting on, Plusboard notices when you copy to the clipboard " +
                        "and sends it — even while Plusboard is in the background.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }

    if (showDisclosure) {
        CaptureDisclosureDialog(
            onAgree = {
                Prefs.setCaptureConsent(context, true)
                consent = true
                showDisclosure = false
                if (!enabledInSettings) openAndroidSettings()
            },
            onDecline = { showDisclosure = false },
        )
    }
}

/** Says what background capture reads and where it goes, before it can be turned on. */
@Composable
private fun CaptureDisclosureDialog(onAgree: () -> Unit, onDecline: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDecline,
        title = { Text("Allow background capture?") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    "Plusboard uses Android's accessibility service to notice when you copy " +
                        "something in another app.",
                )
                Text(
                    "It reads the text you select and the text or images you copy, and sends what " +
                        "you copy to the devices you connected, even when Plusboard is closed or not in use. " +
                        "This can include private things, such as a password or a code.",
                )
                Text(
                    "It does not record what you type, and nothing is sent to the developer. " +
                        "You can turn it off at any time in Android's accessibility settings.",
                )
            }
        },
        confirmButton = { TextButton(onClick = onAgree) { Text("Agree") } },
        dismissButton = { TextButton(onClick = onDecline) { Text("No thanks") } },
    )
}

private fun isAccessibilityEnabled(context: Context): Boolean {
    val expected = "${context.packageName}/${context.packageName}.accessibility.PlusboardAccessibilityService"
    val enabled = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
    ) ?: return false
    return enabled.split(':').any { it.equals(expected, ignoreCase = true) }
}