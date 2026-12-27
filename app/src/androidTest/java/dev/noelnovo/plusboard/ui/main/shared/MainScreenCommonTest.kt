package dev.noelnovo.plusboard.ui.main.shared

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import dev.noelnovo.plusboard.settings.Prefs
import dev.noelnovo.plusboard.state.AppState
import dev.noelnovo.plusboard.ui.main.MainScreenBaseTest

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
