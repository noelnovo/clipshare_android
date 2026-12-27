package dev.noelnovo.plusboard.ui.settings.navigation

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith
import dev.noelnovo.plusboard.ui.settings.SettingsBaseTest

@RunWith(AndroidJUnit4::class)
class SettingsModeSwitchTest : SettingsBaseTest() {

    @Test
    fun onlyTheSelectedModeSectionIsVisible() {
        settings.switchToServerMode()
        settings.assertTextDoesNotExist("Server (IP or hostname)")
        settings.assertTextDisplayedAfterScroll("Server token (optional)")
        settings.assertTextDisplayedAfterScroll("Regenerate certificate")

        settings.switchToClientMode()
        settings.assertTextDisplayedAfterScroll("Server (IP or hostname)")
        settings.assertTextDoesNotExist("Server token (optional)")
        settings.assertTextDoesNotExist("Regenerate certificate")
    }
}
