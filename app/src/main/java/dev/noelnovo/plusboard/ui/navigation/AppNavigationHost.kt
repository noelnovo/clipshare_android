package dev.noelnovo.plusboard.ui.navigation

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.noelnovo.plusboard.help.HelpTopic
import dev.noelnovo.plusboard.state.DiscoveredDevice
import dev.noelnovo.plusboard.state.WifiDirectPeer
import dev.noelnovo.plusboard.ui.AccessibilityScreen
import dev.noelnovo.plusboard.ui.LogsScreen
import dev.noelnovo.plusboard.ui.MainScreen
import dev.noelnovo.plusboard.ui.SettingsScreen

/**
 * The swipeable content area of the app.
 *
 * [pagerState] is owned by the caller so the bottom navigation bar and the
 * back handler can keep it in sync. A new [settingsVersion] makes the settings
 * form read the saved values again, after something else has changed them.
 */
@Composable
fun AppNavigationHost(
    context: Context,
    screens: List<AppScreen>,
    pagerState: PagerState,
    padding: PaddingValues,
    saveSettings: ((() -> Unit)?) -> Unit,
    onPushText: (String) -> Unit,
    onConnectTo: (DiscoveredDevice) -> Unit,
    onConnectWifiDirect: (WifiDirectPeer) -> Unit,
    onWaitForPeers: () -> Unit,
    onToggle: () -> Unit,
    onClearHistory: () -> Unit,
    onSettingsBack: () -> Unit,
    onOpenHelp: (HelpTopic?) -> Unit,
    onOpenSettings: () -> Unit,
    settingsVersion: Int,
) {
    HorizontalPager(
        state = pagerState,
        modifier = Modifier
            .padding(padding)
            .fillMaxSize(),
        userScrollEnabled = true,
        beyondViewportPageCount = 1,
    ) { page ->
        when (screens[page]) {
            AppScreen.Main -> MainScreen(
                onPushText = onPushText,
                onConnectTo = onConnectTo,
                onConnectWifiDirect = onConnectWifiDirect,
                onWaitForPeers = onWaitForPeers,
                onToggle = onToggle,
                onClearHistory = onClearHistory,
                onOpenHelp = onOpenHelp,
                onOpenSettings = onOpenSettings,
            )
            AppScreen.Capture -> ReadableWidth { AccessibilityScreen(context) }
            AppScreen.Logs -> LogsScreen(context)
            AppScreen.Settings -> ReadableWidth {
                key(settingsVersion) {
                    SettingsScreen(
                        context = context,
                        onBack = onSettingsBack,
                        registerSave = saveSettings,
                    )
                }
            }
        }
    }
}

/** Keeps forms and text from stretching across a wide screen. */
@Composable
private fun ReadableWidth(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.widthIn(max = 720.dp)) { content() }
    }
}
