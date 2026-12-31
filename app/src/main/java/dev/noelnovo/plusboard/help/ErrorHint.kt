package dev.noelnovo.plusboard.help

import dev.noelnovo.plusboard.util.Constants

/** What to try after an error, and where to read more. */
data class ErrorHint(
    val suggestion: String,
    val topic: HelpTopic,
    val action: Action = Action.NONE,
) {
    enum class Action { NONE, OPEN_SETTINGS, OPEN_APP_PERMISSIONS }

    companion object {
        private class Rule(val hint: ErrorHint, vararg val fragments: String)

        /**
         * The first rule with a matching fragment wins, so specific causes come
         * before the general ones. The errors come from this app, from the other
         * device and from Android's network stack, which only share their text.
         */
        private val rules = listOf(
            Rule(
                ErrorHint("Turn on the switch at the top, then try again.", HelpTopic.BASICS),
                "start sync first",
            ),
            Rule(
                ErrorHint(
                    "Allow the permission in Android's settings, then turn on the switch again.",
                    HelpTopic.WIFI_DIRECT,
                    Action.OPEN_APP_PERMISSIONS,
                ),
                Constants.WifiDirect.PERMISSION_DENIED,
            ),
            Rule(
                ErrorHint(
                    "Another app is using this port. Change the server port in Settings → Advanced.",
                    HelpTopic.CANNOT_CONNECT,
                    Action.OPEN_SETTINGS,
                ),
                "address already in use",
            ),
            Rule(
                ErrorHint(
                    "The token does not match. Type the server's token in Settings.",
                    HelpTopic.TOKEN,
                    Action.OPEN_SETTINGS,
                ),
                "invalid token", "401", "unauthorized",
            ),
            Rule(
                ErrorHint(
                    "The other device only accepts devices on its list. Add this phone to its whitelist.",
                    HelpTopic.CANNOT_CONNECT,
                ),
                "whitelist",
            ),
            Rule(
                ErrorHint(
                    "The other device is already connected to someone else. Disconnect that device, or start " +
                        "Plusboard on the computer with \"plusboard daemon\".",
                    HelpTopic.CANNOT_CONNECT,
                ),
                "one client at a time",
            ),
            Rule(
                ErrorHint(
                    "The server's certificate is damaged. Tap Regenerate certificate in Settings.",
                    HelpTopic.ENCRYPTION,
                    Action.OPEN_SETTINGS,
                ),
                "failed to load",
            ),
            Rule(
                ErrorHint(
                    "The other device uses encryption. Scan its certificate QR code in Settings.",
                    HelpTopic.ENCRYPTION,
                    Action.OPEN_SETTINGS,
                ),
                "no client certificate", "requires a client certificate", "choose a client certificate",
            ),
            Rule(
                ErrorHint(
                    "Only one of the two devices uses encryption. Turn TLS on or off on both.",
                    HelpTopic.ENCRYPTION,
                    Action.OPEN_SETTINGS,
                ),
                "unable to parse tls packet header", "wrong version number", "unexpected end of stream",
                "plaintext", "requires client tls", "requires server tls", "400 bad request",
            ),
            Rule(
                ErrorHint(
                    "The certificate is for another address. Turn off Verify hostname in Settings → Advanced.",
                    HelpTopic.CERTIFICATE,
                    Action.OPEN_SETTINGS,
                ),
                "not verified",
            ),
            Rule(
                ErrorHint(
                    "The certificate does not match the other device. Scan its QR code again in Settings.",
                    HelpTopic.CERTIFICATE,
                    Action.OPEN_SETTINGS,
                ),
                "trust anchor", "certpath", "certificate", "handshake", "ssl", "tls",
            ),
            Rule(
                ErrorHint(
                    "Check the server address in Settings, or leave it empty to search automatically.",
                    HelpTopic.NOT_FOUND,
                    Action.OPEN_SETTINGS,
                ),
                "invalid server address", "unable to resolve host",
            ),
            Rule(
                ErrorHint(
                    "Check that both devices are on the same Wi-Fi, that Plusboard is running on the other one, " +
                        "and that its firewall allows it.",
                    HelpTopic.CANNOT_CONNECT,
                ),
                "failed to connect", "refused", "timeout", "timed out", "unreachable", "no route to host",
                "connection reset", "connection abort",
            ),
        )

        /** The hint for [error], or null when its cause is not known. */
        fun forError(error: String): ErrorHint? =
            rules.firstOrNull { rule -> rule.fragments.any { error.contains(it, ignoreCase = true) } }?.hint
    }
}
