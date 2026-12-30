package dev.noelnovo.plusboard.help

import dev.noelnovo.plusboard.discover.WifiDirectPolicy
import dev.noelnovo.plusboard.util.Constants
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ErrorHintTest {

    private fun assertTopic(expected: HelpTopic, error: String) =
        assertEquals(error, expected, ErrorHint.forError(error)?.topic)

    @Test
    fun rejectedTokenIsRecognisedFromPhoneAndDesktopServers() {
        assertTopic(HelpTopic.TOKEN, "Connection rejected by server: invalid token")
        assertTopic(HelpTopic.TOKEN, "Expected HTTP 101 response but was '401 Unauthorized'")
    }

    @Test
    fun missingCertificateLeadsToEncryption() {
        assertTopic(HelpTopic.ENCRYPTION, "TLS on, but no client certificate or trusted CA imported")
        assertTopic(HelpTopic.ENCRYPTION, "No client certificate. Import one in Settings.")
        assertTopic(HelpTopic.ENCRYPTION, WifiDirectPolicy.MESSAGE_CLIENT_CERT_REQUIRED)
    }

    @Test
    fun everyWifiDirectRefusalHasAHint() {
        assertTopic(HelpTopic.ENCRYPTION, WifiDirectPolicy.MESSAGE_PLAINTEXT_REFUSED)
        assertTopic(HelpTopic.ENCRYPTION, WifiDirectPolicy.MESSAGE_CLIENT_TLS_REQUIRED)
        assertTopic(HelpTopic.ENCRYPTION, WifiDirectPolicy.MESSAGE_SERVER_TLS_REQUIRED)
    }

    @Test
    fun differentEncryptionOnEachSideIsNotACertificateProblem() {
        assertTopic(HelpTopic.ENCRYPTION, "Unable to parse TLS packet header")
        assertTopic(HelpTopic.ENCRYPTION, "unexpected end of stream on http://192.168.1.5:40403/...")
    }

    @Test
    fun untrustedOrWrongCertificateLeadsToCertificates() {
        assertTopic(HelpTopic.CERTIFICATE, "Trust anchor for certification path not found.")
        assertTopic(HelpTopic.CERTIFICATE, "Hostname 192.168.1.5 not verified:\n    certificate: sha256/abc")
        assertTopic(HelpTopic.CERTIFICATE, "SSL handshake aborted")
    }

    @Test
    fun unreachableServerLeadsToConnection() {
        assertTopic(HelpTopic.CANNOT_CONNECT, "Failed to connect to /192.168.1.5:40403")
        assertTopic(HelpTopic.CANNOT_CONNECT, "timeout")
        assertTopic(HelpTopic.CANNOT_CONNECT, "device not in whitelist")
    }

    @Test
    fun deniedPermissionOpensTheAndroidSettings() {
        val hint = ErrorHint.forError(Constants.WifiDirect.PERMISSION_DENIED)
        assertEquals(ErrorHint.Action.OPEN_APP_PERMISSIONS, hint?.action)
    }

    @Test
    fun unknownErrorHasNoHint() {
        assertNull(ErrorHint.forError("something odd happened"))
    }
}
