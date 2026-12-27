package dev.noelnovo.plusboard.ui.settings

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Before
import org.junit.Rule
import dev.noelnovo.plusboard.ui.common.TestFixtures
import dev.noelnovo.plusboard.ui.robots.SettingsRobot

/** Shared setup for tests that render [dev.noelnovo.plusboard.ui.SettingsScreen]. */
abstract class SettingsBaseTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    protected lateinit var context: Context
    protected lateinit var settings: SettingsRobot

    @Before
    open fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        TestFixtures.clearAppStateAndPrefs(context)
        settings = SettingsRobot(composeRule)
        settings.setContent()
    }
}
