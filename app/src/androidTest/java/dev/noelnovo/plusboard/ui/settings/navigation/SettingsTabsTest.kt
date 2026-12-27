package dev.noelnovo.plusboard.ui.settings.navigation

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith
import dev.noelnovo.plusboard.ui.settings.SettingsBaseTest

@RunWith(AndroidJUnit4::class)
class SettingsTabsTest : SettingsBaseTest() {

    @Test
    fun maxHistoryEntriesStaysOnGeneralTab() {
        settings.assertTextDisplayedAfterScroll("Max history entries")

        settings.openAdvancedTab()
        settings.assertTextDoesNotExist("Max history entries")
    }

    @Test
    fun serverBindAddressIsOnlyOnAdvancedTab() {
        settings.switchToServerMode()
        settings.assertTextDoesNotExist("Bind address")

        settings.openAdvancedTab()
        settings.assertTextDisplayedAfterScroll("Bind address")
    }

    @Test
    fun advancedTabHidesServerSectionInClientMode() {
        settings.openAdvancedTab()
        settings.assertTextDisplayed("Clipboard poll interval (ms)")
        settings.assertTextDoesNotExist("Bind address")
    }
}