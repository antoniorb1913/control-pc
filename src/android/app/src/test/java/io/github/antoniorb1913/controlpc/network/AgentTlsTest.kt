package io.github.antoniorb1913.controlpc.network

import io.github.antoniorb1913.controlpc.createTestCertificate
import io.github.antoniorb1913.controlpc.testFingerprintBytes
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.tls.HandshakeCertificates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.math.BigInteger
import java.net.InetAddress
import java.security.MessageDigest
import java.security.cert.CertificateException
import java.security.cert.X509Certificate

class AgentTlsTest {
    @Test
    fun acceptsCertificateMatchingFingerprint() {
        val certificate = createTestCertificate()
        val manager =
            PinnedCertificateTrustManager(
                testFingerprintBytes(sha256Fingerprint(certificate.certificate)),
            )

        manager.checkServerTrusted(arrayOf(certificate.certificate), "RSA")
    }

    @Test
    fun rejectsCertificateWithDifferentFingerprint() {
        val expected = createTestCertificate()
        val actual = createTestCertificate()
        val manager =
            PinnedCertificateTrustManager(
                testFingerprintBytes(sha256Fingerprint(expected.certificate)),
            )

        assertThrows(CertificateException::class.java) {
            manager.checkServerTrusted(arrayOf(actual.certificate), "RSA")
        }
    }

    @Test
    fun rejectsExpiredCertificate() {
        val expired = createTestCertificate(validityDays = -1)
        val manager =
            PinnedCertificateTrustManager(
                testFingerprintBytes(sha256Fingerprint(expired.certificate)),
            )

        assertThrows(CertificateException::class.java) {
            manager.checkServerTrusted(arrayOf(expired.certificate), "RSA")
        }
    }

    @Test
    fun rejectsEmptyChain() {
        val certificate = createTestCertificate()
        val manager =
            PinnedCertificateTrustManager(
                testFingerprintBytes(sha256Fingerprint(certificate.certificate)),
            )

        assertThrows(CertificateException::class.java) {
            manager.checkServerTrusted(emptyArray<X509Certificate>(), "RSA")
        }
    }

    @Test
    fun rejectsClientAuthentication() {
        val certificate = createTestCertificate()
        val manager =
            PinnedCertificateTrustManager(
                testFingerprintBytes(sha256Fingerprint(certificate.certificate)),
            )

        assertThrows(CertificateException::class.java) {
            manager.checkClientTrusted(arrayOf(certificate.certificate), "RSA")
        }
    }

    @Test
    fun formatsFingerprintAsLowercaseSha256() {
        val certificate = createTestCertificate()
        val digest = MessageDigest.getInstance("SHA-256").digest(certificate.certificate.encoded)
        val expected = BigInteger(1, digest).toString(16).padStart(64, '0')

        assertEquals(expected, sha256Fingerprint(certificate.certificate))
    }

    @Test
    fun rejectsInvalidFingerprint() {
        assertThrows(IllegalArgumentException::class.java) {
            AgentTls.createHttpClient("no-es-una-huella")
        }
        assertThrows(IllegalArgumentException::class.java) {
            AgentTls.createWebSocketClient("no-es-una-huella")
        }
    }

    @Test
    fun pinnedHttpClientConnectsToServerWithMatchingCertificate() {
        val certificate = createTestCertificate()
        val serverCertificates =
            HandshakeCertificates
                .Builder()
                .heldCertificate(certificate)
                .build()
        val server = MockWebServer()
        server.useHttps(serverCertificates.sslSocketFactory(), false)
        server.enqueue(MockResponse().setBody("ok"))
        server.start(InetAddress.getByName(LOOPBACK), 0)

        try {
            val client = AgentTls.createHttpClient(sha256Fingerprint(certificate.certificate))
            val request = Request.Builder().url(resourceUrl(server)).build()

            client.newCall(request).execute().use { response ->
                assertTrue(response.isSuccessful)
                assertEquals("ok", response.body.string())
            }
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun pinnedHttpClientRejectsServerWithDifferentCertificate() {
        val certificate = createTestCertificate()
        val serverCertificates =
            HandshakeCertificates
                .Builder()
                .heldCertificate(certificate)
                .build()
        val server = MockWebServer()
        server.useHttps(serverCertificates.sslSocketFactory(), false)
        server.enqueue(MockResponse().setBody("ok"))
        server.start(InetAddress.getByName(LOOPBACK), 0)

        try {
            val wrong = createTestCertificate()
            val client = AgentTls.createHttpClient(sha256Fingerprint(wrong.certificate))
            val request = Request.Builder().url(resourceUrl(server)).build()
            val failure =
                assertThrows(IOException::class.java) {
                    client.newCall(request).execute().close()
                }
            val certificateFailure =
                generateSequence<Throwable>(failure) { it.cause }.any {
                    it is CertificateException
                }

            assertTrue(certificateFailure)
        } finally {
            server.shutdown()
        }
    }

    private fun resourceUrl(server: MockWebServer): String = "https://$LOOPBACK:${server.port}/estado"

    private companion object {
        const val LOOPBACK = "127.0.0.1"
    }
}
