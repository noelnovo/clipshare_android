package dev.noelnovo.plusboard.ui.help

import android.app.Activity
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.journeyapps.barcodescanner.CaptureActivity
import dev.noelnovo.plusboard.certs.CertStore
import dev.noelnovo.plusboard.help.HelpTopic
import dev.noelnovo.plusboard.help.OtherDevice
import dev.noelnovo.plusboard.help.SetupPlan
import dev.noelnovo.plusboard.help.SetupStep
import dev.noelnovo.plusboard.logs.Log
import dev.noelnovo.plusboard.ui.ServerClientCertQrDialog
import dev.noelnovo.plusboard.util.Constants
import dev.noelnovo.plusboard.util.rememberNetworkState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The first-run tutorial: a few questions that end with the right settings. The
 * settings are saved at the end, so leaving early changes nothing except a
 * certificate that was already scanned.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TutorialScreen(onSkip: () -> Unit, onFinish: (start: Boolean) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var step by rememberSaveable { mutableStateOf(SetupStep.WELCOME) }
    var device by rememberSaveable { mutableStateOf<OtherDevice?>(null) }
    var sameNetwork by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var encryption by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var working by remember { mutableStateOf(false) }

    val plan = SetupPlan(
        device = device ?: OtherDevice.WINDOWS,
        sameNetwork = sameNetwork ?: true,
        wantsEncryption = encryption ?: false,
    )
    val steps = plan.steps()
    val index = steps.indexOf(step)
    val answered = when (step) {
        SetupStep.DEVICE -> device != null
        SetupStep.NETWORK -> sameNetwork != null
        SetupStep.ENCRYPTION -> encryption != null
        else -> true
    }
    val finish: (Boolean) -> Unit = { start ->
        working = true
        scope.launch {
            val saved = runCatching { withContext(Dispatchers.IO) { plan.apply(context.applicationContext) } }
            working = false
            saved
                .onSuccess { onFinish(start) }
                .onFailure {
                    Log.e("Tutorial", "saving the settings failed", it)
                    Toast.makeText(context, "Could not save the settings: ${it.message}", Toast.LENGTH_LONG).show()
                }
        }
    }

    BackHandler(enabled = index > 0 && !working) { step = steps[index - 1] }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Set up Plusboard") },
                actions = { TextButton(onClick = onSkip, enabled = !working) { Text("Skip") } },
            )
        },
        bottomBar = {
            Row(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (index > 0) {
                    OutlinedButton(
                        onClick = { step = steps[index - 1] },
                        enabled = !working,
                        modifier = Modifier.weight(1f),
                    ) { Text("Back") }
                }
                Button(
                    onClick = { if (step == SetupStep.DONE) finish(true) else step = steps[index + 1] },
                    enabled = answered && !working,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        when (step) {
                            SetupStep.WELCOME -> "Start"
                            SetupStep.DONE -> "Turn on sync"
                            else -> "Next"
                        }
                    )
                }
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            LinearProgressIndicator(
                progress = { (index + 1f) / steps.size },
                modifier = Modifier.fillMaxWidth(),
            )
            key(step) {
                Column(
                    Modifier
                        .widthIn(max = 720.dp)
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    when (step) {
                        SetupStep.WELCOME -> WelcomeStep()
                        SetupStep.DEVICE -> DeviceStep(device) { device = it }
                        SetupStep.NETWORK -> NetworkStep(device, sameNetwork) { sameNetwork = it }
                        SetupStep.ENCRYPTION -> EncryptionStep(plan.device, encryption) { encryption = it }
                        SetupStep.PREPARE -> PrepareStep(plan)
                        SetupStep.PAIR -> if (plan.showsCertificate) ShowCertificateStep() else ScanCertificateStep(plan)
                        SetupStep.DONE -> DoneStep(plan, enabled = !working) { finish(false) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Title(text: String) {
    Text(text, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
}

@Composable
private fun Body(text: String) {
    Text(text, style = MaterialTheme.typography.bodyLarge)
}

@Composable
private fun Hint(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun Choice(label: String, detail: String, selected: Boolean, onSelect: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        ),
    ) {
        Row(
            Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            RadioButton(selected = selected, onClick = null)
            Column {
                Text(label, style = MaterialTheme.typography.titleMedium)
                Text(detail, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun Choices(content: @Composable () -> Unit) {
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }
}

@Composable
private fun WelcomeStep() {
    Title("Copy on one device, paste on the other")
    Body("Plusboard keeps the clipboard of your phone and your other devices in sync, over your own network.")
    Body("Answer a few questions and the app sets itself up.")
    Hint("You can come back to this from the question mark at the top of the app.")
}

@Composable
private fun DeviceStep(selected: OtherDevice?, onSelect: (OtherDevice) -> Unit) {
    Title("What do you want to connect to this phone?")
    Choices {
        OtherDevice.entries.forEach { Choice(it.label, it.detail, it == selected) { onSelect(it) } }
    }
    Hint("Do you have more devices? Start with one, and add the others later.")
}

@Composable
private fun NetworkStep(device: OtherDevice?, selected: Boolean?, onSelect: (Boolean) -> Unit) {
    val network by rememberNetworkState()
    Title("Are both devices on the same Wi-Fi?")
    Body("They only find each other on the same network. A computer connected by cable to the same router is fine.")
    Choices {
        Choice("Yes, the same network", "The easiest option", selected == true) { onSelect(true) }
        Choice(
            "No, or there is no Wi-Fi",
            if (device == OtherDevice.LINUX) "Linux needs a shared network"
            else "Use Wi-Fi Direct, a direct link between both",
            selected == false,
        ) { onSelect(false) }
    }
    if (selected == true && !network.onLocalNetwork) {
        Warning("This phone is not on Wi-Fi right now. Connect it to the same network as the other device.")
    }
    if (selected == false && device == OtherDevice.LINUX) {
        Warning(
            "On Linux, the direct link has to be created by hand. Connect both devices to the same network " +
                "before you turn on the sync.",
        )
    }
    if (network.vpn) Hint("A VPN is on. Turn it off if the devices do not find each other.")
}

@Composable
private fun Warning(text: String) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
    ) { Text(text, Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium) }
}

@Composable
private fun EncryptionStep(device: OtherDevice, selected: Boolean?, onSelect: (Boolean) -> Unit) {
    Title("Encrypt what you copy?")
    Body(
        "Without encryption (TLS), someone else on the same Wi-Fi could read what you copy, passwords included. " +
            "To encrypt it, you scan a QR code once.",
    )
    Choices {
        Choice("Yes, encrypt it", "Recommended, and needed on shared networks", selected == true) { onSelect(true) }
        Choice("No, keep it simple", "Only for a home network that you trust", selected == false) { onSelect(false) }
    }
    if (device == OtherDevice.WINDOWS) {
        Hint("The Windows installer turns encryption on, so choose Yes unless you turned it off there.")
    }
}

@Composable
private fun PrepareStep(plan: SetupPlan) {
    Title("Get the other device ready")
    when (plan.device) {
        OtherDevice.WINDOWS -> {
            BulletText("On the computer, download the Windows installer from the page below and run it.")
            BulletText("Accept the administrator prompt. It lets Plusboard through the firewall.")
            BulletText("Plusboard starts by itself, now and each time you log in.")
            DownloadPage()
        }
        OtherDevice.LINUX -> {
            BulletText("On the computer, download the Linux program from the page below, and make it executable as plusboard.")
            BulletText("Install wl-clipboard on Wayland, or xclip on X11.")
            BulletText("Start it with this command:")
            CommandBlock("plusboard daemon")
            BulletText("If you use a firewall, allow TCP port 40403 and UDP port 40404.")
            DownloadPage()
        }
        OtherDevice.PHONE_AS_SERVER, OtherDevice.PHONE_AS_CLIENT -> {
            BulletText("Install Plusboard on the other phone and open it.")
            BulletText(
                if (plan.device == OtherDevice.PHONE_AS_SERVER) {
                    "In its tutorial, choose \"${OtherDevice.PHONE_AS_CLIENT.label}\"."
                } else {
                    "In its tutorial, choose \"${OtherDevice.PHONE_AS_SERVER.label}\"."
                }
            )
            BulletText("Give the same answers to the other questions on both phones.")
        }
    }
    if (plan.wifiDirect) {
        BulletText("Leave Wi-Fi turned on, on both devices, even without a network.")
    }
}

@Composable
private fun DownloadPage() {
    val context = LocalContext.current
    Text(
        Constants.App.DESKTOP_DOWNLOAD_URL.removePrefix("https://"),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.primary,
    )
    OutlinedButton(
        onClick = {
            runCatching {
                context.startActivity(
                    Intent.createChooser(
                        Intent(Intent.ACTION_SEND)
                            .setType("text/plain")
                            .putExtra(Intent.EXTRA_TEXT, Constants.App.DESKTOP_DOWNLOAD_URL),
                        "Send the link to your computer",
                    )
                )
            }
        },
    ) { Text("Share the link") }
}

@Composable
private fun ScanCertificateStep(plan: SetupPlan) {
    val context = LocalContext.current
    var imported by rememberSaveable { mutableStateOf(false) }
    val stored = remember(imported) { CertStore.clientCerts(context).size }
    fun report(ok: Boolean, failure: String) {
        if (ok) imported = true else Toast.makeText(context, failure, Toast.LENGTH_LONG).show()
    }
    val scanner = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val content = result.data?.getStringExtra("SCAN_RESULT")
        if (result.resultCode == Activity.RESULT_OK && content != null) {
            report(CertStore.importFromQrContent(context, content), "This is not a Plusboard QR code")
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) report(CertStore.importClientP12(context, uri), "This file is not a Plusboard certificate")
    }

    Title("Scan the QR code of the other device")
    when (plan.device) {
        OtherDevice.WINDOWS -> {
            Body("On the computer, press Windows + R, type this and press Enter. It opens an image with the code.")
            CommandBlock("%APPDATA%\\plusboard\\certs\\android-client.png")
        }
        OtherDevice.LINUX -> {
            Body("Run these commands on the computer. The last one shows the code.")
            HelpTopic.ENCRYPTION.commands?.let { CommandBlock(it) }
            Body("Then set enabled = true under [tls] in ~/.config/plusboard/config.toml, and start Plusboard again.")
        }
        else -> Body("The other phone shows it at this same step of its tutorial.")
    }
    Button(
        onClick = { scanner.launch(Intent(context, CaptureActivity::class.java)) },
        modifier = Modifier.fillMaxWidth(),
    ) { Text("Scan QR code") }
    OutlinedButton(onClick = { picker.launch("*/*") }, modifier = Modifier.fillMaxWidth()) {
        Text("Import a .p12 file instead")
    }
    when {
        imported -> Warning("Certificate added. You can go on.")
        stored > 0 -> Hint("This phone already has a certificate. Scan again only if it is for another device.")
        else -> Hint("You can also do it later, in Settings. Until then, this phone cannot connect.")
    }
}

@Composable
private fun ShowCertificateStep() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var creating by remember { mutableStateOf(false) }
    var showQr by rememberSaveable { mutableStateOf(false) }
    Title("Show the QR code to the other phone")
    Body("On the other phone, go to this same step and tap \"Scan QR code\". Then point it at this screen.")
    Button(
        onClick = {
            creating = true
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        SetupPlan.ensureServerCertificate(context.applicationContext)
                    }
                }.onFailure { Log.e("Tutorial", "creating the certificate failed", it) }
                creating = false
                // Without a certificate, the dialog says so.
                showQr = true
            }
        },
        enabled = !creating,
        modifier = Modifier.fillMaxWidth(),
    ) { Text(if (creating) "Creating the certificate..." else "Show QR code") }
    Hint("The code holds a private key. Do not share a picture of it.")
    if (showQr) ServerClientCertQrDialog(context, onDismiss = { showQr = false })
}

@Composable
private fun DoneStep(plan: SetupPlan, enabled: Boolean, onFinishWithoutSync: () -> Unit) {
    val context = LocalContext.current
    val missingCertificate = remember(plan) {
        plan.encrypted && !plan.showsCertificate && CertStore.clientCerts(context).isEmpty()
    }
    Title(if (missingCertificate) "Almost ready" else "Everything is ready")
    if (missingCertificate) {
        Warning(
            "The QR code of the other device is still missing, and this phone cannot connect without it. " +
                "Go back to scan it, or do it later in Settings.",
        )
    }
    Body(
        when {
            plan.wifiDirect ->
                "Turn on the sync, allow the permission that Android asks for, and tap the other device under " +
                    "Nearby devices."
            plan.device == OtherDevice.PHONE_AS_CLIENT ->
                "Turn on the sync, and leave it on. The other phone connects to this one."
            else ->
                "Turn on the sync. This phone looks for the other device and connects. If it does not, tap it " +
                    "under Devices."
        }
    )
    BulletText("To try it, copy some text on one device and paste it on the other.")
    BulletText(
        "Android hides what you copy in other apps. To send that too, set up background capture in the " +
            "Capture tab.",
    )
    BulletText("If something does not work, tap the question mark at the top.")
    TextButton(onClick = onFinishWithoutSync, enabled = enabled) { Text("Finish without turning on sync") }
}
