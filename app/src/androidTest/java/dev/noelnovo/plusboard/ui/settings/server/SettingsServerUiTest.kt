package dev.noelnovo.plusboard.ui.settings.server

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import dev.noelnovo.plusboard.settings.Prefs
import dev.noelnovo.plusboard.ui.settings.SettingsBaseTest

@RunWith(AndroidJUnit4::class)
class SettingsServerUiTest : SettingsBaseTest() {

    @Test
    fun showsServerSettings() {
        settings.switchToServerMode()

        settings.assertTextDoesNotExist("Server (IP or hostname)")
        settings.assertTextDisplayedAfterScroll("Server token (optional)")
        settings.assertTextDisplayedAfterScroll("Regenerate certificate")
    }

    @Test
    fun savePersistsServerToken() {
        settings.switchToServerMode()
        settings.typeServerToken("server-secret")
        settings.clickSave()

        assertEquals("server-secret", Prefs.serverToken(context))
    }
}
