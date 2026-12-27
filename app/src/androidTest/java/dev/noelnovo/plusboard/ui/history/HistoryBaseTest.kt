package dev.noelnovo.plusboard.ui.history

import org.junit.Before
import dev.noelnovo.plusboard.settings.Prefs
import dev.noelnovo.plusboard.state.AppState
import dev.noelnovo.plusboard.ui.main.MainScreenBaseTest

/** Shared setup for history-rendering tests. */
abstract class HistoryBaseTest : MainScreenBaseTest() {

    @Before
    open fun setClientMode() {
        AppState.setAppMode(Prefs.APP_MODE_CLIENT)
        mainScreen.setContent()
    }
}
