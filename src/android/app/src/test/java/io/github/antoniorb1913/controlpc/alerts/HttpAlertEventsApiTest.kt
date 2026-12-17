package io.github.antoniorb1913.controlpc.alerts

import io.github.antoniorb1913.controlpc.createTestCertificate
import io.github.antoniorb1913.controlpc.network.AgentTls
import io.github.antoniorb1913.controlpc.network.sha256Fingerprint
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.tls.HandshakeCertificates
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.net.InetAddress
import java.time.Instant

class HttpAlertEventsApiTest {
    private lateinit var server: MockWebServer
    private lateinit var api: HttpAlertEventsApi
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
        api =
            HttpAlertEventsApi(
                client = AgentTls.createHttpClient(certificateFingerprint),
                host = LOOPBACK,
                port = server.port,
                token = TOKEN,
            )
    }

    @After
    fun tearDown() {
        api.close()
        server.shutdown()
    }

    @Test
    fun fetchParsesEventsAndSendsAuthorizedPagedRequest() =
        runBlocking {
            server.enqueue(jsonResponse(validPage()))

            val page = api.fetch(afterId = 10, limit = 50)
            val request = server.takeRequest()
            val requestUrl = requireNotNull(request.requestUrl)

            assertEquals("GET", request.method)
            assertEquals("/api/v1/alerts/events", requestUrl.encodedPath)
            assertEquals("10", requestUrl.queryParameter("afterId"))
            assertEquals("50", requestUrl.queryParameter("limit"))
            assertEquals("Bearer $TOKEN", request.getHeader("Authorization"))
            assertEquals("application/json", request.getHeader("Accept"))
            assertEquals(14, page.latestEventId)
            assertEquals(2, page.events.size)

            val raised = page.events[0]
            assertEquals(11, raised.id)
            assertEquals("cpu-high", raised.ruleId)
            assertEquals("CPU alta", raised.ruleName)
            assertEquals("cpu-temp", raised.sensorId)
            assertEquals(AlertEventKind.Raised, raised.kind)
            assertEquals(AlertComparison.Above, raised.comparison)
            assertEquals(80.0, raised.threshold, 0.0)
            assertEquals(86.5, raised.value, 0.0)
            assertEquals(Instant.parse("2026-12-17T13:00:00Z").toEpochMilli(), raised.occurredAtUtcMillis)
            assertEquals(false, raised.quietHours)

            val cleared = page.events[1]
            assertEquals(12, cleared.id)
            assertEquals(AlertEventKind.Cleared, cleared.kind)
            assertEquals(AlertComparison.Below, cleared.comparison)
            assertEquals(true, cleared.quietHours)
            assertEquals("Prueba", cleared.ruleName)
        }

    @Test
    fun mapsHttpStatusesToFailureKinds() =
        runBlocking {
            val expected =
                mapOf(
                    400 to AlertEventsFailureKind.InvalidResponse,
                    401 to AlertEventsFailureKind.Unauthorized,
                    403 to AlertEventsFailureKind.Forbidden,
                    404 to AlertEventsFailureKind.InvalidResponse,
                    500 to AlertEventsFailureKind.Server,
                    503 to AlertEventsFailureKind.Unavailable,
                )

            expected.forEach { (status, kind) ->
                server.enqueue(jsonResponse("{}", status))
                assertEquals(kind, failureKindFor(afterId = 0, limit = 10))
            }
        }

    @Test
    fun rejectsMalformedOrInvalidResponses() =
        runBlocking {
            val bodies =
                listOf(
                    "no-es-json",
                    validPage(events = listOf(event(id = 12), event(id = 11))),
                    validPage(latestEventId = 11),
                    validPage(events = listOf(event(kind = "dismissed"))),
                    validPage(events = listOf(event(id = 11), event(id = 12))),
                )

            bodies.forEach { body ->
                server.enqueue(jsonResponse(body))
                assertEquals(
                    AlertEventsFailureKind.InvalidResponse,
                    failureKindFor(afterId = 0, limit = if (body == bodies.last()) 1 else 10),
                )
            }
        }

    @Test
    fun mapsPinnedCertificateFailureToSecureConnection() =
        runBlocking {
            val wrongCertificate = createTestCertificate()
            val wrongApi =
                HttpAlertEventsApi(
                    client = AgentTls.createHttpClient(sha256Fingerprint(wrongCertificate.certificate)),
                    host = LOOPBACK,
                    port = server.port,
                    token = TOKEN,
                )
            server.enqueue(jsonResponse(validPage()))

            try {
                wrongApi.fetch(afterId = 0, limit = 10)
                fail("Se esperaba un error de certificado.")
            } catch (exception: AlertEventsApiException) {
                assertEquals(AlertEventsFailureKind.SecureConnection, exception.kind)
            } finally {
                wrongApi.close()
            }
        }

    private suspend fun failureKindFor(
        afterId: Long,
        limit: Int,
    ): AlertEventsFailureKind {
        try {
            api.fetch(afterId, limit)
        } catch (exception: AlertEventsApiException) {
            return exception.kind
        }

        fail("Se esperaba un error de alertas.")
        error("No se alcanzó el error.")
    }

    private fun validPage(
        events: List<String> =
            listOf(
                event(),
                event(
                    id = 12,
                    ruleId = "disk-low",
                    ruleName = "Prueba",
                    sensorId = "monitoring-volume:C:free_percent",
                    kind = "cleared",
                    comparison = "below",
                    threshold = 20.0,
                    value = 26.0,
                    quietHours = true,
                ),
            ),
        latestEventId: Long = 14,
    ): String =
        """
        {
          "events": [${events.joinToString(",")}],
          "latestEventId": $latestEventId
        }
        """.trimIndent()

    private fun event(
        id: Long = 11,
        ruleId: String = "cpu-high",
        ruleName: String = "CPU alta",
        sensorId: String = "cpu-temp",
        kind: String = "raised",
        comparison: String = "above",
        threshold: Double = 80.0,
        value: Double = 86.5,
        occurredAtUtc: String = "2026-12-17T13:00:00+00:00",
        quietHours: Boolean = false,
    ): String =
        """
        {
          "id": $id,
          "ruleId": "$ruleId",
          "ruleName": "$ruleName",
          "sensorId": "$sensorId",
          "kind": "$kind",
          "comparison": "$comparison",
          "threshold": $threshold,
          "value": $value,
          "occurredAtUtc": "$occurredAtUtc",
          "quietHours": $quietHours
        }
        """.trimIndent()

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
        val TOKEN = "D".repeat(43)
    }
}
