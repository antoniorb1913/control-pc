package io.github.antoniorb1913.controlpc.pairing

import io.github.antoniorb1913.controlpc.createTestCertificate
import io.github.antoniorb1913.controlpc.network.sha256Fingerprint
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.tls.HandshakeCertificates
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.InetAddress

class HttpPairingEndpointVerifierTest {
    private val certificate = createTestCertificate()
    private val fingerprint = sha256Fingerprint(certificate.certificate)
    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        val serverCertificates =
            HandshakeCertificates
                .Builder()
                .heldCertificate(certificate)
                .build()
        server = MockWebServer()
        server.useHttps(serverCertificates.sslSocketFactory(), false)
        server.start(InetAddress.getByName(LOOPBACK), 0)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun verifiesEndpointWithPinnedCertificateAndPairingToken() =
        runBlocking {
            server.enqueue(MockResponse().setResponseCode(200).setBody("""{"deviceId":"${deviceId()}"}"""))
            val record = pairing(fingerprint)

            val verified = HttpPairingEndpointVerifier().verify(record, LOOPBACK, server.port)
            val request = server.takeRequest()

            assertTrue(verified)
            assertEquals("GET", request.method)
            assertEquals("/api/v1/me", request.path)
            assertEquals("Bearer ${record.token}", request.getHeader("Authorization"))
        }

    @Test
    fun rejectsEndpointWithDifferentCertificate() =
        runBlocking {
            server.enqueue(MockResponse().setResponseCode(200))
            val otherFingerprint = sha256Fingerprint(createTestCertificate().certificate)

            assertFalse(
                HttpPairingEndpointVerifier().verify(
                    pairing(otherFingerprint),
                    LOOPBACK,
                    server.port,
                ),
            )
        }

    @Test
    fun rejectsEndpointThatDoesNotAcceptTheToken() =
        runBlocking {
            server.enqueue(MockResponse().setResponseCode(401))

            assertFalse(
                HttpPairingEndpointVerifier().verify(
                    pairing(fingerprint),
                    LOOPBACK,
                    server.port,
                ),
            )
        }

    private fun deviceId(): String = "C".repeat(22)

    private fun pairing(fingerprint: String): PairingRecord =
        PairingRecord(
            host = LOOPBACK,
            port = server.port,
            fingerprint = fingerprint,
            pcName = "Control PC",
            deviceId = deviceId(),
            deviceName = "Móvil de prueba",
            token = "B".repeat(43),
            permissions = setOf("monitor", "files"),
        )

    private companion object {
        const val LOOPBACK = "127.0.0.1"
    }
}
