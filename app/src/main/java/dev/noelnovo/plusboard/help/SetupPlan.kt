package dev.noelnovo.plusboard.help

import android.content.Context
import dev.noelnovo.plusboard.certs.ServerCertManager
import dev.noelnovo.plusboard.settings.Prefs

/** What the user wants to connect this phone to. */
enum class OtherDevice(val label: String, val detail: String) {
    WINDOWS("A Windows computer", "This phone connects to it"),
    LINUX("A Linux computer", "This phone connects to it"),
    PHONE_AS_SERVER("Another phone, which is the main one", "This phone connects to it"),
    PHONE_AS_CLIENT("Another phone, and this is the main one", "The other phone connects to this one"),
}

enum class SetupStep { WELCOME, DEVICE, NETWORK, ENCRYPTION, PREPARE, PAIR, DONE }

/** The answers of the first-run tutorial, and the settings that follow from them. */
data class SetupPlan(
    val device: OtherDevice,
    val sameNetwork: Boolean,
    val wantsEncryption: Boolean,
) {
    /** The desktop program cannot create the direct link on Linux by itself. */
    val wifiDirect: Boolean get() = !sameNetwork && device != OtherDevice.LINUX

    /** Wi-Fi Direct is always encrypted. */
    val encrypted: Boolean get() = wifiDirect || wantsEncryption

    /** True when the other device needs a certificate made by this phone. */
    val showsCertificate: Boolean get() = encrypted && device == OtherDevice.PHONE_AS_CLIENT

    val appMode: String
        get() = when {
            wifiDirect -> Prefs.APP_MODE_WIFI_DIRECT
            device == OtherDevice.PHONE_AS_CLIENT -> Prefs.APP_MODE_SERVER
            else -> Prefs.APP_MODE_CLIENT
        }

    /** The questions that still make sense after the answers so far. */
    fun steps(): List<SetupStep> = SetupStep.entries.filter { step ->
        when (step) {
            SetupStep.ENCRYPTION -> !wifiDirect
            SetupStep.PAIR -> encrypted
            else -> true
        }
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
                Prefs.setTlsEnabled(context, encrypted)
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
        if (wifiDirect || showsCertificate) ensureServerCertificate(context)
    }

    companion object {
        fun ensureServerCertificate(context: Context) {
            if (!ServerCertManager.hasCerts(context)) {
                ServerCertManager.generate(context, Prefs.deviceName(context))
            }
        }
    }
}
