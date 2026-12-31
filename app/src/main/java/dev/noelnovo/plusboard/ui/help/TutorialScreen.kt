package dev.noelnovo.plusboard.ui.help

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.journeyapps.barcodescanner.CaptureActivity
import dev.noelnovo.plusboard.certs.CertStore
import dev.noelnovo.plusboard.certs.QrCodes
import dev.noelnovo.plusboard.help.ErrorHint
import dev.noelnovo.plusboard.help.HelpTopic
import dev.noelnovo.plusboard.help.OtherDevice
import dev.noelnovo.plusboard.help.SetupPlan
import dev.noelnovo.plusboard.help.SetupStep
import dev.noelnovo.plusboard.history.ClipItem
import dev.noelnovo.plusboard.logs.Log
import dev.noelnovo.plusboard.settings.Prefs
import dev.noelnovo.plusboard.state.AppState
import dev.noelnovo.plusboard.state.WifiDirectPeer
import dev.noelnovo.plusboard.util.Constants
import dev.noelnovo.plusboard.util.rememberNetworkState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The first-run tutorial. The questions come first, one tap each. Then a single
 * page tells what to do on the other device for those answers. Scanning the code
 * there saves the settings and turns on the sync, and the last page tries it.
 * Leaving before that changes nothing.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TutorialScreen(
    onSkip: () -> Unit,
    onStartSync: () -> Unit,
    onConnectWifiDirect: (WifiDirectPeer) -> Unit,
    onOpenHelp: (HelpTopic?) -> Unit,
    onFinish: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var step by rememberSaveable { mutableStateOf(SetupStep.DEVICE) }
    var device by rememberSaveable { mutableStateOf<OtherDevice?>(null) }
    var sameNetwork by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var showsCode by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var encryption by rememberSaveable { mutableStateOf(true) }
    var working by remember { mutableStateOf(false) }
    var codeReady by remember { mutableStateOf(false) }

    val plan = SetupPlan(
        device = device ?: OtherDevice.WINDOWS,
        sameNetwork = sameNetwork ?: true,
        showsCode = showsCode ?: false,
        wantsEncryption = encryption,
    )
    val steps = plan.steps()
    val index = steps.indexOf(step)
    val linked = isLinked()
    val save: (SetupPlan, then: () -> Unit) -> Unit = { chosen, then ->
        working = true
        scope.launch {
            val saved = runCatching { withContext(Dispatchers.IO) { chosen.apply(context.applicationContext) } }
            working = false
            saved
                .onSuccess { then() }
                .onFailure {
                    Log.e("Tutorial", "saving the settings failed", it)
                    Toast.makeText(context, "Could not save the settings: ${it.message}", Toast.LENGTH_LONG).show()
                }
        }
    }

    val connect: (encrypted: Boolean) -> Unit = { encrypted ->
        encryption = encrypted
        save(plan.copy(wantsEncryption = encrypted)) {
            onStartSync()
            step = SetupStep.TRY
        }
    }
    val finishLinux = {
        save(plan) {
            // A sync that was already on has to use the new settings.
            if (AppState.running.value) onStartSync()
            onFinish()
        }
    }

    // Until it connects, the way back stays open to change an answer.
    val canGoBack = index > 0 && !(step == SetupStep.TRY && linked)
    BackHandler(enabled = index > 0) {
        if (!canGoBack) onFinish() else if (!working) step = steps[index - 1]
    }

    val scan = rememberCodeScanner { connect(true) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Set up Plusboard") },
                actions = {
                    if (step != SetupStep.TRY) TextButton(onClick = onSkip, enabled = !working) { Text("Skip") }
                },
            )
        },
        bottomBar = {
            // The questions have no button: tapping an answer goes on.
            val action: Pair<String, () -> Unit>? = when (step) {
                SetupStep.LINUX -> "I knew that" to finishLinux
                SetupStep.CONNECT ->
                    if (plan.hosts) "The other phone has scanned it" to { connect(true) }
                    else "Scan the QR code" to scan
                SetupStep.TRY -> "Finish" to onFinish
                else -> null
            }
            Row(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (canGoBack) {
                    OutlinedButton(onClick = { step = steps[index - 1] }, enabled = !working) { Text("Back") }
                }
                action?.let { (label, onClick) ->
                    Button(
                        onClick = onClick,
                        enabled = !working && (step != SetupStep.CONNECT || !plan.hosts || codeReady),
                        modifier = Modifier.weight(1f),
                    ) { Text(label) }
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
                        SetupStep.DEVICE -> DeviceStep(device) {
                            device = it
                            step = if (it == OtherDevice.LINUX) SetupStep.LINUX else SetupStep.NETWORK
                        }
                        SetupStep.LINUX -> LinuxStep { onOpenHelp(HelpTopic.LINUX) }
                        SetupStep.NETWORK -> NetworkStep(plan.device, sameNetwork) {
                            sameNetwork = it
                            step = if (plan.device == OtherDevice.PHONE) SetupStep.ROLE else SetupStep.CONNECT
                        }
                        SetupStep.ROLE -> RoleStep(showsCode) {
                            showsCode = it
                            step = SetupStep.CONNECT
                        }
                        SetupStep.CONNECT -> when {
                            plan.device == OtherDevice.WINDOWS -> ConnectWindowsStep(plan, connect)
                            plan.hosts -> ShowCodeStep(plan, connect) { codeReady = it }
                            else -> ScanPhoneStep(plan, connect)
                        }
                        SetupStep.TRY -> TryStep(plan, linked, onConnectWifiDirect, onOpenHelp)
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

/** An answer. Tapping it goes on; [selected] marks the last answer after going back. */
@Composable
private fun Choice(label: String, detail: String, selected: Boolean, onSelect: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { if (selected) stateDescription = "Chosen before" }
            .clickable(role = Role.Button, onClick = onSelect),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        ),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 18.dp)) {
            Text(label, style = MaterialTheme.typography.titleMedium)
            Text(detail, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun DeviceStep(selected: OtherDevice?, onSelect: (OtherDevice) -> Unit) {
    Title("Copy on one device, paste on the other")
    Body("What do you want to connect to this phone?")
    OtherDevice.entries.forEach { device ->
        val detail = when (device) {
            OtherDevice.WINDOWS -> "You install a small program on it"
            OtherDevice.PHONE -> "Have both phones at hand"
            OtherDevice.LINUX -> "You know what you are doing"
        }
        Choice(device.label, detail, device == selected) { onSelect(device) }
    }
    Hint("Do you have more devices? Start with one, and add the others later.")
}

@Composable
private fun NetworkStep(device: OtherDevice, selected: Boolean?, onSelect: (Boolean) -> Unit) {
    val network by rememberNetworkState()
    val windows = device == OtherDevice.WINDOWS
    Title(if (windows) "Is the computer on the same network as this phone?" else "Are both phones on the same Wi-Fi?")
    Choice(
        "Yes",
        if (windows) "The same Wi-Fi, or a cable to the same router" else "The easiest option",
        selected == true,
    ) { onSelect(true) }
    Choice("No, or there is no Wi-Fi", "They connect directly to each other, with Wi-Fi Direct", selected == false) {
        onSelect(false)
    }
    if (!network.onLocalNetwork) Hint("This phone is not on Wi-Fi right now.")
}

@Composable
private fun RoleStep(selected: Boolean?, onSelect: (Boolean) -> Unit) {
    Title("Which phone is this?")
    Body("One phone shows a QR code, and the other one scans it.")
    Choice("The first one", "It shows the code. Choose the phone that is usually at home or turned on", selected == true) {
        onSelect(true)
    }
    Choice("The second one", "It scans the code that the first one shows", selected == false) { onSelect(false) }
}

@Composable
private fun Warning(text: String) = Notice(text, MaterialTheme.colorScheme.tertiaryContainer)

@Composable
private fun Success(text: String) = Notice(text, MaterialTheme.colorScheme.primaryContainer)

@Composable
private fun Notice(text: String, color: Color) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = color),
    ) { Text(text, Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium) }
}

@Composable
private fun LinuxStep(onOpenHelp: () -> Unit) {
    Title("You use Linux")
    Body("Then you do not need a tutorial. You have set up worse things than this, for fun, on a Friday night.")
    Body("It is a daemon with a config file. You will know what to do.")
    Hint("And yes, we know that you use Arch.")
    TextButton(onClick = onOpenHelp) { Text("Fine, show me the commands") }
}

/** A thing to do, with its number. */
@Composable
private fun Task(number: Int, text: String, content: @Composable () -> Unit = {}) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "$number",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        Column(Modifier.weight(1f).padding(top = 3.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Body(text)
            content()
        }
    }
}

/** What only a few need, closed until they ask for it. */
@Composable
private fun Expandable(label: String, content: @Composable () -> Unit) {
    var open by rememberSaveable(label) { mutableStateOf(false) }
    TextButton(onClick = { open = !open }) { Text(label) }
    if (open) content()
}

@Composable
private fun ConnectWindowsStep(plan: SetupPlan, onConnect: (encrypted: Boolean) -> Unit) {
    Title("Now, on the computer")
    Task(1, "Download Plusboard from this page and open the installer.") {
        DownloadPage()
        Hint("If Windows warns about it, tap \"More info\" and then \"Run anyway\".")
    }
    if (plan.wifiDirect) {
        Task(2, "When it asks how your devices connect, tick \"Directly, without a router (Wi-Fi Direct)\".")
    } else {
        Task(2, "Leave the options as they are, and tap Install.")
    }
    Task(3, "It shows a QR code. Scan it with the button below.")
    AlreadyScanned(onConnect)
    Expandable("I do not see a QR code") {
        BulletText("Is Plusboard installed already? Open \"Connect to Plusboard\" in the Start menu of the computer.")
        if (plan.wifiDirect) {
            BulletText(
                "To add Wi-Fi Direct to it, run the installer again and untick \"Keep the settings that I have\".",
            )
        }
        ImportFile { onConnect(true) }
        if (!plan.wifiDirect) {
            BulletText("Did you turn off encryption in the installer? Then there is no code.")
            ConnectWithoutEncryption(onConnect)
        }
    }
}

@Composable
private fun ScanPhoneStep(plan: SetupPlan, onConnect: (encrypted: Boolean) -> Unit) {
    Title("Now, on the first phone")
    Task(1, "Install Plusboard and open it.")
    Task(2, "Choose \"${OtherDevice.PHONE.label}\", give the same answer about the Wi-Fi, and choose \"The first one\".")
    Task(3, "It shows a QR code. Scan it with the button below.")
    if (plan.wifiDirect) Hint("Leave Wi-Fi turned on, on both phones, even without a network.")
    AlreadyScanned(onConnect)
    if (!plan.wifiDirect) {
        Expandable("The first phone does not use encryption") { ConnectWithoutEncryption(onConnect) }
    }
}

@Composable
private fun ShowCodeStep(
    plan: SetupPlan,
    onConnect: (encrypted: Boolean) -> Unit,
    onReady: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    // Each code holds a new certificate. The ones shown before stay valid.
    val code by produceState<Result<Bitmap>?>(null) {
        onReady(false)
        value = withContext(Dispatchers.IO) {
            runCatching {
                SetupPlan.ensureServerCertificate(context.applicationContext)
                checkNotNull(QrCodes.encode(checkNotNull(QrCodes.clientCertQrContent(context)), QR_SIZE))
            }.onFailure { Log.e("Tutorial", "creating the QR code failed", it) }
        }
        onReady(value?.isSuccess == true)
    }
    Title("Scan this with the other phone")
    Hint(
        "On the other phone, open Plusboard, choose \"${OtherDevice.PHONE.label}\", give the same answer about the " +
            "Wi-Fi, and choose \"The second one\".",
    )
    code?.onSuccess {
        Image(
            bitmap = it.asImageBitmap(),
            contentDescription = "QR code for the other phone",
            modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth(),
        )
        Hint("It holds a private key. Do not share a picture of it.")
    }?.onFailure {
        Warning("The code could not be created. Go back and try again.")
    } ?: Waiting("Creating the code...")
    if (plan.wifiDirect) Hint("Leave Wi-Fi turned on, on both phones, even without a network.")
    if (!plan.wifiDirect) {
        Expandable("Connect without encryption") { ConnectWithoutEncryption(onConnect) }
    }
}

private const val QR_SIZE = 1024

@Composable
private fun AlreadyScanned(onConnect: (encrypted: Boolean) -> Unit) {
    val context = LocalContext.current
    val stored = remember { CertStore.clientCerts(context).isNotEmpty() }
    if (stored) TextButton(onClick = { onConnect(true) }) { Text("This phone has scanned it before") }
}

@Composable
private fun ConnectWithoutEncryption(onConnect: (encrypted: Boolean) -> Unit) {
    Warning(
        "Without encryption, someone else on the same Wi-Fi could read what you copy, passwords included. It has to be " +
            "off on both devices.",
    )
    OutlinedButton(onClick = { onConnect(false) }) { Text("Connect without encryption") }
}

@Composable
private fun ImportFile(onImported: () -> Unit) {
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        when {
            uri == null -> Unit
            CertStore.importClientP12(context, uri) -> onImported()
            else -> Toast.makeText(context, "This file is not a Plusboard certificate", Toast.LENGTH_LONG).show()
        }
    }
    BulletText("Do you have a .p12 file instead?")
    OutlinedButton(onClick = { picker.launch("*/*") }) { Text("Import the file") }
}

/** Opens the camera, and calls [onScanned] once the certificate of the code is stored. */
@Composable
private fun rememberCodeScanner(onScanned: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val content = result.data?.getStringExtra("SCAN_RESULT")
        when {
            result.resultCode != Activity.RESULT_OK || content == null -> Unit
            CertStore.importFromQrContent(context, content) -> onScanned()
            else -> Toast.makeText(context, "This is not a Plusboard QR code", Toast.LENGTH_LONG).show()
        }
    }
    return { launcher.launch(Intent(context, CaptureActivity::class.java)) }
}

@Composable
private fun DownloadPage() {
    val context = LocalContext.current
    Text(
        Constants.App.WEBSITE_URL.removePrefix("https://"),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
    )
    OutlinedButton(
        onClick = {
            runCatching {
                context.startActivity(
                    Intent.createChooser(
                        Intent(Intent.ACTION_SEND)
                            .setType("text/plain")
                            .putExtra(Intent.EXTRA_TEXT, Constants.App.WEBSITE_URL),
                        "Send the link to your computer",
                    )
                )
            }
        },
    ) { Text("Share the link") }
}

@Composable
private fun isLinked(): Boolean {
    val mode by AppState.appMode.collectAsState()
    val connected by AppState.connected.collectAsState()
    val clients by AppState.serverClientCount.collectAsState()
    return AppState.hasPeers(mode, connected, clients)
}

@Composable
private fun Waiting(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        Body(text)
    }
}

/** The answer and the state of the connection decide what there is to do. */
@Composable
private fun TryStep(
    plan: SetupPlan,
    linked: Boolean,
    onConnectWifiDirect: (WifiDirectPeer) -> Unit,
    onOpenHelp: (HelpTopic?) -> Unit,
) {
    val context = LocalContext.current
    val serverName by AppState.serverName.collectAsState()
    val error by AppState.lastError.collectAsState()
    val peers by AppState.wifiDirectPeers.collectAsState()
    val connectingPeer by AppState.wifiDirectConnectingPeer.collectAsState()
    val history by AppState.history.collectAsState()
    val startedAt = rememberSaveable { System.currentTimeMillis() }
    var sent by rememberSaveable { mutableStateOf<String?>(null) }
    var sendFailed by rememberSaveable { mutableStateOf(false) }
    val received = history.firstOrNull { it.incoming && it.ts >= startedAt }
    val network by rememberNetworkState()

    Title(
        when {
            !linked -> "Connecting"
            sent != null && received != null -> "It works"
            else -> "Connected. Try it"
        }
    )
    if (!linked) {
        Waiting(
            when {
                connectingPeer != null -> "Connecting to $connectingPeer..."
                plan.hosts -> "Waiting for the other phone..."
                else -> "Looking for the other device..."
            }
        )
        if (plan.wifiDirect && !plan.hosts && connectingPeer == null) {
            if (peers.isEmpty()) Hint("The devices nearby appear here.") else Body("Tap the other device:")
            peers.forEach { peer ->
                OutlinedButton(onClick = { onConnectWifiDirect(peer) }, modifier = Modifier.fillMaxWidth()) {
                    Text(peer.name)
                }
            }
        }
        val problem = error
        if (problem != null) {
            val hint = ErrorHint.forError(problem)
            Warning(hint?.suggestion ?: problem)
            TextButton(onClick = { onOpenHelp(hint?.topic) }) { Text("Get help") }
        } else {
            if (!plan.wifiDirect && !network.onLocalNetwork) {
                Warning("This phone is not on Wi-Fi. Connect it to the same network as the other device.")
            }
            if (network.vpn) Hint("A VPN is on. Turn it off if this takes long.")
            Hint(
                when {
                    plan.device == OtherDevice.WINDOWS -> "Go on in the installer of the computer until it finishes."
                    plan.hosts -> "The other phone connects by itself after scanning the code."
                    else -> "On the first phone, tap \"The other phone has scanned it\"."
                }
            )
            TextButton(onClick = { onOpenHelp(HelpTopic.NOT_FOUND) }) { Text("It does not connect") }
        }
        return
    }

    Body(if (serverName != null) "Connected to $serverName." else "The other device is connected.")
    if (plan.device == OtherDevice.WINDOWS) Hint("You can finish the installer on the computer now.")
    Text("1. From this phone", style = MaterialTheme.typography.titleMedium)
    Button(
        onClick = {
            val text = "Hello from ${Prefs.deviceName(context)}"
            sendFailed = AppState.service?.send(text) != true
            sent = if (sendFailed) null else text
        },
        modifier = Modifier.fillMaxWidth(),
    ) { Text(if (sent == null) "Send a test" else "Send it again") }
    when {
        sendFailed -> Warning("It could not be sent. Try again in a moment.")
        sent != null -> Success(
            (if (plan.device == OtherDevice.WINDOWS) "Sent. On the computer, press Ctrl + V in any text box."
            else "Sent. On the other phone, paste it in any text box.") + " You should see \"$sent\".",
        )
    }
    Text("2. From the other device", style = MaterialTheme.typography.titleMedium)
    if (received == null) {
        Body("Copy some text on the other device. It appears here.")
    } else {
        val clip = received.clip
        Success(
            if (clip is ClipItem.Text) "Received: \"${clip.text.take(RECEIVED_PREVIEW)}\". You can paste it now in any app."
            else "Received an image. You can paste it now in any app.",
        )
    }
    Hint("Android hides from Plusboard what you copy in other apps. To send that too, there is one more step.")
    TextButton(onClick = { onOpenHelp(HelpTopic.OTHER_APPS) }) { Text("Send what I copy in other apps") }
}

private const val RECEIVED_PREVIEW = 100
