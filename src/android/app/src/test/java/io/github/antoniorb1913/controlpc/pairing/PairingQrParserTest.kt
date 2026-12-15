package io.github.antoniorb1913.controlpc.pairing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PairingQrParserTest {
    private val fingerprint = "0123456789abcdef".repeat(4)
    private val pairingId = "A".repeat(22)
    private val pairingCode = "B".repeat(22)

    @Test
    fun parsesValidQrAndNormalizesValues() {
        val result =
            PairingQrParser.parse(
                qrJson(
                    fingerprint = fingerprint.uppercase(),
                    name = "  Control    PC  ",
                ),
            )

        assertTrue(result is PairingQrResult.Valid)
        val payload = (result as PairingQrResult.Valid).payload
        assertEquals("192.168.1.20", payload.host)
        assertEquals(5443, payload.port)
        assertEquals(fingerprint, payload.fingerprint)
        assertEquals(pairingId, payload.pairingId)
        assertEquals(pairingCode, payload.pairingCode)
        assertEquals("Control PC", payload.pcName)
    }

    @Test
    fun rejectsMalformedJson() {
        assertEquals(PairingQrError.Malformed, invalidError("not-json"))
        assertEquals(PairingQrError.Malformed, invalidError("""{"v":"1"}"""))
    }

    @Test
    fun rejectsUnsupportedVersionAndApi() {
        assertEquals(
            PairingQrError.UnsupportedVersion,
            invalidError(qrJson(version = "2")),
        )
        assertEquals(
            PairingQrError.UnsupportedApi,
            invalidError(qrJson(api = "v2")),
        )
    }

    @Test
    fun rejectsHostsOutsidePrivateNetwork() {
        assertEquals(
            PairingQrError.InvalidHost,
            invalidError(qrJson(host = "8.8.8.8")),
        )
        assertEquals(
            PairingQrError.InvalidHost,
            invalidError(qrJson(host = "localhost")),
        )
    }

    @Test
    fun rejectsInvalidPort() {
        assertEquals(
            PairingQrError.InvalidPort,
            invalidError(qrJson(port = 0)),
        )
        assertEquals(
            PairingQrError.InvalidPort,
            invalidError(qrJson(port = 65536)),
        )
    }

    @Test
    fun rejectsInvalidFingerprint() {
        assertEquals(
            PairingQrError.InvalidFingerprint,
            invalidError(qrJson(fingerprint = "no-es-una-huella")),
        )
    }

    @Test
    fun rejectsInvalidPairingData() {
        assertEquals(
            PairingQrError.InvalidPairingId,
            invalidError(qrJson(pairingId = "demasiado-corto")),
        )
        assertEquals(
            PairingQrError.InvalidPairingCode,
            invalidError(qrJson(pairingCode = "demasiado-corto")),
        )
    }

    @Test
    fun rejectsInvalidName() {
        assertEquals(
            PairingQrError.InvalidName,
            invalidError(qrJson(name = "   ")),
        )
    }

    private fun invalidError(raw: String): PairingQrError {
        val result = PairingQrParser.parse(raw)

        assertTrue(result is PairingQrResult.Invalid)
        return (result as PairingQrResult.Invalid).error
    }

    private fun qrJson(
        version: String = "1",
        api: String = "v1",
        host: String = "192.168.1.20",
        port: Int = 5443,
        fingerprint: String = this.fingerprint,
        pairingId: String = this.pairingId,
        pairingCode: String = this.pairingCode,
        name: String = "Control PC",
    ): String =
        """
        {
          "v": "$version",
          "api": "$api",
          "host": "$host",
          "port": $port,
          "fingerprint": "$fingerprint",
          "pairingId": "$pairingId",
          "code": "$pairingCode",
          "name": "$name"
        }
        """.trimIndent()
}
