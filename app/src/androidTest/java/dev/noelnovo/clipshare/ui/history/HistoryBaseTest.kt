package dev.noelnovo.clipshare.ui.history

import org.junit.Before
import dev.noelnovo.clipshare.settings.Prefs
import dev.noelnovo.clipshare.state.AppState
import dev.noelnovo.clipshare.ui.main.MainScreenBaseTest

/** Shared setup for history-rendering tests. */
abstract class HistoryBaseTest : MainScreenBaseTest() {

    @Before
    open fun setClientMode() {
        AppState.setAppMode(Prefs.APP_MODE_CLIENT)
        mainScreen.setContent()
    }
}
