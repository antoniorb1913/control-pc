package io.github.antoniorb1913.controlpc.pairing

import io.github.antoniorb1913.controlpc.createTestCertificate
import io.github.antoniorb1913.controlpc.network.AgentTls
import io.github.antoniorb1913.controlpc.network.sha256Fingerprint
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.tls.HandshakeCertificates
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.net.InetAddress

class PairingApiTest {
    private val pairingId = "A".repeat(22)
    private val pairingCode = "B".repeat(22)
    private val deviceId = "C".repeat(22)
    private val token = "D".repeat(43)
    private val deviceName = "Móvil de prueba"
    private lateinit var server: MockWebServer
    private lateinit var certificateFingerprint: String

    @Before
    fun setUp() {
        val certificate = createTestCertificate()
        certificateFingerprint = sha256Fingerprint(certificate.certificate)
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
    fun completesPairingWithJsonRequestAndValidatesResponse() =
        runBlocking {
            server.enqueue(
                jsonResponse(
                    """{"deviceId":"$deviceId","token":"$token","permissions":["monitor","files"]}""",
                ),
            )

            val credentials = api().completePairing(pairingId, pairingCode, deviceName)
            val request = server.takeRequest()
            val body = Json.parseToJsonElement(request.body.readUtf8()).jsonObject

            assertEquals("POST", request.method)
            assertEquals("/api/v1/pairing/complete", request.path)
            assertEquals("application/json; charset=utf-8", request.getHeader("Content-Type"))
            assertNull(request.getHeader("Authorization"))
            assertEquals(pairingId, body["pairingId"]?.jsonPrimitive?.content)
            assertEquals(pairingCode, body["pairingCode"]?.jsonPrimitive?.content)
            assertEquals(deviceName, body["deviceName"]?.jsonPrimitive?.content)
            assertEquals(deviceId, credentials.deviceId)
            assertEquals(token, credentials.token)
            assertEquals(setOf("monitor", "files"), credentials.permissions)
        }

    @Test
    fun mapsRejectedPairingToRejectedWithServerMessage() =
        runBlocking {
            val failure =
                failureFor(
                    jsonResponse(
                        """{"error":"pairing_rejected","message":"El código ha caducado."}""",
                        status = 400,
                    ),
                )

            assertEquals(PairingFailureKind.Rejected, failure.kind)
            assertEquals("El código ha caducado.", failure.serverMessage)
        }

    @Test
    fun mapsUnauthorizedPairingToRejected() =
        runBlocking {
            val failure =
                failureFor(
                    jsonResponse(
                        """{"error":"pairing_rejected","message":"Código no válido."}""",
                        status = 401,
                    ),
                )

            assertEquals(PairingFailureKind.Rejected, failure.kind)
            assertEquals("Código no válido.", failure.serverMessage)
        }

    @Test
    fun mapsMissingEndpointToInvalidResponse() =
        runBlocking {
            val failure = failureFor(jsonResponse("""{"error":"not_found","message":"No existe."}""", 404))

            assertEquals(PairingFailureKind.InvalidResponse, failure.kind)
        }

    @Test
    fun mapsServerErrorToServerWithMessage() =
        runBlocking {
            val failure =
                failureFor(
                    jsonResponse(
                        """{"error":"internal","message":"No se pudo completar."}""",
                        status = 500,
                    ),
                )

            assertEquals(PairingFailureKind.Server, failure.kind)
            assertEquals("No se pudo completar.", failure.serverMessage)
        }

    @Test
    fun rejectsResponseWithInvalidCredentialShape() =
        runBlocking {
            val failure =
                failureFor(
                    jsonResponse(
                        """{"deviceId":"$deviceId","token":"corto","permissions":["monitor"]}""",
                    ),
                )

            assertEquals(PairingFailureKind.InvalidResponse, failure.kind)
        }

    @Test
    fun rejectsMalformedResponseBody() =
        runBlocking {
            val failure = failureFor(jsonResponse("no-es-json"))

            assertEquals(PairingFailureKind.InvalidResponse, failure.kind)
        }

    @Test
    fun mapsPinnedCertificateFailureToSecureConnection() =
        runBlocking {
            server.enqueue(jsonResponse("""{"deviceId":"$deviceId","token":"$token","permissions":["monitor"]}"""))
            val wrongCertificate = createTestCertificate()
            val wrongFingerprint = sha256Fingerprint(wrongCertificate.certificate)
            val client = AgentTls.createHttpClient(wrongFingerprint)
            val pairingApi = PairingApi(client, LOOPBACK, server.port)
            var failure: PairingException? = null

            try {
                pairingApi.completePairing(pairingId, pairingCode, deviceName)
                fail("Se esperaba un error de certificado.")
            } catch (exception: PairingException) {
                failure = exception
            }

            assertEquals(PairingFailureKind.SecureConnection, failure?.kind)
        }

    private fun api(): PairingApi {
        val client = AgentTls.createHttpClient(certificateFingerprint)

        return PairingApi(client, LOOPBACK, server.port)
    }

    private suspend fun failureFor(response: MockResponse): PairingException {
        server.enqueue(response)
        var failure: PairingException? = null

        try {
            api().completePairing(pairingId, pairingCode, deviceName)
            fail("Se esperaba un error de emparejamiento.")
        } catch (exception: PairingException) {
            failure = exception
        }

        return requireNotNull(failure)
    }

    private fun jsonResponse(
        body: String,
        status: Int = 200,
    ): MockResponse =
        MockResponse()
            .setResponseCode(status)
            .setHeader("Content-Type", "application/json")
            .setBody(body)

    private companion object {
        const val LOOPBACK = "127.0.0.1"
    }
}
