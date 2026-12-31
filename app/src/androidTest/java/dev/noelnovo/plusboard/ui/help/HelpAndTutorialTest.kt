package dev.noelnovo.plusboard.ui.help

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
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

    private fun tapBelow(text: String) = composeRule.onNodeWithText(text).performScrollTo().performClick()

    private fun waitFor(text: String) = composeRule.waitUntil(15_000) {
        composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }

    @Test
    fun firstPhoneShowsTheCodeAndTriesTheConnection() {
        showTutorial()
        tap(OtherDevice.PHONE.label)
        tap("Yes")
        tap("The first one")
        composeRule.onNodeWithText("Scan this with the other phone").assertIsDisplayed()
        composeRule.waitUntil(15_000) {
            composeRule.onAllNodesWithContentDescription("QR code for the other phone").fetchSemanticsNodes().isNotEmpty()
        }
        assertFalse(started)
        tap("The other phone has scanned it")
        composeRule.waitUntil(5_000) { started }
        assertEquals(Prefs.APP_MODE_SERVER, Prefs.appMode(context))
        assertTrue(Prefs.serverTlsEnabled(context))

        waitFor("Waiting for the other phone...")
        composeRule.runOnIdle {
            AppState.setAppMode(Prefs.APP_MODE_SERVER)
            AppState.onServerStarted(40403)
            AppState.onServerClientCountChanged(1)
        }
        composeRule.onNodeWithText("Send a test").assertIsDisplayed()
        composeRule.onNodeWithText("Back").assertDoesNotExist()
        composeRule.runOnIdle { AppState.onReceived(context, "from the other side", "Pixel") }
        composeRule.onNodeWithText("from the other side", substring = true).performScrollTo().assertIsDisplayed()
        assertFalse(finished)
        tap("Finish")
        assertTrue(finished)
    }

    @Test
    fun windowsInstructionsDependOnTheNetwork() {
        showTutorial()
        tap(OtherDevice.WINDOWS.label)
        tap("Yes")
        composeRule.onNodeWithText("Leave the options as they are", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Scan the QR code").assertIsDisplayed()
        tap("Back")
        tap("No, or there is no Wi-Fi")
        composeRule.onNodeWithText("tick \"Directly, without a router", substring = true).assertIsDisplayed()
        tapBelow("I do not see a QR code")
        composeRule.onNodeWithText("Connect without encryption").assertDoesNotExist()
    }

    @Test
    fun windowsWithoutACodeConnectsWithoutEncryption() {
        showTutorial()
        tap(OtherDevice.WINDOWS.label)
        tap("Yes")
        tapBelow("I do not see a QR code")
        tapBelow("Connect without encryption")
        composeRule.waitUntil(5_000) { started }
        assertFalse(Prefs.tlsEnabled(context))
        waitFor("Looking for the other device...")
        // It has not connected, so the answers can still be changed.
        tap("Back")
        composeRule.onNodeWithText("Now, on the computer").assertIsDisplayed()
    }

    @Test
    fun linuxUsersNeedNoTutorial() {
        showTutorial()
        tap(OtherDevice.LINUX.label)
        composeRule.onNodeWithText("You use Linux").assertIsDisplayed()
        tap("Fine, show me the commands")
        assertEquals(HelpTopic.LINUX, help)
        tap("I knew that")
        composeRule.waitUntil(5_000) { finished }
        assertFalse(started)
    }
}
