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
import dev.noelnovo.plusboard.state.AppState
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

    private var started = false
    private var skipped = false
    private var finished = false
    private var help: HelpTopic? = null

    private fun showTutorial() = composeRule.setContent {
        TutorialScreen(
            onSkip = { skipped = true },
            onStartSync = { started = true },
            onConnectWifiDirect = {},
            onOpenHelp = { help = it },
            onFinish = { finished = true },
        )
    }

    @Test
    fun tutorialCanBeSkippedFromTheFirstPage() {
        showTutorial()
        tap("Skip")
        assertTrue(skipped)
        assertEquals(Prefs.APP_MODE_CLIENT, Prefs.appMode(context))
    }

    @Test
    fun tutorialWithoutEncryptionSavesAPlainServerAndTriesIt() {
        showTutorial()
        tap("Start")
        composeRule.onNodeWithText("Next").assertIsNotEnabled()
        composeRule.onNodeWithText(OtherDevice.PHONE_AS_CLIENT.label).performScrollTo().performClick()
        tap("Next")
        tap("Yes, the same network")
        tap("Next")
        composeRule.onNodeWithText("No, keep it simple").performScrollTo().performClick()
        tap("Next")
        composeRule.onNodeWithText("Get the other phone ready").assertIsDisplayed()
        tap("Next")
        composeRule.onNodeWithText("Everything is ready").assertIsDisplayed()
        tap("Turn on sync")
        composeRule.waitUntil(5_000) { started }
        assertEquals(Prefs.APP_MODE_SERVER, Prefs.appMode(context))
        assertFalse(Prefs.serverTlsEnabled(context))

        composeRule.onNodeWithText("Waiting for the other phone...").assertIsDisplayed()
        composeRule.runOnIdle {
            AppState.setAppMode(Prefs.APP_MODE_SERVER)
            AppState.onServerStarted(40403)
            AppState.onServerClientCountChanged(1)
        }
        composeRule.onNodeWithText("Send a test").assertIsDisplayed()
        composeRule.runOnIdle { AppState.onReceived(context, "from the other side", "Pixel") }
        composeRule.onNodeWithText("from the other side", substring = true).performScrollTo().assertIsDisplayed()
        assertFalse(finished)
        tap("Finish")
        assertTrue(finished)
    }

    @Test
    fun tutorialFollowsTheWindowsInstaller() {
        showTutorial()
        tap("Start")
        tap(OtherDevice.WINDOWS.label)
        tap("Next")
        composeRule.onNodeWithText("First, go to the computer").assertIsDisplayed()
        tap("It is ready")
        tap("Yes, the same network")
        tap("Next")
        composeRule.onNodeWithText("Yes, it shows a QR code").performScrollTo().performClick()
        tap("Next")
        composeRule.onNodeWithText("Scan QR code").performScrollTo().assertIsDisplayed()
        tap("Next")
        composeRule.onNodeWithText("Almost ready").assertIsDisplayed()
    }

    @Test
    fun linuxUsersNeedNoTutorial() {
        showTutorial()
        tap("Start")
        tap(OtherDevice.LINUX.label)
        tap("Next")
        composeRule.onNodeWithText("You use Linux").assertIsDisplayed()
        tap("Fine, show me the commands")
        assertEquals(HelpTopic.LINUX, help)
        tap("I knew that")
        composeRule.waitUntil(5_000) { finished }
        assertFalse(started)
    }
}
