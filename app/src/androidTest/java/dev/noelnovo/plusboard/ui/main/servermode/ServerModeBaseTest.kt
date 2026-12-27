package dev.noelnovo.plusboard.ui.main.servermode

import org.junit.Before
import dev.noelnovo.plusboard.settings.Prefs
import dev.noelnovo.plusboard.state.AppState
import dev.noelnovo.plusboard.ui.main.MainScreenBaseTest

/** Shared setup for server-mode main-screen tests. */
abstract class ServerModeBaseTest : MainScreenBaseTest() {

    @Before
    open fun setServerMode() {
        AppState.setAppMode(Prefs.APP_MODE_SERVER)
        mainScreen.setContent()
    }
}
