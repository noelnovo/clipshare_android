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
    fun windowsOnTheSameNetworkIsAnEncryptedClient() {
        val plan = SetupPlan(OtherDevice.WINDOWS)
        assertEquals(listOf(SetupStep.DEVICE, SetupStep.NETWORK, SetupStep.CONNECT, SetupStep.TRY), plan.steps())
        plan.apply(ctx)
        assertEquals(Prefs.APP_MODE_CLIENT, Prefs.appMode(ctx))
        assertTrue(Prefs.tlsEnabled(ctx))
        assertFalse(ServerCertManager.hasCerts(ctx))
    }

    @Test
    fun encryptionCanBeLeftOut() {
        SetupPlan(OtherDevice.WINDOWS, wantsEncryption = false).apply(ctx)
        assertFalse(Prefs.tlsEnabled(ctx))
        SetupPlan(OtherDevice.PHONE, showsCode = true, wantsEncryption = false).apply(ctx)
        assertEquals(Prefs.APP_MODE_SERVER, Prefs.appMode(ctx))
        assertFalse(Prefs.serverTlsEnabled(ctx))
    }

    @Test
    fun wifiDirectIsAlwaysEncrypted() {
        SetupPlan(OtherDevice.WINDOWS, sameNetwork = false, wantsEncryption = false).apply(ctx)
        assertEquals(Prefs.APP_MODE_WIFI_DIRECT, Prefs.appMode(ctx))
        assertTrue(Prefs.wifiDirectEnabled(ctx))
        assertTrue(Prefs.tlsEnabled(ctx))
        assertTrue(ServerCertManager.hasCerts(ctx))
    }

    @Test
    fun linuxNeedsNoTutorial() {
        val plan = SetupPlan(OtherDevice.LINUX, wantsEncryption = false)
        assertEquals(listOf(SetupStep.DEVICE, SetupStep.LINUX), plan.steps())
        Prefs.setTlsEnabled(ctx, true)
        plan.apply(ctx)
        assertEquals(Prefs.APP_MODE_CLIENT, Prefs.appMode(ctx))
        assertTrue("nobody asked about encryption", Prefs.tlsEnabled(ctx))
    }

    @Test
    fun thePhoneThatShowsTheCodeIsTheServer() {
        val plan = SetupPlan(OtherDevice.PHONE, showsCode = true)
        assertTrue(plan.hosts)
        assertTrue(SetupStep.ROLE in plan.steps())
        plan.apply(ctx)
        assertEquals(Prefs.APP_MODE_SERVER, Prefs.appMode(ctx))
        assertTrue(Prefs.serverTlsEnabled(ctx))
        assertTrue(Prefs.serverModeStartedAt(ctx) > 0L)
        assertTrue(ServerCertManager.hasCerts(ctx))
        assertEquals(Prefs.APP_MODE_CLIENT, plan.copy(showsCode = false).appMode)
        assertFalse("an old answer does not count for a computer", plan.copy(device = OtherDevice.WINDOWS).hosts)
    }

    @Test
    fun runningItAgainKeepsTheAddressPortAndToken() {
        Prefs.setServerHost(ctx, "192.168.1.5")
        Prefs.setServerPort(ctx, 5000)
        Prefs.setToken(ctx, "secret")
        SetupPlan(OtherDevice.WINDOWS).apply(ctx)
        assertEquals("192.168.1.5", Prefs.serverHost(ctx))
        assertEquals(5000, Prefs.serverPort(ctx))
        assertEquals("secret", Prefs.token(ctx))
    }
}
