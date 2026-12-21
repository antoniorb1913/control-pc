package io.github.antoniorb1913.controlpc.files

import io.github.antoniorb1913.controlpc.AppContract
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.security.cert.CertificateException
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLPeerUnverifiedException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

@Suppress("TooManyFunctions")
internal interface FilesApi : AutoCloseable {
    suspend fun roots(): FileRoots

    suspend fun entries(
        rootId: String,
        path: String = "",
    ): FileListing

    suspend fun metadata(
        rootId: String,
        path: String,
    ): RemoteEntry

    suspend fun deleteEntry(
        rootId: String,
        path: String,
    )

    suspend fun transfers(limit: Int = FILES_HISTORY_DEFAULT_LIMIT): List<RemoteFileTransfer>

    suspend fun deleteTransfer(id: String)

    suspend fun clearTransfers()

    suspend fun createUpload(request: UploadCreate): RemoteFileTransfer

    suspend fun getUpload(uploadId: String): RemoteFileTransfer

    suspend fun uploadChunk(
        uploadId: String,
        start: Long,
        totalBytes: Long,
        data: ByteArray,
    ): RemoteFileTransfer

    suspend fun cancelUpload(uploadId: String)

    suspend fun download(
        rootId: String,
        path: String,
        offset: Long,
        sink: FilesDownloadSink,
    )

    override fun close() = Unit
}

@Suppress("TooManyFunctions")
internal class HttpFilesApi(
    private val client: OkHttpClient,
    private val host: String,
    private val port: Int,
    private val token: String,
) : FilesApi {
    private val json =
        Json {
            ignoreUnknownKeys = true
        }
    private val jsonMediaType = "application/json".toMediaType()
    private val binaryMediaType = "application/octet-stream".toMediaType()

    override suspend fun roots(): FileRoots =
        executeRequest(jsonGet(rootsUrl().build()), JSON_OK) { response ->
            val dto = decode<RootsResponseDto>(response.body.string())
            val roots = dto.roots.map { root -> root.toModel() ?: throw invalidResponse() }

            if (dto.maxUploadBytes <= 0 || dto.maxChunkBytes <= 0) {
                throw invalidResponse()
            }

            FileRoots(roots, dto.maxUploadBytes, dto.maxChunkBytes)
        }

    override suspend fun entries(
        rootId: String,
        path: String,
    ): FileListing {
        require(rootId.isNotBlank()) { "La raíz es obligatoria." }
        val url =
            rootsUrl()
                .addPathSegment(rootId)
                .addPathSegment("entries")
                .optionalPath(path)
                .build()
        return executeRequest(jsonGet(url), JSON_OK) { response ->
            val dto = decode<ListingResponseDto>(response.body.string())
            val entries = dto.entries.map { entry -> entry.toModel() ?: throw invalidResponse() }

            if (dto.rootId.isBlank()) {
                throw invalidResponse()
            }

            FileListing(rootId = dto.rootId, path = dto.path, entries = entries)
        }
    }

    override suspend fun metadata(
        rootId: String,
        path: String,
    ): RemoteEntry {
        require(rootId.isNotBlank()) { "La raíz es obligatoria." }
        val url =
            rootsUrl()
                .addPathSegment(rootId)
                .addPathSegment("metadata")
                .optionalPath(path)
                .build()
        return executeRequest(jsonGet(url), JSON_OK) { response ->
            val dto = decode<MetadataResponseDto>(response.body.string())
            dto.entry.toModel() ?: throw invalidResponse()
        }
    }

    override suspend fun deleteEntry(
        rootId: String,
        path: String,
    ) {
        require(rootId.isNotBlank()) { "La raíz es obligatoria." }
        require(path.isNotBlank()) { "La ruta es obligatoria." }
        val url =
            rootsUrl()
                .addPathSegment(rootId)
                .addPathSegment("entries")
                .addQueryParameter("path", path)
                .build()
        val request =
            Request
                .Builder()
                .url(url)
                .authorized()
                .delete()
                .build()
        executeRequest(request, DELETE_OK) { Unit }
    }

    override suspend fun transfers(limit: Int): List<RemoteFileTransfer> {
        require(limit in 1..FILES_HISTORY_MAX_LIMIT) { "El límite de transferencias no es válido." }
        val url =
            baseUrl()
                .addPathSegments(AppContract.FILES_TRANSFERS_PATH.removePrefix("/"))
                .addQueryParameter("limit", limit.toString())
                .build()
        return executeRequest(jsonGet(url), JSON_OK) { response ->
            val dto = decode<TransfersResponseDto>(response.body.string())
            if (dto.transfers.size > limit) {
                throw invalidResponse()
            }
            dto.transfers.map { transfer -> transfer.toModel() ?: throw invalidResponse() }
        }
    }

    override suspend fun deleteTransfer(id: String) {
        require(id.isNotBlank()) { "La transferencia es obligatoria." }
        val request =
            Request
                .Builder()
                .url(transfersUrl().addPathSegment(id).build())
                .authorized()
                .delete()
                .build()
        executeRequest(request, DELETE_OK) { Unit }
    }

    override suspend fun clearTransfers() {
        val request =
            Request
                .Builder()
                .url(transfersUrl().build())
                .authorized()
                .delete()
                .build()
        executeRequest(request, DELETE_OK) { Unit }
    }

    override suspend fun createUpload(request: UploadCreate): RemoteFileTransfer {
        val body =
            json
                .encodeToString(
                    UploadCreateDto(
                        rootId = request.rootId,
                        path = request.path,
                        sizeBytes = request.sizeBytes,
                        sha256 = request.sha256,
                        overwrite = request.overwrite,
                    ),
                ).toRequestBody(jsonMediaType)
        val httpRequest =
            Request
                .Builder()
                .url(uploadsUrl().build())
                .authorized()
                .header("Accept", "application/json")
                .post(body)
                .build()
        return executeRequest(httpRequest, UPLOAD_CREATE_OK) { response ->
            val dto = decode<TransferDto>(response.body.string())
            dto.toModel() ?: throw invalidResponse()
        }
    }

    override suspend fun getUpload(uploadId: String): RemoteFileTransfer {
        require(uploadId.isNotBlank()) { "La subida es obligatoria." }
        return executeRequest(jsonGet(uploadUrl(uploadId)), JSON_OK) { response ->
            val dto = decode<TransferDto>(response.body.string())
            dto.toModel() ?: throw invalidResponse()
        }
    }

    override suspend fun uploadChunk(
        uploadId: String,
        start: Long,
        totalBytes: Long,
        data: ByteArray,
    ): RemoteFileTransfer {
        require(data.isNotEmpty()) { "El bloque no puede estar vacío." }
        require(start >= 0 && totalBytes > 0) { "El bloque no es válido." }
        require(start + data.size.toLong() <= totalBytes) { "El bloque supera el tamaño de la subida." }
        val end = start + data.size - 1
        require(uploadId.isNotBlank()) { "La subida es obligatoria." }
        val request =
            Request
                .Builder()
                .url(uploadUrl(uploadId))
                .authorized()
                .header("Accept", "application/json")
                .header("Content-Range", "bytes $start-$end/$totalBytes")
                .put(data.toRequestBody(binaryMediaType))
                .build()
        return executeRequest(request, JSON_OK) { response ->
            val dto = decode<TransferDto>(response.body.string())
            dto.toModel() ?: throw invalidResponse()
        }
    }

    override suspend fun cancelUpload(uploadId: String) {
        require(uploadId.isNotBlank()) { "La subida es obligatoria." }
        val request =
            Request
                .Builder()
                .url(uploadUrl(uploadId))
                .authorized()
                .delete()
                .build()
        executeRequest(request, DELETE_OK) { Unit }
    }

    override suspend fun download(
        rootId: String,
        path: String,
        offset: Long,
        sink: FilesDownloadSink,
    ) {
        require(rootId.isNotBlank()) { "La raíz es obligatoria." }
        require(path.isNotBlank()) { "La ruta es obligatoria." }
        require(offset >= 0) { "El desplazamiento no es válido." }
        val url =
            rootsUrl()
                .addPathSegment(rootId)
                .addPathSegment("content")
                .addQueryParameter("path", path)
                .build()
        val requestBuilder =
            Request
                .Builder()
                .url(url)
                .authorized()
                .get()
        if (offset > 0) {
            requestBuilder.header("Range", "bytes=$offset-")
        }

        executeRequest(requestBuilder.build(), DOWNLOAD_OK) { response ->
            val headers = parseDownloadResponse(response, offset)
            try {
                sink.onResponse(headers)
            } catch (exception: IOException) {
                throw FilesApiException(FilesFailure(FilesFailureKind.LocalStorage), exception)
            } catch (exception: SecurityException) {
                throw FilesApiException(FilesFailure(FilesFailureKind.LocalStorage), exception)
            }
            streamDownload(response, sink)
        }
    }

    override fun close() {
        client.dispatcher.executorService.shutdown()
        client.connectionPool.evictAll()
    }

    private fun jsonGet(url: HttpUrl): Request =
        Request
            .Builder()
            .url(url)
            .authorized()
            .header("Accept", "application/json")
            .get()
            .build()

    private fun Request.Builder.authorized(): Request.Builder = header("Authorization", "Bearer $token")

    private fun baseUrl(): HttpUrl.Builder =
        "https://$host:$port"
            .toHttpUrl()
            .newBuilder()

    private fun rootsUrl(): HttpUrl.Builder = baseUrl().addPathSegments(AppContract.FILES_ROOTS_PATH.removePrefix("/"))

    private fun uploadsUrl(): HttpUrl.Builder =
        baseUrl().addPathSegments(AppContract.FILES_UPLOADS_PATH.removePrefix("/"))

    private fun uploadUrl(uploadId: String): HttpUrl = uploadsUrl().addPathSegment(uploadId).build()

    private fun transfersUrl(): HttpUrl.Builder =
        baseUrl().addPathSegments(AppContract.FILES_TRANSFERS_PATH.removePrefix("/"))

    private fun HttpUrl.Builder.optionalPath(path: String): HttpUrl.Builder =
        apply {
            if (path.isNotEmpty()) {
                addQueryParameter("path", path)
            }
        }

    @Suppress("TooGenericExceptionCaught") // El callback de OkHttp nunca debe dejar la continuación sin resolver.
    private suspend fun <T> executeRequest(
        request: Request,
        expectedStatuses: Set<Int>,
        block: (Response) -> T,
    ): T =
        suspendCancellableCoroutine { continuation ->
            val call = client.newCall(request)
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(
                object : Callback {
                    override fun onFailure(
                        call: Call,
                        e: IOException,
                    ) {
                        if (!continuation.isActive) {
                            return
                        }
                        continuation.resumeWithException(
                            FilesApiException(FilesFailure(e.toFailureKind()), e),
                        )
                    }

                    override fun onResponse(
                        call: Call,
                        response: Response,
                    ) {
                        val result =
                            try {
                                response.use { received ->
                                    if (received.code !in expectedStatuses) {
                                        throw failureFromResponse(received)
                                    }
                                    Result.success(block(received))
                                }
                            } catch (exception: FilesApiException) {
                                Result.failure(exception)
                            } catch (exception: IOException) {
                                Result.failure(
                                    FilesApiException(FilesFailure(exception.toFailureKind()), exception),
                                )
                            } catch (exception: RuntimeException) {
                                Result.failure(
                                    FilesApiException(FilesFailure(FilesFailureKind.InvalidResponse), exception),
                                )
                            }

                        if (!continuation.isActive) {
                            return
                        }
                        result.fold(
                            onSuccess = { continuation.resume(it) },
                            onFailure = { continuation.resumeWithException(it) },
                        )
                    }
                },
            )
        }

    private fun failureFromResponse(response: Response): FilesApiException {
        val errorDto =
            try {
                response.body.string().let { body ->
                    if (body.isBlank()) {
                        null
                    } else {
                        json.decodeFromString<FilesErrorDto>(body)
                    }
                }
            } catch (_: SerializationException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }
        return FilesApiException(FilesFailure(response.code.toFailureKind(), errorDto?.error))
    }

    private fun parseDownloadResponse(
        response: Response,
        requestedOffset: Long,
    ): FilesDownloadResponse {
        if (response.code == HTTP_PARTIAL_CONTENT) {
            val range = parseContentRange(response.header("Content-Range"))
            if (requestedOffset <= 0 || range == null || range.start != requestedOffset) {
                throw invalidResponse()
            }
            return FilesDownloadResponse(
                statusCode = HTTP_PARTIAL_CONTENT,
                offset = range.start,
                totalBytes = range.total,
            )
        }

        val totalBytes = response.header("Content-Length")?.toLongOrNull()
        if (totalBytes != null && totalBytes < 0) {
            throw invalidResponse()
        }
        return FilesDownloadResponse(
            statusCode = HTTP_OK,
            offset = 0,
            totalBytes = totalBytes,
        )
    }

    private fun streamDownload(
        response: Response,
        sink: FilesDownloadSink,
    ) {
        val source = response.body.source()
        val buffer = ByteArray(DOWNLOAD_BUFFER_BYTES)
        while (true) {
            val read = source.read(buffer)
            if (read == -1) {
                return
            }
            if (read > 0) {
                try {
                    sink.write(buffer, read)
                } catch (exception: IOException) {
                    throw FilesApiException(FilesFailure(FilesFailureKind.LocalStorage), exception)
                } catch (exception: SecurityException) {
                    throw FilesApiException(FilesFailure(FilesFailureKind.LocalStorage), exception)
                }
            }
        }
    }

    private fun parseContentRange(header: String?): ContentRange? {
        val groups = header?.let { CONTENT_RANGE_REGEX.matchEntire(it.trim()) }?.groupValues
        val start = groups?.getOrNull(1)?.toLongOrNull()
        val end = groups?.getOrNull(2)?.toLongOrNull()
        val total = groups?.getOrNull(3)?.toLongOrNull()
        return if (start != null && end != null && total != null) {
            if (start >= 0 && end >= start && total > end) ContentRange(start, end, total) else null
        } else {
            null
        }
    }

    private inline fun <reified T> decode(body: String): T =
        try {
            json.decodeFromString<T>(body)
        } catch (_: SerializationException) {
            throw invalidResponse()
        } catch (_: IllegalArgumentException) {
            throw invalidResponse()
        }

    private fun invalidResponse(): FilesApiException = FilesApiException(FilesFailure(FilesFailureKind.InvalidResponse))

    private companion object {
        const val HTTP_OK = 200
        const val HTTP_CREATED = 201
        const val HTTP_NO_CONTENT = 204
        const val HTTP_PARTIAL_CONTENT = 206
        const val DOWNLOAD_BUFFER_BYTES = 64 * 1024
        val JSON_OK = setOf(HTTP_OK)
        val DELETE_OK = setOf(HTTP_NO_CONTENT)
        val UPLOAD_CREATE_OK = setOf(HTTP_CREATED)
        val DOWNLOAD_OK = setOf(HTTP_OK, HTTP_PARTIAL_CONTENT)
        val CONTENT_RANGE_REGEX = Regex("""bytes (\d+)-(\d+)/(\d+)""")
    }
}

private data class ContentRange(
    val start: Long,
    val end: Long,
    val total: Long,
)

private fun Int.toFailureKind(): FilesFailureKind =
    when (this) {
        HTTP_BAD_REQUEST -> FilesFailureKind.InvalidRequest
        HTTP_UNAUTHORIZED -> FilesFailureKind.Unauthorized
        HTTP_FORBIDDEN -> FilesFailureKind.Forbidden
        HTTP_NOT_FOUND -> FilesFailureKind.NotFound
        HTTP_CONFLICT -> FilesFailureKind.Conflict
        HTTP_GONE -> FilesFailureKind.Gone
        HTTP_PAYLOAD_TOO_LARGE -> FilesFailureKind.TooLarge
        HTTP_RANGE_NOT_SATISFIABLE -> FilesFailureKind.RangeNotSatisfiable
        HTTP_UNPROCESSABLE_ENTITY -> FilesFailureKind.HashMismatch
        HTTP_SERVICE_UNAVAILABLE -> FilesFailureKind.Unavailable
        HTTP_INSUFFICIENT_STORAGE -> FilesFailureKind.InsufficientSpace
        in SERVER_ERROR_MIN..SERVER_ERROR_MAX -> FilesFailureKind.Server
        else -> FilesFailureKind.InvalidResponse
    }

private const val HTTP_BAD_REQUEST = 400
private const val HTTP_UNAUTHORIZED = 401
private const val HTTP_FORBIDDEN = 403
private const val HTTP_NOT_FOUND = 404
private const val HTTP_CONFLICT = 409
private const val HTTP_GONE = 410
private const val HTTP_PAYLOAD_TOO_LARGE = 413
private const val HTTP_RANGE_NOT_SATISFIABLE = 416
private const val HTTP_UNPROCESSABLE_ENTITY = 422
private const val SERVER_ERROR_MIN = 500
private const val SERVER_ERROR_MAX = 599
private const val HTTP_SERVICE_UNAVAILABLE = 503
private const val HTTP_INSUFFICIENT_STORAGE = 507

private fun IOException.toFailureKind(): FilesFailureKind =
    if (isFileTlsFailure()) {
        FilesFailureKind.SecureConnection
    } else {
        FilesFailureKind.Network
    }

private fun IOException.isFileTlsFailure(): Boolean =
    generateSequence<Throwable>(this) { it.cause }.any {
        it is SSLHandshakeException ||
            it is SSLPeerUnverifiedException ||
            it is CertificateException
    }

private fun parseTimestamp(raw: String): Long =
    try {
        OffsetDateTime.parse(raw).toInstant().toEpochMilli()
    } catch (_: DateTimeParseException) {
        throw FilesApiException(FilesFailure(FilesFailureKind.InvalidResponse))
    }

private fun parseOptionalTimestamp(raw: String?): Long? = raw?.let(::parseTimestamp)

private fun RootDto.toModel(): FileRoot? =
    if (id.isBlank() || name.isBlank() || path.isBlank()) {
        null
    } else {
        FileRoot(id = id, name = name, path = path)
    }

@Suppress("ReturnCount")
private fun EntryDto.toModel(): RemoteEntry? {
    if (name.isBlank() || path.isBlank()) {
        return null
    }
    val entryKind =
        when (kind) {
            "file" -> RemoteEntryKind.File
            "directory" -> RemoteEntryKind.Directory
            else -> return null
        }
    val size = if (entryKind == RemoteEntryKind.File) sizeBytes?.takeIf { it >= 0 } else null
    if (entryKind == RemoteEntryKind.File && size == null) {
        return null
    }
    val created = parseTimestamp(createdAtUtc)
    val modified = parseTimestamp(modifiedAtUtc)
    return RemoteEntry(
        name = name,
        path = path,
        kind = entryKind,
        sizeBytes = size,
        createdAtUtcMillis = created,
        modifiedAtUtcMillis = modified,
    )
}

@Suppress("ReturnCount")
private fun TransferDto.toModel(): RemoteFileTransfer? {
    if (id.isBlank() || rootId.isBlank()) {
        return null
    }
    if (path.isBlank() || name.isBlank()) {
        return null
    }
    val direction = toDirection() ?: return null
    val transferStatus = toStatus() ?: return null
    if (totalBytes < 0 || transferredBytes < 0 || transferredBytes > totalBytes) {
        return null
    }
    val created = parseTimestamp(createdAtUtc)
    val updated = parseTimestamp(updatedAtUtc)
    val completed = parseOptionalTimestamp(completedAtUtc)
    return RemoteFileTransfer(
        id = id,
        rootId = rootId,
        path = path,
        name = name,
        direction = direction,
        status = transferStatus,
        totalBytes = totalBytes,
        transferredBytes = transferredBytes,
        sha256 = sha256,
        errorCode = error,
        createdAtUtcMillis = created,
        updatedAtUtcMillis = updated,
        completedAtUtcMillis = completed,
    )
}

private fun TransferDto.toDirection(): FileTransferDirection? =
    when (direction) {
        "download" -> FileTransferDirection.Download
        "upload" -> FileTransferDirection.Upload
        else -> null
    }

private fun TransferDto.toStatus(): FileTransferStatus? =
    when (status) {
        "in_progress" -> FileTransferStatus.InProgress
        "completed" -> FileTransferStatus.Completed
        "failed" -> FileTransferStatus.Failed
        "cancelled" -> FileTransferStatus.Cancelled
        else -> null
    }

@Serializable
private data class FilesErrorDto(
    val error: String? = null,
    val message: String? = null,
)

@Serializable
private data class RootsResponseDto(
    val roots: List<RootDto>,
    val maxUploadBytes: Long,
    val maxChunkBytes: Int,
)

@Serializable
private data class RootDto(
    val id: String,
    val name: String,
    val path: String,
)

@Serializable
private data class ListingResponseDto(
    val rootId: String,
    val path: String,
    val entries: List<EntryDto>,
)

@Serializable
private data class MetadataResponseDto(
    val rootId: String,
    val entry: EntryDto,
)

@Serializable
private data class EntryDto(
    val name: String,
    val path: String,
    val kind: String,
    val sizeBytes: Long? = null,
    val createdAtUtc: String,
    val modifiedAtUtc: String,
)

@Serializable
private data class TransfersResponseDto(
    val transfers: List<TransferDto>,
)

@Serializable
private data class TransferDto(
    val id: String,
    val rootId: String,
    val path: String,
    val name: String,
    val direction: String,
    val status: String,
    val totalBytes: Long,
    val transferredBytes: Long,
    val sha256: String? = null,
    val error: String? = null,
    val createdAtUtc: String,
    val updatedAtUtc: String,
    val completedAtUtc: String? = null,
)

@Serializable
private data class UploadCreateDto(
    val rootId: String,
    val path: String,
    val sizeBytes: Long,
    val sha256: String,
    val overwrite: Boolean,
)
