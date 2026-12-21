package io.github.antoniorb1913.controlpc.cleanup

import io.github.antoniorb1913.controlpc.createTestCertificate
import io.github.antoniorb1913.controlpc.network.AgentTls
import io.github.antoniorb1913.controlpc.network.sha256Fingerprint
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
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
import java.time.OffsetDateTime

class HttpCleanupApiTest {
    private lateinit var server: MockWebServer
    private lateinit var client: OkHttpClient
    private lateinit var api: HttpCleanupApi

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
        client = AgentTls.createCleanupHttpClient(sha256Fingerprint(certificate.certificate))
        api = HttpCleanupApi(client, LOOPBACK, server.port, TOKEN)
    }

    @After
    fun tearDown() {
        api.close()
        server.shutdown()
    }

    @Test
    fun previewsCategoriesAfterTlsPinning() =
        runBlocking {
            server.enqueue(jsonResponse(PREVIEW_JSON))

            val preview = api.preview()
            val request = server.takeRequest()

            assertEquals("GET", request.method)
            assertEquals("/api/v1/cleanup/preview", request.requestUrl?.encodedPath)
            assertEquals("Bearer $TOKEN", request.getHeader("Authorization"))
            assertEquals("token-1", preview.confirmationToken)
            assertEquals(
                OffsetDateTime.parse("2026-12-21T13:05:00+00:00").toInstant().toEpochMilli(),
                preview.expiresAtUtcMillis,
            )
            assertEquals(4, preview.categories.size)
            assertEquals("recycle_bin", preview.categories[0].id)
            assertEquals(2L, preview.categories[0].files)
            assertEquals(2048L, preview.categories[0].bytes)
            assertFalse(preview.categories[3].available)
            assertEquals(
                "El ayudante de limpieza no está disponible.",
                preview.categories[3].unavailableReason,
            )
            assertTrue(preview.selectableCategories.any { category -> category.id == "downloads" })
        }

    @Test
    fun executesSelectedCategoriesAndParsesResult() =
        runBlocking {
            server.enqueue(jsonResponse(EXECUTION_JSON))

            val result =
                api.execute(
                    confirmationToken = "token-1",
                    categoryIds = listOf("downloads", "user_temp"),
                )
            val request = server.takeRequest()
            val body = Json.parseToJsonElement(request.body.readUtf8()).jsonObject

            assertEquals("POST", request.method)
            assertEquals("/api/v1/cleanup/execute", request.requestUrl?.encodedPath)
            assertEquals("Bearer $TOKEN", request.getHeader("Authorization"))
            assertEquals("token-1", body["confirmationToken"]?.jsonPrimitive?.content)
            assertEquals(
                listOf("downloads", "user_temp"),
                body["categories"]?.jsonArray?.map { element -> element.jsonPrimitive.content },
            )
            assertEquals(1, result.successfulCategories.size)
            assertEquals(1, result.failedCategories.size)
            assertEquals(12L, result.deletedBytes)
            assertEquals(4L, result.skippedFiles)
            assertEquals(10L, result.failedCategories.single().deletedBytes)
        }

    @Test
    fun mapsServerErrorsToCleanupFailures() =
        runBlocking {
            val cases =
                listOf(
                    Triple(400, "cleanup_invalid_request", CleanupFailureKind.InvalidRequest),
                    Triple(401, "unauthorized", CleanupFailureKind.Unauthorized),
                    Triple(403, "forbidden", CleanupFailureKind.PermissionRequired),
                    Triple(409, "cleanup_confirmation_invalid", CleanupFailureKind.PreviewExpired),
                    Triple(409, "cleanup_category_unavailable", CleanupFailureKind.CategoryUnavailable),
                    Triple(409, "otro_conflicto", CleanupFailureKind.Conflict),
                    Triple(503, "cleanup_failed", CleanupFailureKind.Unavailable),
                    Triple(500, "internal_error", CleanupFailureKind.Server),
                )

            cases.forEach { (status, code, expectedKind) ->
                server.enqueue(
                    jsonResponse(
                        """{"error":"$code","message":"Error de prueba."}""",
                        code = status,
                    ),
                )

                val failure = failureFor { api.execute("token-1", listOf("downloads")) }

                assertEquals("HTTP $status ($code)", expectedKind, failure.kind)
                assertEquals(code, failure.code)
            }
        }

    @Test
    fun previewPermissionFailureAndInvalidResultsAreRejected() =
        runBlocking {
            server.enqueue(
                jsonResponse(
                    """{"error":"forbidden","message":"Sin permiso."}""",
                    code = 403,
                ),
            )
            val permissionFailure = failureFor { api.preview() }
            assertEquals(CleanupFailureKind.PermissionRequired, permissionFailure.kind)

            server.enqueue(
                jsonResponse(
                    """
                    {
                      "completedAtUtc": "2026-12-21T13:00:15+00:00",
                      "categories": [
                        {
                          "id": "user_temp",
                          "name": "Temporales del usuario",
                          "success": true,
                          "deletedFiles": 0,
                          "deletedBytes": 0,
                          "skippedFiles": 0,
                          "skippedBytes": 0
                        }
                      ]
                    }
                    """.trimIndent(),
                ),
            )
            val unexpectedResult = failureFor { api.execute("token-1", listOf("downloads")) }
            assertEquals(CleanupFailureKind.InvalidResponse, unexpectedResult.kind)

            server.enqueue(jsonResponse("""{"confirmationToken":"token-1","categories":[]}"""))
            val invalidPreview = failureFor { api.preview() }
            assertEquals(CleanupFailureKind.InvalidResponse, invalidPreview.kind)
        }

    private suspend fun failureFor(block: suspend () -> Unit): CleanupFailure {
        try {
            block()
        } catch (exception: CleanupApiException) {
            return exception.failure
        }
        error("Se esperaba un error de limpieza.")
    }

    private fun jsonResponse(
        body: String,
        code: Int = 200,
    ): MockResponse =
        MockResponse()
            .setResponseCode(code)
            .setHeader("Content-Type", "application/json")
            .setBody(body)

    private companion object {
        const val LOOPBACK = "127.0.0.1"
        const val TOKEN = "token-de-prueba"

        val PREVIEW_JSON =
            """
            {
              "confirmationToken": "token-1",
              "expiresAtUtc": "2026-12-21T13:05:00+00:00",
              "categories": [
                {
                  "id": "recycle_bin",
                  "name": "Papelera de reciclaje",
                  "available": true,
                  "files": 2,
                  "bytes": 2048
                },
                {
                  "id": "downloads",
                  "name": "Descargas",
                  "available": true,
                  "files": 1,
                  "bytes": 12
                },
                {
                  "id": "user_temp",
                  "name": "Temporales del usuario",
                  "available": true,
                  "files": 0,
                  "bytes": 0
                },
                {
                  "id": "windows_temp",
                  "name": "Temporales de Windows",
                  "available": false,
                  "files": 0,
                  "bytes": 0,
                  "unavailableReason": "El ayudante de limpieza no está disponible."
                }
              ]
            }
            """.trimIndent()

        val EXECUTION_JSON =
            """
            {
              "completedAtUtc": "2026-12-21T13:00:15+00:00",
              "categories": [
                {
                  "id": "downloads",
                  "name": "Descargas",
                  "success": true,
                  "deletedFiles": 1,
                  "deletedBytes": 12,
                  "skippedFiles": 4,
                  "skippedBytes": 20
                },
                {
                  "id": "user_temp",
                  "name": "Temporales del usuario",
                  "success": false,
                  "deletedFiles": 5,
                  "deletedBytes": 10,
                  "skippedFiles": 1,
                  "skippedBytes": 5,
                  "message": "No se pudo limpiar la carpeta."
                }
              ]
            }
            """.trimIndent()
    }
}
