package dev.noelnovo.clipshare.ui.main.shared

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import dev.noelnovo.clipshare.settings.Prefs
import dev.noelnovo.clipshare.state.AppState
import dev.noelnovo.clipshare.ui.main.MainScreenBaseTest

@RunWith(AndroidJUnit4::class)
class MainScreenCommonTest : MainScreenBaseTest() {

    @Before
    fun setClientMode() {
        AppState.setAppMode(Prefs.APP_MODE_CLIENT)
        mainScreen.setContent()
    }

    @Test
    fun toggleSwitchInvokesCallback() {
        mainScreen.assertTextDisplayed("Stopped")
        mainScreen.clickToggle()

        composeRule.runOnIdle {
            assertEquals(1, mainScreen.toggleCount)
        }
    }
}
