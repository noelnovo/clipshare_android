package dev.noelnovo.plusboard

import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch
import dev.noelnovo.plusboard.certs.CertStore
import dev.noelnovo.plusboard.clipboard.ClipboardPusher
import dev.noelnovo.plusboard.help.HelpTopic
import dev.noelnovo.plusboard.logs.Log
import dev.noelnovo.plusboard.settings.Prefs
import dev.noelnovo.plusboard.state.AppState
import dev.noelnovo.plusboard.state.WifiDirectPeer
import dev.noelnovo.plusboard.ui.CertificatePickerDialog
import dev.noelnovo.plusboard.ui.NavHelpIcon
import dev.noelnovo.plusboard.ui.NavSaveIcon
import dev.noelnovo.plusboard.ui.help.HelpScreen
import dev.noelnovo.plusboard.ui.help.TutorialScreen
import dev.noelnovo.plusboard.ui.navigation.AppBottomBar
import dev.noelnovo.plusboard.ui.navigation.AppNavigationHost
import dev.noelnovo.plusboard.ui.navigation.AppScreen
import dev.noelnovo.plusboard.ui.navigation.AppSideBar
import dev.noelnovo.plusboard.ui.navigation.index
import dev.noelnovo.plusboard.ui.theme.PlusboardTheme
import dev.noelnovo.plusboard.util.Constants

class MainActivity : ComponentActivity() {

    private var pendingSyncStart = false

    private val syncPermissions = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        if (pendingSyncStart) {
            pendingSyncStart = false
            if (missing(wifiDirectPermission).isEmpty()) {
                AppState.restartSync(this)
            } else {
                AppState.onError(Constants.WifiDirect.PERMISSION_DENIED)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.init(this)
        Log.i("MainActivity", "onCreate")
        AppState.loadHistory(this)
        AppState.setAppMode(Prefs.appMode(this))
        handleCertIntent(intent)

        setContent {
            PlusboardTheme {
                PlusboardApp()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleCertIntent(intent)
    }

    /** Opens the certificate picker when launched from the tile/notification. */
    private fun handleCertIntent(intent: Intent?) {
        val i = intent ?: return
        val name = i.getStringExtra(Constants.Extras.CERT_PEER_NAME) ?: return
        val address = i.getStringExtra(Constants.Extras.CERT_PEER_ADDRESS).orEmpty()
        if (name.isBlank() && address.isBlank()) return
        AppState.onCertificateRequired(
            WifiDirectPeer(name.ifBlank { address }, address, 0, isGroupOwner = false),
        )
        i.removeExtra(Constants.Extras.CERT_PEER_NAME)
        i.removeExtra(Constants.Extras.CERT_PEER_ADDRESS)
    }

    private fun cancelCertNotification() {
        getSystemService(NotificationManager::class.java)?.cancel(Constants.Notification.CERT_ID)
    }

    private val wifiDirectPermission =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) Manifest.permission.NEARBY_WIFI_DEVICES
        else Manifest.permission.ACCESS_FINE_LOCATION

    private fun missing(vararg permissions: String): List<String> = permissions.filter {
        ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
    }

    /**
     * Starts the sync, or restarts it with the current settings. Asks for what
     * Android needs at this point: Wi-Fi Direct cannot start without its
     * permission, but the notification is optional.
     */
    private fun startOrRestartSync() {
        val needed = if (Prefs.wifiDirectEnabled(this)) missing(wifiDirectPermission) else emptyList()
        val optional = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            missing(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            emptyList()
        }
        if (needed.isEmpty()) AppState.restartSync(this) else pendingSyncStart = true
        // Android shows one request at a time, so they go together.
        if (needed.isNotEmpty() || optional.isNotEmpty()) {
            syncPermissions.launch((needed + optional).toTypedArray())
        }
    }

    private fun connectWifiDirect(peer: WifiDirectPeer) {
        val certs = CertStore.clientCerts(this)
        val selected = Prefs.wifiDirectCertId(this, peer.address, peer.name)
        val service = AppState.service
        when {
            service == null -> AppState.onError("Start sync first")
            certs.isEmpty() -> AppState.onError("No client certificate. Import one in Settings.")
            selected != null && certs.any { it.id == selected } -> service.connectToWifiDirectPeer(peer)
            certs.size == 1 -> {
                Prefs.setWifiDirectCertId(this, peer.address, peer.name, certs[0].id)
                service.connectToWifiDirectPeer(peer)
            }
            else -> AppState.onCertificateRequired(peer)
        }
    }

    /** What covers the whole app. The screens stay behind, with their unsaved changes. */
    private enum class Overlay { NONE, HELP, TUTORIAL }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun PlusboardApp() {
        val context = LocalContext.current
        val logsEnabled = Prefs.logsEnabled(context)
        val screens = AppScreen.ordered(logsEnabled)
        val pagerState = rememberPagerState(pageCount = { screens.size })
        val scope = rememberCoroutineScope()
        var saveSettings by remember { mutableStateOf<(() -> Unit)?>(null) }
        var overlay by rememberSaveable {
            mutableStateOf(if (Prefs.onboardingNeeded(context)) Overlay.TUTORIAL else Overlay.NONE)
        }
        var helpTopic by rememberSaveable { mutableStateOf<HelpTopic?>(null) }
        var settingsVersion by rememberSaveable { mutableIntStateOf(0) }
        val openHelp: (HelpTopic?) -> Unit = { topic ->
            helpTopic = topic
            overlay = Overlay.HELP
        }
        val pendingCertPeer by AppState.pendingCertPeer.collectAsState()

        val currentPage = pagerState.currentPage.coerceAtMost(screens.lastIndex)
        val currentScreen = screens[currentPage]
        val wide = LocalConfiguration.current.screenWidthDp >= SIDE_BAR_MIN_WIDTH_DP
        val selectScreen: (AppScreen) -> Unit = { screen ->
            scope.launch { pagerState.animateScrollToPage(screens.indexOf(screen)) }
        }

        // When the Logs screen is removed (advanced toggle), land on a valid page.
        LaunchedEffect(screens.size) {
            if (pagerState.currentPage >= screens.size) {
                pagerState.scrollToPage((screens.size - 1).coerceAtLeast(0))
            }
        }

        BackHandler(enabled = currentScreen != AppScreen.Main) {
            scope.launch { pagerState.animateScrollToPage(AppScreen.Main.index(logsEnabled)) }
        }

        Scaffold(
            // Screen readers must not reach what the help or the tutorial covers.
            modifier = if (overlay == Overlay.NONE) Modifier else Modifier.clearAndSetSemantics {},
            topBar = {
                TopAppBar(
                    title = { Text(stringResource(currentScreen.titleRes)) },
                    actions = {
                        IconButton(
                            onClick = { openHelp(null) },
                            modifier = Modifier.semantics { contentDescription = "Help" },
                        ) { NavHelpIcon() }
                        if (currentScreen == AppScreen.Settings) {
                            Button(
                                onClick = { saveSettings?.invoke() },
                                enabled = saveSettings != null,
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            ) {
                                NavSaveIcon()
                                Spacer(Modifier.width(6.dp))
                                Text("Save")
                            }
                        }
                    },
                )
            },
            bottomBar = {
                if (!wide) AppBottomBar(currentScreen, screens, selectScreen)
            }
        ) { padding ->
            Row(Modifier.padding(padding)) {
                if (wide) AppSideBar(currentScreen, screens, selectScreen)
                AppNavigationHost(
                    context = context,
                    screens = screens,
                    pagerState = pagerState,
                    padding = PaddingValues(),
                    saveSettings = { saveSettings = it },
                    onPushText = { text -> AppState.service?.send(text) },
                    onConnectTo = { device ->
                        val svc = AppState.service
                        if (svc != null) svc.switchTo(device.host, device.port, device.tls) else {
                            Prefs.setServerHost(context, device.host)
                            Prefs.setServerPort(context, device.port)
                            AppState.startSync(context)
                        }
                    },
                    onConnectWifiDirect = ::connectWifiDirect,
                    onWaitForPeers = {
                        AppState.service?.waitForWifiDirectPeers()
                    },
                    onToggle = {
                        if (AppState.running.value) {
                            AppState.stopSync(context)
                        } else {
                            startOrRestartSync()
                        }
                    },
                    onClearHistory = { AppState.clearHistory(context) },
                    onOpenHelp = openHelp,
                    onOpenSettings = { selectScreen(AppScreen.Settings) },
                    settingsVersion = settingsVersion,
                    onSettingsBack = {
                        scope.launch { pagerState.animateScrollToPage(AppScreen.Main.index(logsEnabled)) }
                    },
                )
            }
        }

        when (overlay) {
            Overlay.NONE -> Unit
            Overlay.HELP -> HelpScreen(
                initialTopic = helpTopic,
                onClose = { overlay = Overlay.NONE },
                onStartTutorial = { overlay = Overlay.TUTORIAL },
            )
            Overlay.TUTORIAL -> TutorialScreen(
                onStartSync = {
                    Prefs.setOnboardingDone(context)
                    settingsVersion++
                    startOrRestartSync()
                },
                onConnectWifiDirect = ::connectWifiDirect,
                onOpenHelp = { topic ->
                    Prefs.setOnboardingDone(context)
                    openHelp(topic)
                },
                onSkip = {
                    Prefs.setOnboardingDone(context)
                    // A certificate may have been imported before skipping.
                    settingsVersion++
                    overlay = Overlay.NONE
                },
                onFinish = {
                    Prefs.setOnboardingDone(context)
                    settingsVersion++
                    overlay = Overlay.NONE
                    scope.launch { pagerState.scrollToPage(AppScreen.Main.index(logsEnabled)) }
                },
            )
        }

        // Global certificate picker: works from the main screen, a notification
        // and the quick-settings tile, independent of the current page.
        pendingCertPeer?.let { peer ->
            CertificatePickerDialog(
                peer = peer,
                certs = CertStore.clientCerts(context),
                selectedId = Prefs.wifiDirectCertId(context, peer.address, peer.name),
                onSelect = { cert ->
                    Prefs.setWifiDirectCertId(context, peer.address, peer.name, cert.id)
                    AppState.clearPendingCert()
                    cancelCertNotification()
                    AppState.service?.connectToWifiDirectPeer(peer)
                },
                onDismiss = {
                    AppState.clearPendingCert()
                    cancelCertNotification()
                    val svc = AppState.service
                    if (svc != null && !AppState.wifiDirectWaiting.value && !AppState.connected.value) {
                        svc.waitForWifiDirectPeers()
                    }
                },
                onOpenSettings = {
                    AppState.clearPendingCert()
                    cancelCertNotification()
                    scope.launch {
                        pagerState.animateScrollToPage(AppScreen.Settings.index(logsEnabled))
                    }
                },
            )
        }
    }

    override fun onResume() {
        super.onResume()
        AppState.appInForeground = true
        ClipboardPusher.start(this)
    }

    override fun onPause() {
        super.onPause()
        ClipboardPusher.stop(this)
        AppState.appInForeground = false
    }

    private companion object {
        const val SIDE_BAR_MIN_WIDTH_DP = 600
    }
}
