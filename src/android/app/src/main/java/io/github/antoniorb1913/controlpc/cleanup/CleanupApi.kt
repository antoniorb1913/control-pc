@file:Suppress("TooGenericExceptionCaught", "TooManyFunctions")

package io.github.antoniorb1913.controlpc.cleanup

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

internal interface CleanupApi : AutoCloseable {
    suspend fun preview(): CleanupPreview

    suspend fun execute(
        confirmationToken: String,
        categoryIds: List<String>,
    ): CleanupExecutionResult

    override fun close() = Unit
}

internal class HttpCleanupApi(
    private val client: OkHttpClient,
    private val host: String,
    private val port: Int,
    private val token: String,
) : CleanupApi {
    private val json =
        Json {
            ignoreUnknownKeys = true
        }
    private val jsonMediaType = "application/json".toMediaType()

    override suspend fun preview(): CleanupPreview =
        executeRequest(jsonGet(previewUrl().build()), JSON_OK) { response ->
            val dto = decode<CleanupPreviewDto>(response.body.string())
            dto.toModel()
        }

    override suspend fun execute(
        confirmationToken: String,
        categoryIds: List<String>,
    ): CleanupExecutionResult {
        require(confirmationToken.isNotBlank()) { "La confirmación es obligatoria." }
        require(categoryIds.isNotEmpty()) { "Selecciona al menos una categoría." }
        require(categoryIds.all { id -> id.isNotBlank() }) { "Las categorías no son válidas." }
        require(categoryIds.distinct().size == categoryIds.size) { "No se puede repetir una categoría." }

        val body =
            json
                .encodeToString(
                    CleanupExecuteRequestDto(
                        confirmationToken = confirmationToken,
                        categories = categoryIds,
                    ),
                ).toRequestBody(jsonMediaType)
        val request =
            Request
                .Builder()
                .url(executeUrl().build())
                .authorized()
                .header("Accept", "application/json")
                .post(body)
                .build()

        return executeRequest(request, JSON_OK) { response ->
            val dto = decode<CleanupExecutionDto>(response.body.string())
            val result = dto.toModel()
            val requested = categoryIds.toSet()
            val returned = result.categories.map { category -> category.id }

            if (returned.distinct().size != returned.size || returned.toSet() != requested) {
                throw invalidResponse()
            }

            result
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

    private fun previewUrl(): HttpUrl.Builder =
        baseUrl().addPathSegments(AppContract.CLEANUP_PREVIEW_PATH.removePrefix("/"))

    private fun executeUrl(): HttpUrl.Builder =
        baseUrl().addPathSegments(AppContract.CLEANUP_EXECUTE_PATH.removePrefix("/"))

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
                            CleanupApiException(CleanupFailure(e.toFailureKind()), e),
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
                            } catch (exception: CleanupApiException) {
                                Result.failure(exception)
                            } catch (exception: IOException) {
                                Result.failure(
                                    CleanupApiException(CleanupFailure(exception.toFailureKind()), exception),
                                )
                            } catch (exception: RuntimeException) {
                                Result.failure(
                                    CleanupApiException(
                                        CleanupFailure(CleanupFailureKind.InvalidResponse),
                                        exception,
                                    ),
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

    private fun failureFromResponse(response: Response): CleanupApiException {
        val errorDto =
            try {
                response.body.string().let { body ->
                    if (body.isBlank()) {
                        null
                    } else {
                        json.decodeFromString<CleanupErrorDto>(body)
                    }
                }
            } catch (_: SerializationException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }

        val code = errorDto?.error
        val kind =
            when (response.code) {
                HTTP_BAD_REQUEST -> CleanupFailureKind.InvalidRequest
                HTTP_UNAUTHORIZED -> CleanupFailureKind.Unauthorized
                HTTP_FORBIDDEN -> CleanupFailureKind.PermissionRequired
                HTTP_NOT_FOUND -> CleanupFailureKind.Unavailable
                HTTP_CONFLICT -> confirmationFailure(code)
                HTTP_SERVICE_UNAVAILABLE -> CleanupFailureKind.Unavailable
                in SERVER_ERROR_MIN..SERVER_ERROR_MAX -> CleanupFailureKind.Server
                else -> CleanupFailureKind.InvalidResponse
            }
        return CleanupApiException(CleanupFailure(kind, code))
    }

    private fun confirmationFailure(code: String?): CleanupFailureKind =
        when (code) {
            CLEANUP_CONFIRMATION_INVALID -> CleanupFailureKind.PreviewExpired
            CLEANUP_CATEGORY_UNAVAILABLE -> CleanupFailureKind.CategoryUnavailable
            else -> CleanupFailureKind.Conflict
        }

    private inline fun <reified T> decode(body: String): T =
        try {
            json.decodeFromString<T>(body)
        } catch (_: SerializationException) {
            throw invalidResponse()
        } catch (_: IllegalArgumentException) {
            throw invalidResponse()
        }

    private fun invalidResponse(): CleanupApiException =
        CleanupApiException(CleanupFailure(CleanupFailureKind.InvalidResponse))

    private companion object {
        const val HTTP_OK = 200
        const val HTTP_BAD_REQUEST = 400
        const val HTTP_UNAUTHORIZED = 401
        const val HTTP_FORBIDDEN = 403
        const val HTTP_NOT_FOUND = 404
        const val HTTP_CONFLICT = 409
        const val HTTP_SERVICE_UNAVAILABLE = 503
        const val SERVER_ERROR_MIN = 500
        const val SERVER_ERROR_MAX = 599
        const val CLEANUP_CONFIRMATION_INVALID = "cleanup_confirmation_invalid"
        const val CLEANUP_CATEGORY_UNAVAILABLE = "cleanup_category_unavailable"
        val JSON_OK = setOf(HTTP_OK)
    }
}

private fun IOException.toFailureKind(): CleanupFailureKind =
    if (isCleanupTlsFailure()) {
        CleanupFailureKind.SecureConnection
    } else {
        CleanupFailureKind.Network
    }

private fun IOException.isCleanupTlsFailure(): Boolean =
    generateSequence<Throwable>(this) { it.cause }.any {
        it is SSLHandshakeException ||
            it is SSLPeerUnverifiedException ||
            it is CertificateException
    }

private fun parseCleanupTimestamp(raw: String): Long =
    try {
        OffsetDateTime.parse(raw).toInstant().toEpochMilli()
    } catch (_: DateTimeParseException) {
        throw CleanupApiException(CleanupFailure(CleanupFailureKind.InvalidResponse))
    }

private fun CleanupPreviewDto.toModel(): CleanupPreview {
    if (confirmationToken.isBlank() || categories.isEmpty()) {
        throw invalidCleanupResponse()
    }
    val parsedCategories = categories.map { category -> category.toModel() }
    if (parsedCategories.map { category -> category.id }.distinct().size != parsedCategories.size) {
        throw invalidCleanupResponse()
    }
    return CleanupPreview(
        confirmationToken = confirmationToken,
        expiresAtUtcMillis = parseCleanupTimestamp(expiresAtUtc),
        categories = parsedCategories,
    )
}

private fun CleanupCategoryDto.toModel(): CleanupCategory {
    if (id.isBlank() || name.isBlank()) {
        throw invalidCleanupResponse()
    }
    if (files < 0 || bytes < 0) {
        throw invalidCleanupResponse()
    }
    return CleanupCategory(
        id = id,
        name = name,
        available = available,
        files = files,
        bytes = bytes,
        unavailableReason = unavailableReason?.takeIf { reason -> reason.isNotBlank() },
    )
}

private fun CleanupExecutionDto.toModel(): CleanupExecutionResult {
    if (categories.isEmpty()) {
        throw invalidCleanupResponse()
    }
    val parsedCategories = categories.map { category -> category.toModel() }
    return CleanupExecutionResult(
        completedAtUtcMillis = parseCleanupTimestamp(completedAtUtc),
        categories = parsedCategories,
    )
}

private fun CleanupOutcomeDto.toModel(): CleanupCategoryOutcome {
    if (id.isBlank() || name.isBlank()) {
        throw invalidCleanupResponse()
    }
    if (hasInvalidCounts()) {
        throw invalidCleanupResponse()
    }
    return CleanupCategoryOutcome(
        id = id,
        name = name,
        success = success,
        deletedFiles = deletedFiles,
        deletedBytes = deletedBytes,
        skippedFiles = skippedFiles,
        skippedBytes = skippedBytes,
        message = message?.takeIf { value -> value.isNotBlank() },
    )
}

private fun CleanupOutcomeDto.hasInvalidCounts(): Boolean {
    if (deletedFiles < 0 || deletedBytes < 0) {
        return true
    }
    return skippedFiles < 0 || skippedBytes < 0
}

private fun invalidCleanupResponse(): CleanupApiException =
    CleanupApiException(CleanupFailure(CleanupFailureKind.InvalidResponse))

@Serializable
private data class CleanupErrorDto(
    val error: String? = null,
)

@Serializable
private data class CleanupPreviewDto(
    val confirmationToken: String,
    val expiresAtUtc: String,
    val categories: List<CleanupCategoryDto>,
)

@Serializable
private data class CleanupCategoryDto(
    val id: String,
    val name: String,
    val available: Boolean,
    val files: Long,
    val bytes: Long,
    val unavailableReason: String? = null,
)

@Serializable
private data class CleanupExecuteRequestDto(
    val confirmationToken: String,
    val categories: List<String>,
)

@Serializable
private data class CleanupExecutionDto(
    val completedAtUtc: String,
    val categories: List<CleanupOutcomeDto>,
)

@Serializable
private data class CleanupOutcomeDto(
    val id: String,
    val name: String,
    val success: Boolean,
    val deletedFiles: Long,
    val deletedBytes: Long,
    val skippedFiles: Long,
    val skippedBytes: Long,
    val message: String? = null,
)
