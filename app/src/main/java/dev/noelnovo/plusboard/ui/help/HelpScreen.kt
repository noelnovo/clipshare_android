package dev.noelnovo.plusboard.ui.help

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.noelnovo.plusboard.help.HelpTopic
import dev.noelnovo.plusboard.settings.Prefs
import dev.noelnovo.plusboard.state.AppState
import dev.noelnovo.plusboard.util.Constants
import dev.noelnovo.plusboard.util.rememberNetworkState

/** Help over the whole app. Opens at [initialTopic] when the user comes from a problem. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpScreen(
    initialTopic: HelpTopic?,
    onClose: () -> Unit,
    onStartTutorial: () -> Unit,
) {
    val context = LocalContext.current
    var openTopic by rememberSaveable { mutableStateOf(initialTopic) }
    val listState = rememberLazyListState()
    LaunchedEffect(Unit) {
        if (initialTopic != null) listState.scrollToItem(ITEMS_BEFORE_TOPICS + initialTopic.ordinal)
    }
    BackHandler(onBack = onClose)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Help") },
                actions = { TextButton(onClick = onClose) { Text("Close") } },
            )
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                state = listState,
                modifier = Modifier.widthIn(max = 720.dp).fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item { QuickCheckCard() }
                item {
                    Button(onClick = onStartTutorial, modifier = Modifier.fillMaxWidth()) {
                        Text("Set up step by step")
                    }
                }
                items(HelpTopic.entries, key = { it.name }) { topic ->
                    TopicCard(
                        topic = topic,
                        open = topic == openTopic,
                        onToggle = { openTopic = if (topic == openTopic) null else topic },
                    )
                }
                item {
                    OutlinedButton(
                        onClick = { openUrl(context, Constants.App.GUIDE_URL) },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Full guide on the web") }
                    OutlinedButton(
                        onClick = { openUrl(context, Constants.App.REPORT_PROBLEM_URL) },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Report a problem") }
                }
            }
        }
    }
}

/** The quick check and the tutorial button. */
private const val ITEMS_BEFORE_TOPICS = 2

/** The usual causes, checked on this phone right now. */
@Composable
private fun QuickCheckCard() {
    val network by rememberNetworkState()
    val running by AppState.running.collectAsState()
    val connected by AppState.connected.collectAsState()
    val clients by AppState.serverClientCount.collectAsState()
    val serverName by AppState.serverName.collectAsState()
    val mode by AppState.appMode.collectAsState()
    val linked = if (mode == Prefs.APP_MODE_CLIENT) connected else clients > 0 || (connected && serverName != null)

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Quick check", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (mode != Prefs.APP_MODE_WIFI_DIRECT) {
                CheckRow(
                    network.onLocalNetwork,
                    if (network.onLocalNetwork) {
                        "This phone is on a local network. Your other device must be on the same one."
                    } else {
                        "This phone is not on Wi-Fi. Connect it to the same network as your other device."
                    },
                )
            }
            if (network.vpn) CheckRow(false, "A VPN is on. It can stop devices from finding each other.")
            CheckRow(running, if (running) "Sync is on." else "Sync is off. Turn on the switch on the Main screen.")
            CheckRow(linked, if (linked) "A device is connected." else "No device is connected yet.")
        }
    }
}

@Composable
private fun CheckRow(ok: Boolean, text: String) {
    Row(
        Modifier.semantics(mergeDescendants = true) { stateDescription = if (ok) "OK" else "Needs attention" },
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier
                .padding(top = 5.dp)
                .size(10.dp)
                .background(if (ok) Color(0xFF2E7D32) else Color(0xFFF9A825), CircleShape)
        )
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun TopicCard(topic: HelpTopic, open: Boolean, onToggle: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onToggle)
                .semantics { stateDescription = if (open) "Expanded" else "Collapsed" }
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(topic.title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            Text(if (open) "\u2212" else "+", style = MaterialTheme.typography.titleMedium)
        }
        AnimatedVisibility(open) {
            Column(
                Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(topic.intro, style = MaterialTheme.typography.bodyMedium)
                topic.steps.forEach { BulletText(it) }
                topic.commands?.let { CommandBlock(it) }
                topic.note?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
internal fun BulletText(text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("\u2022", style = MaterialTheme.typography.bodyMedium)
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
internal fun CommandBlock(commands: String) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth(),
    ) {
        SelectionContainer {
            Text(
                commands,
                Modifier.padding(12.dp),
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            )
        }
    }
}

internal fun openUrl(context: Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        .onFailure { Toast.makeText(context, "No app can open $url", Toast.LENGTH_LONG).show() }
}
