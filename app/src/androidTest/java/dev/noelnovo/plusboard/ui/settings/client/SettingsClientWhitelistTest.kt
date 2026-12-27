package dev.noelnovo.plusboard.ui.settings.client

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import dev.noelnovo.plusboard.settings.Prefs
import dev.noelnovo.plusboard.ui.settings.SettingsBaseTest

@RunWith(AndroidJUnit4::class)
class SettingsClientWhitelistTest : SettingsBaseTest() {

    @Test
    fun whitelistModeShowsWhitelistSection() {
        settings.openAdvancedTab()
        settings.clickWhitelist()
        settings.addWhitelistEntry()
        settings.clickSave()

        assertEquals(1, Prefs.whitelist(context).size)
    }
}
