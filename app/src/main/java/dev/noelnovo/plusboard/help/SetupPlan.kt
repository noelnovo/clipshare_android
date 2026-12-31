package dev.noelnovo.plusboard.help

import android.content.Context
import dev.noelnovo.plusboard.certs.ServerCertManager
import dev.noelnovo.plusboard.settings.Prefs

/** What the user wants to connect this phone to. */
enum class OtherDevice(val label: String) {
    WINDOWS("A Windows computer"),
    PHONE("Another phone"),
    LINUX("A Linux computer"),
}

enum class SetupStep { DEVICE, LINUX, NETWORK, ROLE, CONNECT, TRY }

/**
 * The answers of the first-run tutorial, and the settings that follow from them.
 * Encryption is not a question: it only takes scanning a code. Those who turned
 * it off on the other device can say so in the connect step.
 */
data class SetupPlan(
    val device: OtherDevice,
    val sameNetwork: Boolean = true,
    /** Between two phones, one shows the QR code and the other one scans it. */
    val showsCode: Boolean = false,
    val wantsEncryption: Boolean = true,
) {
    /** The desktop program cannot create the direct link on Linux by itself. */
    val wifiDirect: Boolean get() = !sameNetwork && device != OtherDevice.LINUX

    /** Wi-Fi Direct is always encrypted. */
    val encrypted: Boolean get() = wifiDirect || wantsEncryption

    /** True when the other device connects to this phone. */
    val hosts: Boolean get() = showsCode && device == OtherDevice.PHONE

    val appMode: String
        get() = when {
            wifiDirect -> Prefs.APP_MODE_WIFI_DIRECT
            hosts -> Prefs.APP_MODE_SERVER
            else -> Prefs.APP_MODE_CLIENT
        }

    /** The steps that make sense after the answers so far. */
    fun steps(): List<SetupStep> = when (device) {
        OtherDevice.LINUX -> listOf(SetupStep.DEVICE, SetupStep.LINUX)
        OtherDevice.WINDOWS -> listOf(SetupStep.DEVICE, SetupStep.NETWORK, SetupStep.CONNECT, SetupStep.TRY)
        OtherDevice.PHONE ->
            listOf(SetupStep.DEVICE, SetupStep.NETWORK, SetupStep.ROLE, SetupStep.CONNECT, SetupStep.TRY)
    }

    /**
     * Saves the settings. Only touches what the tutorial asks about, so running
     * it again keeps the address, the port and the token. Creates certificates,
     * so call it off the main thread.
     */
    fun apply(context: Context) {
        Prefs.setAppMode(context, appMode)
        when (appMode) {
            Prefs.APP_MODE_WIFI_DIRECT -> {
                Prefs.setTlsEnabled(context, true)
                Prefs.setServerTlsEnabled(context, true)
                Prefs.setVerifyHostname(context, false)
            }
            Prefs.APP_MODE_SERVER -> Prefs.setServerTlsEnabled(context, encrypted)
            else -> {
                // Linux users were not asked.
                if (device != OtherDevice.LINUX) Prefs.setTlsEnabled(context, encrypted)
                Prefs.setDiscoveryEnabled(context, true)
                Prefs.setConnectionMode(context, Prefs.MODE_DISCOVER)
            }
        }
        // Starts, or stops, the retention period of the client certificates.
        if (appMode != Prefs.APP_MODE_SERVER) {
            Prefs.setServerModeStartedAt(context, 0L)
        } else if (Prefs.serverModeStartedAt(context) <= 0L) {
            Prefs.setServerModeStartedAt(context, System.currentTimeMillis())
        }
        if (wifiDirect || (hosts && encrypted)) ensureServerCertificate(context)
    }

    companion object {
        fun ensureServerCertificate(context: Context) {
            if (!ServerCertManager.hasCerts(context)) {
                ServerCertManager.generate(context, Prefs.deviceName(context))
            }
        }
    }
}
