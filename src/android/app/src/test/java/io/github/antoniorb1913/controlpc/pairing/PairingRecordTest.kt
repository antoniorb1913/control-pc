package io.github.antoniorb1913.controlpc.pairing

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PairingRecordTest {
    @Test
    fun redactsTokenFromToString() {
        val record =
            PairingRecord(
                host = "192.168.1.20",
                port = 5443,
                fingerprint = "0123456789abcdef".repeat(4),
                pcName = "Control PC",
                deviceId = "A".repeat(22),
                deviceName = "Móvil de prueba",
                token = "token-que-no-debe-aparecer",
                permissions = setOf("monitor"),
            )
        val summary = record.toString()

        assertFalse(summary.contains(record.token))
        assertTrue(summary.contains("<redacted>"))
    }

    @Test
    fun redactsPairingCodeFromQrToString() {
        val qr =
            PairingQr(
                host = "192.168.1.20",
                port = 5443,
                fingerprint = "0123456789abcdef".repeat(4),
                pairingId = "A".repeat(22),
                pairingCode = "codigo-que-no-debe-aparecer",
                pcName = "Control PC",
            )
        val summary = qr.toString()

        assertFalse(summary.contains(qr.pairingCode))
        assertTrue(summary.contains("pairingCode=<redacted>"))
    }

    @Test
    fun redactsTokenFromCredentialsToString() {
        val credentials =
            PairingCredentials(
                deviceId = "A".repeat(22),
                token = "token-que-no-debe-aparecer",
                permissions = setOf("monitor"),
            )
        val summary = credentials.toString()

        assertFalse(summary.contains(credentials.token))
        assertTrue(summary.contains("token=<redacted>"))
    }
}
