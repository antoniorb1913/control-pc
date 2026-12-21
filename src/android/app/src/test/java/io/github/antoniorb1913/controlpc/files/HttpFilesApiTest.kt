package io.github.antoniorb1913.controlpc.files

import io.github.antoniorb1913.controlpc.createTestCertificate
import io.github.antoniorb1913.controlpc.network.AgentTls
import io.github.antoniorb1913.controlpc.network.sha256Fingerprint
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.tls.HandshakeCertificates
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.InetAddress
import java.time.Instant

class HttpFilesApiTest {
    private lateinit var server: MockWebServer
    private lateinit var client: OkHttpClient
    private lateinit var api: HttpFilesApi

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
        client = AgentTls.createTransferHttpClient(sha256Fingerprint(certificate.certificate))
        api = HttpFilesApi(client, LOOPBACK, server.port, TOKEN)
    }

    @After
    fun tearDown() {
        api.close()
        server.shutdown()
    }

    @Test
    fun fetchRootsAfterTlsPinning() =
        runBlocking {
            server.enqueue(
                jsonResponse(
                    """
                    {
                      "roots": [
                        {"id": "root-1", "name": "Descargas", "path": "/Datos/Descargas"}
                      ],
                      "maxUploadBytes": 1000,
                      "maxChunkBytes": 64
                    }
                    """.trimIndent(),
                ),
            )

            val roots = api.roots()
            val request = server.takeRequest()

            assertEquals("GET", request.method)
            assertEquals("/api/v1/files/roots", request.requestUrl?.encodedPath)
            assertEquals("Bearer $TOKEN", request.getHeader("Authorization"))
            assertEquals("Descargas", roots.roots.single().name)
            assertEquals("/Datos/Descargas", roots.roots.single().path)
            assertEquals(1000L, roots.maxUploadBytes)
            assertEquals(64, roots.maxChunkBytes)
        }

    @Test
    fun listsEntriesAndMetadataWithEncodedPath() =
        runBlocking {
            server.enqueue(
                jsonResponse(
                    """
                    {
                      "rootId": "root-1",
                      "path": "carpeta",
                      "entries": [
                        {
                          "name": "sub",
                          "path": "carpeta/sub",
                          "kind": "directory",
                          "createdAtUtc": "2026-12-20T20:00:00+00:00",
                          "modifiedAtUtc": "2026-12-20T20:01:00+00:00"
                        },
                        {
                          "name": "a.txt",
                          "path": "carpeta/a.txt",
                          "kind": "file",
                          "sizeBytes": 5,
                          "createdAtUtc": "2026-12-20T20:00:00+00:00",
                          "modifiedAtUtc": "2026-12-20T20:01:00+00:00"
                        }
                      ]
                    }
                    """.trimIndent(),
                ),
            )
            server.enqueue(
                jsonResponse(
                    """
                    {
                      "rootId": "root-1",
                      "entry": {
                        "name": "a.txt",
                        "path": "carpeta/a.txt",
                        "kind": "file",
                        "sizeBytes": 5,
                        "createdAtUtc": "2026-12-20T20:00:00+00:00",
                        "modifiedAtUtc": "2026-12-20T20:01:00+00:00"
                      }
                    }
                    """.trimIndent(),
                ),
            )

            val listing = api.entries("root-1", "carpeta/a b")
            val listingRequest = server.takeRequest()
            val metadata = api.metadata("root-1", "carpeta/a.txt")
            val metadataRequest = server.takeRequest()

            assertEquals("/api/v1/files/roots/root-1/entries", listingRequest.requestUrl?.encodedPath)
            assertEquals("carpeta/a b", listingRequest.requestUrl?.queryParameter("path"))
            assertEquals(RemoteEntryKind.Directory, listing.entries[0].kind)
            assertNull(listing.entries[0].sizeBytes)
            assertEquals(RemoteEntryKind.File, listing.entries[1].kind)
            assertEquals(5L, listing.entries[1].sizeBytes)
            assertEquals(Instant.parse("2026-12-20T20:00:00Z").toEpochMilli(), listing.entries[1].createdAtUtcMillis)
            assertEquals("/api/v1/files/roots/root-1/metadata", metadataRequest.requestUrl?.encodedPath)
            assertEquals("carpeta/a.txt", metadataRequest.requestUrl?.queryParameter("path"))
            assertEquals("a.txt", metadata.name)
        }

    @Test
    fun parsesTransferHistoryAndLimit() =
        runBlocking {
            server.enqueue(
                jsonResponse(
                    """
                    {
                      "transfers": [
                        {
                          "id": "t1",
                          "rootId": "root-1",
                          "path": "a.bin",
                          "name": "a.bin",
                          "direction": "download",
                          "status": "completed",
                          "totalBytes": 4,
                          "transferredBytes": 4,
                          "createdAtUtc": "2026-12-20T20:00:00+00:00",
                          "updatedAtUtc": "2026-12-20T20:00:01+00:00",
                          "completedAtUtc": "2026-12-20T20:00:01+00:00"
                        },
                        {
                          "id": "t2",
                          "rootId": "root-1",
                          "path": "b.bin",
                          "name": "b.bin",
                          "direction": "upload",
                          "status": "failed",
                          "totalBytes": 8,
                          "transferredBytes": 8,
                          "sha256": "abc",
                          "error": "hash_mismatch",
                          "createdAtUtc": "2026-12-20T20:00:00+00:00",
                          "updatedAtUtc": "2026-12-20T20:00:02+00:00"
                        }
                      ]
                    }
                    """.trimIndent(),
                ),
            )

            val transfers = api.transfers(2)
            val request = server.takeRequest()

            assertEquals("/api/v1/files/transfers", request.requestUrl?.encodedPath)
            assertEquals("2", request.requestUrl?.queryParameter("limit"))
            assertEquals(FileTransferDirection.Download, transfers[0].direction)
            assertEquals(FileTransferStatus.Completed, transfers[0].status)
            assertNull(transfers[0].sha256)
            assertEquals(FileTransferDirection.Upload, transfers[1].direction)
            assertEquals(FileTransferStatus.Failed, transfers[1].status)
            assertEquals("hash_mismatch", transfers[1].errorCode)
        }

    @Test
    fun createsUploadAndSendsAnAuthorizedChunk() =
        runBlocking {
            server.enqueue(jsonResponse(uploadTransferJson(transferred = 0, status = "in_progress"), 201))
            server.enqueue(jsonResponse(uploadTransferJson(transferred = 7, status = "in_progress")))
            val create =
                UploadCreate(
                    rootId = "root-1",
                    path = "carpeta/a.txt",
                    sizeBytes = 10,
                    sha256 = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
                    overwrite = false,
                )

            val created = api.createUpload(create)
            val createRequest = server.takeRequest()
            val requestJson = Json.parseToJsonElement(createRequest.body.readUtf8()).jsonObject

            assertEquals("POST", createRequest.method)
            assertEquals("/api/v1/files/uploads", createRequest.requestUrl?.encodedPath)
            assertEquals("application/json; charset=utf-8", createRequest.getHeader("Content-Type"))
            assertEquals("root-1", requestJson.getValue("rootId").jsonPrimitive.content)
            assertEquals("carpeta/a.txt", requestJson.getValue("path").jsonPrimitive.content)
            assertEquals("10", requestJson.getValue("sizeBytes").jsonPrimitive.content)
            assertEquals(create.sha256, requestJson.getValue("sha256").jsonPrimitive.content)
            assertEquals("false", requestJson.getValue("overwrite").jsonPrimitive.content)
            assertEquals(FileTransferStatus.InProgress, created.status)

            val chunk = byteArrayOf(1, 2, 3)
            val updated = api.uploadChunk("u1", 4, 10, chunk)
            val chunkRequest = server.takeRequest()

            assertEquals("PUT", chunkRequest.method)
            assertEquals("/api/v1/files/uploads/u1", chunkRequest.requestUrl?.encodedPath)
            assertEquals("bytes 4-6/10", chunkRequest.getHeader("Content-Range"))
            assertArrayEquals(chunk, chunkRequest.body.readByteArray())
            assertEquals(FileTransferStatus.InProgress, updated.status)
            assertEquals(7L, updated.transferredBytes)
        }

    @Test
    fun getsAndCancelsUploadAndDeletesAnEntry() =
        runBlocking {
            server.enqueue(jsonResponse(uploadTransferJson(transferred = 2, status = "in_progress")))
            server.enqueue(MockResponse().setResponseCode(204))
            server.enqueue(MockResponse().setResponseCode(204))

            api.getUpload("u1")
            val getRequest = server.takeRequest()
            api.cancelUpload("u1")
            val cancelRequest = server.takeRequest()
            api.deleteEntry("root-1", "carpeta/a.txt")
            val deleteRequest = server.takeRequest()

            assertEquals("GET", getRequest.method)
            assertEquals("/api/v1/files/uploads/u1", getRequest.requestUrl?.encodedPath)
            assertEquals("DELETE", cancelRequest.method)
            assertEquals("/api/v1/files/uploads/u1", cancelRequest.requestUrl?.encodedPath)
            assertEquals("DELETE", deleteRequest.method)
            assertEquals("/api/v1/files/roots/root-1/entries", deleteRequest.requestUrl?.encodedPath)
            assertEquals("carpeta/a.txt", deleteRequest.requestUrl?.queryParameter("path"))
        }

    @Test
    fun deletesHistoryEntryAndClearsHistory() =
        runBlocking {
            server.enqueue(MockResponse().setResponseCode(204))
            server.enqueue(MockResponse().setResponseCode(204))

            api.deleteTransfer("t1")
            val deleteRequest = server.takeRequest()
            api.clearTransfers()
            val clearRequest = server.takeRequest()

            assertEquals("DELETE", deleteRequest.method)
            assertEquals("/api/v1/files/transfers/t1", deleteRequest.requestUrl?.encodedPath)
            assertEquals("DELETE", clearRequest.method)
            assertEquals("/api/v1/files/transfers", clearRequest.requestUrl?.encodedPath)
            assertEquals("Bearer $TOKEN", deleteRequest.getHeader("Authorization"))
            assertEquals("Bearer $TOKEN", clearRequest.getHeader("Authorization"))
        }

    @Test
    fun downloadsFullAndRangeContent() =
        runBlocking {
            server.enqueue(MockResponse().setResponseCode(200).setBody("abcde"))
            val fullSink = RecordingSink()
            api.download("root-1", "a.txt", 0, fullSink)
            val fullRequest = server.takeRequest()

            assertEquals("GET", fullRequest.method)
            assertEquals("/api/v1/files/roots/root-1/content", fullRequest.requestUrl?.encodedPath)
            assertEquals("a.txt", fullRequest.requestUrl?.queryParameter("path"))
            assertNull(fullRequest.getHeader("Range"))
            assertEquals(200, fullSink.response?.statusCode)
            assertEquals(0L, fullSink.response?.offset)
            assertEquals(5L, fullSink.response?.totalBytes)
            assertEquals("abcde", fullSink.contents())

            server.enqueue(
                MockResponse()
                    .setResponseCode(206)
                    .setHeader("Content-Range", "bytes 2-3/5")
                    .setBody("cd"),
            )
            val rangeSink = RecordingSink()
            api.download("root-1", "a.txt", 2, rangeSink)
            val rangeRequest = server.takeRequest()

            assertEquals("bytes=2-", rangeRequest.getHeader("Range"))
            assertEquals(206, rangeSink.response?.statusCode)
            assertEquals(2L, rangeSink.response?.offset)
            assertEquals(5L, rangeSink.response?.totalBytes)
            assertEquals("cd", rangeSink.contents())
        }

    @Test
    fun handlesRangeFallbackByResettingOffset() =
        runBlocking {
            server.enqueue(MockResponse().setResponseCode(200).setBody("abcde"))
            val sink = RecordingSink()

            api.download("root-1", "a.txt", 3, sink)
            val request = server.takeRequest()

            assertEquals("bytes=3-", request.getHeader("Range"))
            assertEquals(0L, sink.response?.offset)
            assertEquals("abcde", sink.contents())
        }

    @Test
    fun mapsHttpErrorsAndErrorCodes() =
        runBlocking {
            val expected =
                mapOf(
                    400 to FilesFailureKind.InvalidRequest,
                    401 to FilesFailureKind.Unauthorized,
                    403 to FilesFailureKind.Forbidden,
                    404 to FilesFailureKind.NotFound,
                    409 to FilesFailureKind.Conflict,
                    410 to FilesFailureKind.Gone,
                    413 to FilesFailureKind.TooLarge,
                    416 to FilesFailureKind.RangeNotSatisfiable,
                    422 to FilesFailureKind.HashMismatch,
                    503 to FilesFailureKind.Unavailable,
                    507 to FilesFailureKind.InsufficientSpace,
                    500 to FilesFailureKind.Server,
                )

            expected.forEach { (status, kind) ->
                server.enqueue(MockResponse().setResponseCode(status))
                val failure = failureFor { api.roots() }
                assertEquals(kind, failure.kind)
            }

            server.enqueue(
                MockResponse()
                    .setResponseCode(409)
                    .setHeader("Content-Type", "application/json")
                    .setBody("""{"error":"file_conflict","message":"Ya existe."}"""),
            )
            val conflict = failureFor { api.roots() }
            assertEquals(FilesFailureKind.Conflict, conflict.kind)
            assertEquals("file_conflict", conflict.code)
        }

    @Test
    fun rejectsMalformedResponsesAndLocalSinkFailures() =
        runBlocking {
            server.enqueue(jsonResponse("no-es-json"))
            assertEquals(FilesFailureKind.InvalidResponse, failureFor { api.roots() }.kind)

            server.enqueue(
                jsonResponse(
                    """
                    {
                      "roots": [{"id": "root-1", "name": "Descargas", "path": "/Datos"}],
                      "maxUploadBytes": 1000,
                      "maxChunkBytes": 0
                    }
                    """.trimIndent(),
                ),
            )
            assertEquals(FilesFailureKind.InvalidResponse, failureFor { api.roots() }.kind)

            server.enqueue(MockResponse().setResponseCode(206).setBody("abcd"))
            assertEquals(
                FilesFailureKind.InvalidResponse,
                failureFor { api.download("root-1", "a.txt", 1, RecordingSink()) }.kind,
            )

            server.enqueue(MockResponse().setResponseCode(200).setBody("abcde"))
            val sink = RecordingSink(failWrites = true)
            assertEquals(
                FilesFailureKind.LocalStorage,
                failureFor { api.download("root-1", "a.txt", 0, sink) }.kind,
            )
        }

    @Test
    fun mapsPinnedCertificateFailureToSecureConnection() =
        runBlocking {
            server.enqueue(jsonResponse("""{"roots":[],"maxUploadBytes":1,"maxChunkBytes":1}"""))
            val wrongCertificate = createTestCertificate()
            val wrongClient =
                AgentTls.createTransferHttpClient(sha256Fingerprint(wrongCertificate.certificate))
            val wrongApi = HttpFilesApi(wrongClient, LOOPBACK, server.port, TOKEN)

            try {
                val failure = failureFor { wrongApi.roots() }
                assertEquals(FilesFailureKind.SecureConnection, failure.kind)
            } finally {
                wrongApi.close()
            }
        }

    private suspend fun failureFor(block: suspend () -> Unit): FilesFailure {
        try {
            block()
        } catch (exception: FilesApiException) {
            return exception.failure
        }
        error("Se esperaba un error de archivos.")
    }

    private fun uploadTransferJson(
        transferred: Long,
        status: String,
    ): String =
        """
        {
          "id": "u1",
          "rootId": "root-1",
          "path": "carpeta/a.txt",
          "name": "a.txt",
          "direction": "upload",
          "status": "$status",
          "totalBytes": 10,
          "transferredBytes": $transferred,
          "sha256": "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
          "createdAtUtc": "2026-12-20T20:00:00+00:00",
          "updatedAtUtc": "2026-12-20T20:00:00+00:00"
        }
        """.trimIndent()

    private fun jsonResponse(
        body: String,
        code: Int = 200,
    ): MockResponse =
        MockResponse()
            .setResponseCode(code)
            .setHeader("Content-Type", "application/json")
            .setBody(body)

    private class RecordingSink(
        private val failWrites: Boolean = false,
    ) : FilesDownloadSink {
        private val output = ByteArrayOutputStream()
        var response: FilesDownloadResponse? = null

        override fun onResponse(response: FilesDownloadResponse) {
            this.response = response
        }

        override fun write(
            buffer: ByteArray,
            length: Int,
        ) {
            if (failWrites) {
                throw IOException("sin espacio")
            }
            output.write(buffer, 0, length)
        }

        fun contents(): String = output.toString(Charsets.UTF_8.name())
    }

    private companion object {
        const val LOOPBACK = "127.0.0.1"
        const val TOKEN = "token-de-prueba"
    }
}
