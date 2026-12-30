package dev.noelnovo.plusboard.ui.capture

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import dev.noelnovo.plusboard.settings.Prefs
import dev.noelnovo.plusboard.ui.AccessibilityScreen
import dev.noelnovo.plusboard.ui.common.TestFixtures
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Background capture must explain itself before it can be turned on. */
class CaptureDisclosureTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Before
    fun setUp() = TestFixtures.clearAppStateAndPrefs(context)

    @Test
    fun decliningTheDisclosureKeepsCaptureOff() {
        composeRule.setContent { AccessibilityScreen(composeRule.activity) }
        composeRule.onNodeWithText("Set up background capture").performClick()
        composeRule.onNodeWithText("Allow background capture?").assertIsDisplayed()
        composeRule.onNodeWithText("No thanks").performClick()
        composeRule.onNodeWithText("Allow background capture?").assertDoesNotExist()
        assertFalse(Prefs.captureConsent(context))
    }
}
