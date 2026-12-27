package dev.noelnovo.plusboard.ui.main.clientmode

import org.junit.Before
import dev.noelnovo.plusboard.settings.Prefs
import dev.noelnovo.plusboard.state.AppState
import dev.noelnovo.plusboard.ui.main.MainScreenBaseTest

/** Shared setup for client-mode main-screen tests. */
abstract class ClientModeBaseTest : MainScreenBaseTest() {

    @Before
    open fun setClientMode() {
        AppState.setAppMode(Prefs.APP_MODE_CLIENT)
        mainScreen.setContent()
    }
}
