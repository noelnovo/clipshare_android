package dev.noelnovo.plusboard.ui.help

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.platform.app.InstrumentationRegistry
import dev.noelnovo.plusboard.help.HelpTopic
import dev.noelnovo.plusboard.help.OtherDevice
import dev.noelnovo.plusboard.settings.Prefs
import dev.noelnovo.plusboard.ui.common.TestFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class HelpAndTutorialTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Before
    fun setUp() = TestFixtures.clearAppStateAndPrefs(context)

    private fun tap(text: String) = composeRule.onNodeWithText(text).performClick()

    @Test
    fun helpOpensAtTheTopicOfTheProblem() {
        composeRule.setContent { HelpScreen(HelpTopic.TOKEN, onClose = {}, onStartTutorial = {}) }
        composeRule.onNodeWithText(HelpTopic.TOKEN.intro).assertIsDisplayed()
        tap(HelpTopic.TOKEN.title)
        composeRule.onNodeWithText(HelpTopic.TOKEN.intro).assertDoesNotExist()
    }

    @Test
    fun tutorialCanBeSkippedFromTheFirstPage() {
        var skipped = false
        composeRule.setContent { TutorialScreen(onSkip = { skipped = true }, onFinish = {}) }
        tap("Skip")
        assertTrue(skipped)
        assertEquals(Prefs.APP_MODE_CLIENT, Prefs.appMode(context))
    }

    @Test
    fun tutorialWithoutEncryptionSavesAPlainServer() {
        var started: Boolean? = null
        composeRule.setContent { TutorialScreen(onSkip = {}, onFinish = { started = it }) }
        tap("Start")
        composeRule.onNodeWithText("Next").assertIsNotEnabled()
        composeRule.onNodeWithText(OtherDevice.PHONE_AS_CLIENT.label).performScrollTo().performClick()
        tap("Next")
        tap("Yes, the same network")
        tap("Next")
        composeRule.onNodeWithText("No, keep it simple").performScrollTo().performClick()
        tap("Next")
        composeRule.onNodeWithText("Get the other device ready").assertIsDisplayed()
        tap("Next")
        composeRule.onNodeWithText("Everything is ready").assertIsDisplayed()
        tap("Turn on sync")
        composeRule.waitUntil(5_000) { started != null }
        assertTrue(started!!)
        assertEquals(Prefs.APP_MODE_SERVER, Prefs.appMode(context))
        assertFalse(Prefs.serverTlsEnabled(context))
    }

    @Test
    fun tutorialAsksForTheCertificateWhenEncrypting() {
        composeRule.setContent { TutorialScreen(onSkip = {}, onFinish = {}) }
        tap("Start")
        tap(OtherDevice.WINDOWS.label)
        tap("Next")
        tap("Yes, the same network")
        tap("Next")
        composeRule.onNodeWithText("Yes, encrypt it").performScrollTo().performClick()
        tap("Next")
        tap("Next")
        composeRule.onNodeWithText("Scan QR code").performScrollTo().assertIsDisplayed()
        tap("Next")
        composeRule.onNodeWithText("Almost ready").assertIsDisplayed()
    }
}
