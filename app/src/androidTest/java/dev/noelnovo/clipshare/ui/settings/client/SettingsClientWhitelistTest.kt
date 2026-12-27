package dev.noelnovo.clipshare.ui.settings.client

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import dev.noelnovo.clipshare.settings.Prefs
import dev.noelnovo.clipshare.ui.settings.SettingsBaseTest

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
