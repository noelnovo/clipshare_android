package dev.noelnovo.clipshare.ui.settings.client

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import dev.noelnovo.clipshare.settings.Prefs
import dev.noelnovo.clipshare.ui.settings.SettingsBaseTest

@RunWith(AndroidJUnit4::class)
class SettingsClientTlsTest : SettingsBaseTest() {

    @Test
    fun showsTlsSwitch() {
        settings.assertSwitchDisplayed("TLS (wss)")
    }

    @Test
    fun enablingTlsPersistsOnSave() {
        settings.enableClientTls()
        settings.assertTlsSwitchIsOn()
        settings.clickSave()

        assertTrue(Prefs.tlsEnabled(context))
    }

    @Test
    fun tlsDisabledByDefaultOnSave() {
        settings.clickSave()

        assertFalse(Prefs.tlsEnabled(context))
        assertFalse(Prefs.serverTlsEnabled(context))
    }
}
