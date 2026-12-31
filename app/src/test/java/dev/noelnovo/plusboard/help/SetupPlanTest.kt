package dev.noelnovo.plusboard.help

import android.content.Context
import dev.noelnovo.plusboard.certs.ServerCertManager
import dev.noelnovo.plusboard.settings.Prefs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SetupPlanTest {

    private lateinit var ctx: Context

    @Before
    fun setUp() {
        ctx = RuntimeEnvironment.getApplication()
        ctx.getSharedPreferences("plusboard_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        ServerCertManager.clear(ctx)
    }

    @Test
    fun plainClientSkipsPairing() {
        val plan = SetupPlan(OtherDevice.WINDOWS, sameNetwork = true, wantsEncryption = false)
        assertFalse(SetupStep.PAIR in plan.steps())
        plan.apply(ctx)
        assertEquals(Prefs.APP_MODE_CLIENT, Prefs.appMode(ctx))
        assertFalse(Prefs.tlsEnabled(ctx))
        assertFalse(ServerCertManager.hasCerts(ctx))
    }

    @Test
    fun wifiDirectIsAlwaysEncryptedAndDoesNotAsk() {
        val plan = SetupPlan(OtherDevice.WINDOWS, sameNetwork = false, wantsEncryption = false)
        assertFalse(SetupStep.ENCRYPTION in plan.steps())
        assertTrue(SetupStep.PAIR in plan.steps())
        plan.apply(ctx)
        assertEquals(Prefs.APP_MODE_WIFI_DIRECT, Prefs.appMode(ctx))
        assertTrue(Prefs.wifiDirectEnabled(ctx))
        assertTrue(Prefs.tlsEnabled(ctx))
        assertTrue(ServerCertManager.hasCerts(ctx))
    }

    @Test
    fun linuxNeedsNoTutorial() {
        val plan = SetupPlan(OtherDevice.LINUX, sameNetwork = true, wantsEncryption = false)
        assertEquals(listOf(SetupStep.WELCOME, SetupStep.DEVICE, SetupStep.LINUX), plan.steps())
        Prefs.setTlsEnabled(ctx, true)
        plan.apply(ctx)
        assertEquals(Prefs.APP_MODE_CLIENT, Prefs.appMode(ctx))
        assertTrue("nobody asked about encryption", Prefs.tlsEnabled(ctx))
    }

    @Test
    fun windowsIsInstalledBeforeTheQuestions() {
        val steps = SetupPlan(OtherDevice.WINDOWS, sameNetwork = true, wantsEncryption = true).steps()
        assertEquals(
            listOf(
                SetupStep.WELCOME, SetupStep.DEVICE, SetupStep.INSTALL, SetupStep.NETWORK,
                SetupStep.ENCRYPTION, SetupStep.PAIR, SetupStep.DONE, SetupStep.TRY,
            ),
            steps,
        )
    }

    @Test
    fun encryptedServerCreatesACertificateToShow() {
        val plan = SetupPlan(OtherDevice.PHONE_AS_CLIENT, sameNetwork = true, wantsEncryption = true)
        assertTrue(plan.showsCertificate)
        plan.apply(ctx)
        assertEquals(Prefs.APP_MODE_SERVER, Prefs.appMode(ctx))
        assertTrue(Prefs.serverTlsEnabled(ctx))
        assertTrue(Prefs.serverModeStartedAt(ctx) > 0L)
        assertTrue(ServerCertManager.hasCerts(ctx))
    }

    @Test
    fun runningItAgainKeepsTheAddressPortAndToken() {
        Prefs.setServerHost(ctx, "192.168.1.5")
        Prefs.setServerPort(ctx, 5000)
        Prefs.setToken(ctx, "secret")
        SetupPlan(OtherDevice.WINDOWS, sameNetwork = true, wantsEncryption = true).apply(ctx)
        assertEquals("192.168.1.5", Prefs.serverHost(ctx))
        assertEquals(5000, Prefs.serverPort(ctx))
        assertEquals("secret", Prefs.token(ctx))
    }
}
