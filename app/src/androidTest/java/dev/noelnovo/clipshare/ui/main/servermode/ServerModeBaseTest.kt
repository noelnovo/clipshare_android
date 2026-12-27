package dev.noelnovo.clipshare.ui.main.servermode

import org.junit.Before
import dev.noelnovo.clipshare.settings.Prefs
import dev.noelnovo.clipshare.state.AppState
import dev.noelnovo.clipshare.ui.main.MainScreenBaseTest

/** Shared setup for server-mode main-screen tests. */
abstract class ServerModeBaseTest : MainScreenBaseTest() {

    @Before
    open fun setServerMode() {
        AppState.setAppMode(Prefs.APP_MODE_SERVER)
        mainScreen.setContent()
    }
}
