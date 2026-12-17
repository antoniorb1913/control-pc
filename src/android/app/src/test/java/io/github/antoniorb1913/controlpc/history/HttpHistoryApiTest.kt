package io.github.antoniorb1913.controlpc.history

import io.github.antoniorb1913.controlpc.createTestCertificate
import io.github.antoniorb1913.controlpc.network.AgentTls
import io.github.antoniorb1913.controlpc.network.sha256Fingerprint
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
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

class HttpHistoryApiTest {
    private lateinit var server: MockWebServer
    private lateinit var client: OkHttpClient
    private lateinit var api: HttpHistoryApi

    @Before
    fun setUp() {
        val certificate = createTestCertificate()
        val serverCertificates =
            HandshakeCertificates
                .Builder()
                .heldCertificate(certificate)
                .build()
        server = MockWebServer()
        server.useHttps(serverCertificates.sslSocketFactory(), false)
        server.start(InetAddress.getByName(LOOPBACK), 0)
        client = AgentTls.createHttpClient(sha256Fingerprint(certificate.certificate))
        api = HttpHistoryApi(client, LOOPBACK, server.port, TOKEN)
    }

    @After
    fun tearDown() {
        api.close()
        server.shutdown()
    }

    @Test
    fun fetchParsesResponseAndSendsAuthorizedQuery() =
        runBlocking {
            server.enqueue(
                jsonResponse(
                    """
                    {
                      "fromUtc": "2026-12-17T13:00:00+00:00",
                      "toUtc": "2026-12-17T14:00:00+00:00",
                      "resolutionSeconds": 60,
                      "series": [
                        {
                          "id": "cpu-temp",
                          "points": [
                            {
                              "startUtc": "2026-12-17T13:00:00+00:00",
                              "minimum": 40.0,
                              "maximum": 44.0,
                              "average": 42.0,
                              "sampleCount": 60
                            }
                          ]
                        }
                      ]
                    }
                    """.trimIndent(),
                ),
            )

            val response = api.fetch(query("cpu-temp"))
            val request = server.takeRequest()
            val requestUrl = requireNotNull(request.requestUrl)
            val point = response.series.getValue("cpu-temp").single()

            assertEquals("GET", request.method)
            assertEquals("/api/v1/history", requestUrl.encodedPath)
            assertEquals("Bearer $TOKEN", request.getHeader("Authorization"))
            assertEquals("2026-12-17T13:00:00Z", requestUrl.queryParameter("fromUtc"))
            assertEquals("2026-12-17T14:00:00Z", requestUrl.queryParameter("toUtc"))
            assertEquals("60", requestUrl.queryParameter("resolutionSeconds"))
            assertEquals(listOf("cpu-temp"), requestUrl.queryParameterValues("seriesId"))
            assertEquals(FROM_MILLIS, response.fromUtcMillis)
            assertEquals(TO_MILLIS, response.toUtcMillis)
            assertEquals(60, response.resolutionSeconds)
            assertEquals(FROM_MILLIS, point.startUtcMillis)
            assertEquals(40.0, point.minimum, 0.0)
            assertEquals(44.0, point.maximum, 0.0)
            assertEquals(42.0, point.average, 0.0)
            assertEquals(60, point.sampleCount)
        }

    @Test
    fun mapsRejectedHttpStatuses() =
        runBlocking {
            val expected =
                mapOf(
                    400 to HistoryFailureKind.InvalidRequest,
                    401 to HistoryFailureKind.Unauthorized,
                    403 to HistoryFailureKind.Forbidden,
                    404 to HistoryFailureKind.NotFound,
                    503 to HistoryFailureKind.Unavailable,
                    500 to HistoryFailureKind.Server,
                )

            expected.forEach { (status, kind) ->
                assertEquals(kind, failureKindFor(MockResponse().setResponseCode(status)))
            }
        }

    @Test
    fun mapsPinnedCertificateFailureToSecureConnection() =
        runBlocking {
            server.enqueue(jsonResponse(validResponse("cpu-temp")))
            val wrongCertificate = createTestCertificate()
            val wrongClient =
                AgentTls.createHttpClient(sha256Fingerprint(wrongCertificate.certificate))
            val wrongApi = HttpHistoryApi(wrongClient, LOOPBACK, server.port, TOKEN)

            try {
                wrongApi.fetch(query("cpu-temp"))
                fail("Se esperaba un error de certificado.")
            } catch (exception: HistoryApiException) {
                assertEquals(HistoryFailureKind.SecureConnection, exception.kind)
            } finally {
                wrongApi.close()
            }
        }

    @Test
    fun rejectsMalformedOrInvalidResponses() =
        runBlocking {
            server.enqueue(jsonResponse("no-es-json"))
            server.enqueue(jsonResponse(validResponse("cpu-temp", startUtc = "2026-12-17T13:00:30+00:00")))
            server.enqueue(
                jsonResponse(
                    """
                    {
                      "fromUtc": "2026-12-17T13:00:00+00:00",
                      "toUtc": "2026-12-17T14:00:00+00:00",
                      "resolutionSeconds": 60,
                      "series": [
                        {"id": "otro", "points": []},
                        {"id": "cpu-temp", "points": []}
                      ]
                    }
                    """.trimIndent(),
                ),
            )

            repeat(3) {
                assertEquals(HistoryFailureKind.InvalidResponse, failureKindFor())
            }
        }

    private suspend fun failureKindFor(response: MockResponse? = null): HistoryFailureKind {
        if (response != null) {
            server.enqueue(response)
        }
        try {
            api.fetch(query("cpu-temp"))
        } catch (exception: HistoryApiException) {
            return exception.kind
        }
        fail("Se esperaba un error de historial.")
        error("No se alcanzó el error.")
    }

    private fun query(sensorId: String): HistoryQuery =
        HistoryQuery(
            fromUtcMillis = FROM_MILLIS,
            toUtcMillis = TO_MILLIS,
            resolutionSeconds = 60,
            sensorIds = listOf(sensorId),
        )

    private fun validResponse(
        sensorId: String,
        startUtc: String = "2026-12-17T13:00:00+00:00",
    ): String =
        """
        {
          "fromUtc": "2026-12-17T13:00:00+00:00",
          "toUtc": "2026-12-17T14:00:00+00:00",
          "resolutionSeconds": 60,
          "series": [
            {
              "id": "$sensorId",
              "points": [
                {
                  "startUtc": "$startUtc",
                  "minimum": 40.0,
                  "maximum": 44.0,
                  "average": 42.0,
                  "sampleCount": 60
                }
              ]
            }
          ]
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
        val FROM_MILLIS: Long = Instant.parse("2026-12-17T13:00:00Z").toEpochMilli()
        val TO_MILLIS: Long = Instant.parse("2026-12-17T14:00:00Z").toEpochMilli()
    }
}
