package io.github.antoniorb1913.controlpc.history

import io.github.antoniorb1913.controlpc.AppContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.security.cert.CertificateException
import java.time.Instant
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLPeerUnverifiedException

internal interface HistoryApi : AutoCloseable {
    suspend fun fetch(query: HistoryQuery): HistoryResponse

    override fun close() = Unit
}

@Suppress("TooManyFunctions")
internal class HttpHistoryApi(
    private val client: OkHttpClient,
    private val host: String,
    private val port: Int,
    private val token: String,
) : HistoryApi {
    private val json =
        Json {
            ignoreUnknownKeys = true
        }

    override suspend fun fetch(query: HistoryQuery): HistoryResponse =
        withContext(Dispatchers.IO) {
            require(query.sensorIds.isNotEmpty()) { "La consulta debe incluir alguna serie." }
            require(query.sensorIds.size <= MAX_SERIES_PER_REQUEST) {
                "La consulta supera el máximo de series por petición."
            }
            val request = buildRequest(query)

            try {
                client.newCall(request).execute().use { response ->
                    handleResponse(response, query)
                }
            } catch (exception: IOException) {
                throw HistoryApiException(exception.historyFailureKind(), exception)
            }
        }

    override fun close() {
        client.dispatcher.executorService.shutdown()
        client.connectionPool.evictAll()
    }

    private fun buildRequest(query: HistoryQuery): Request {
        val url =
            "https://$host:$port"
                .toHttpUrl()
                .newBuilder()
                .addPathSegments(AppContract.HISTORY_PATH.removePrefix("/"))
                .addQueryParameter("fromUtc", formatUtc(query.fromUtcMillis))
                .addQueryParameter("toUtc", formatUtc(query.toUtcMillis))
                .addQueryParameter("resolutionSeconds", query.resolutionSeconds.toString())
                .apply {
                    query.sensorIds.forEach { sensorId -> addQueryParameter("seriesId", sensorId) }
                }.build()

        return Request
            .Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/json")
            .get()
            .build()
    }

    private fun handleResponse(
        response: Response,
        query: HistoryQuery,
    ): HistoryResponse {
        if (response.code == HTTP_OK_STATUS) {
            return parseResponse(response.body.string(), query)
        }

        throw HistoryApiException(response.code.toFailureKind())
    }

    private fun parseResponse(
        body: String,
        query: HistoryQuery,
    ): HistoryResponse = buildResponse(body, query) ?: throw invalidResponse()

    private fun buildResponse(
        body: String,
        query: HistoryQuery,
    ): HistoryResponse? {
        val dto = decodeResponse(body) ?: return null
        val header = parseHeader(dto, query)
        val series = header?.let { parsedHeader -> parseSeries(dto.series, query.sensorIds.toSet(), parsedHeader) }
        return if (header != null && series != null) {
            HistoryResponse(
                fromUtcMillis = header.fromUtcMillis,
                toUtcMillis = header.toUtcMillis,
                resolutionSeconds = header.resolutionSeconds,
                series = series,
            )
        } else {
            null
        }
    }

    private fun parseHeader(
        dto: HistoryResponseDto,
        query: HistoryQuery,
    ): HistoryHeader? {
        val fromUtcMillis = parseUtc(dto.fromUtc)
        val toUtcMillis = parseUtc(dto.toUtc)

        if (fromUtcMillis == null || toUtcMillis == null) {
            return null
        }

        val matches =
            fromUtcMillis == query.fromUtcMillis &&
                toUtcMillis == query.toUtcMillis &&
                dto.resolutionSeconds == query.resolutionSeconds
        val validRange = fromUtcMillis < toUtcMillis
        val validResolution = isValidResolution(dto.resolutionSeconds)
        return if (matches && validRange && validResolution) {
            HistoryHeader(fromUtcMillis, toUtcMillis, dto.resolutionSeconds)
        } else {
            null
        }
    }

    private fun parseSeries(
        dtos: List<HistorySeriesDto>,
        requestedIds: Set<String>,
        header: HistoryHeader,
    ): Map<String, List<HistoryPoint>>? {
        val ids = dtos.map { series -> series.id }
        val uniqueIds = ids.toSet()
        val points = dtos.map { series -> parsePoints(series.points, header) }
        val validIds = ids.size == uniqueIds.size && uniqueIds == requestedIds
        val validPoints = points.all { seriesPoints -> seriesPoints != null }
        val validSizes = dtos.all { series -> series.points.size <= MAX_POINTS_PER_SERIES }

        return if (validIds && validPoints && validSizes) {
            ids.zip(points).associate { (id, seriesPoints) -> id to seriesPoints.orEmpty() }
        } else {
            null
        }
    }

    private fun parsePoints(
        dtos: List<HistoryPointDto>,
        header: HistoryHeader,
    ): List<HistoryPoint>? {
        var previousStart = Long.MIN_VALUE
        val points = mutableListOf<HistoryPoint>()

        dtos.forEach { dto ->
            val point = parsePoint(dto, header, previousStart) ?: return null
            previousStart = point.startUtcMillis
            points.add(point)
        }
        return points
    }

    private fun parsePoint(
        dto: HistoryPointDto,
        header: HistoryHeader,
        previousStart: Long,
    ): HistoryPoint? {
        val startUtcMillis = parseUtc(dto.startUtc)
        return if (startUtcMillis != null && isValidPoint(dto, startUtcMillis, previousStart, header)) {
            HistoryPoint(
                startUtcMillis = startUtcMillis,
                minimum = dto.minimum,
                maximum = dto.maximum,
                average = dto.average,
                sampleCount = dto.sampleCount,
            )
        } else {
            null
        }
    }

    private fun isValidPoint(
        dto: HistoryPointDto,
        startUtcMillis: Long,
        previousStart: Long,
        header: HistoryHeader,
    ): Boolean {
        val resolutionMillis = header.resolutionSeconds * MILLIS_PER_SECOND
        val withinWindow =
            startUtcMillis >= header.fromUtcMillis && startUtcMillis < header.toUtcMillis
        val ordered = startUtcMillis > previousStart
        val aligned = startUtcMillis % resolutionMillis == 0L
        val validTime = withinWindow && ordered
        val validScale = aligned && hasValidPointValues(dto)
        return validTime && validScale
    }

    private fun hasValidPointValues(dto: HistoryPointDto): Boolean {
        val validCount = dto.sampleCount > 0
        val validNumbers =
            dto.minimum.isFinite() &&
                dto.maximum.isFinite() &&
                dto.average.isFinite()
        val validRange = dto.minimum <= dto.maximum
        return validCount && validNumbers && validRange
    }

    private fun isValidResolution(resolutionSeconds: Int): Boolean {
        val inRange = resolutionSeconds in MIN_RESOLUTION_SECONDS..MAX_RESOLUTION_SECONDS
        return inRange && resolutionSeconds % MINUTES_SECONDS == 0
    }

    private fun decodeResponse(body: String): HistoryResponseDto? =
        try {
            json.decodeFromString<HistoryResponseDto>(body)
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }

    private fun invalidResponse(): HistoryApiException = HistoryApiException(HistoryFailureKind.InvalidResponse)

    private companion object {
        const val MINUTES_SECONDS = 60
        const val MIN_RESOLUTION_SECONDS = 60
        const val MAX_RESOLUTION_SECONDS = 86_400
        const val MILLIS_PER_SECOND = 1_000L
        const val MAX_SERIES_PER_REQUEST = 16
        const val MAX_POINTS_PER_SERIES = 1_440
    }
}

@Serializable
private data class HistoryResponseDto(
    val fromUtc: String,
    val toUtc: String,
    val resolutionSeconds: Int,
    val series: List<HistorySeriesDto>,
)

@Serializable
private data class HistorySeriesDto(
    val id: String,
    val points: List<HistoryPointDto>,
)

@Serializable
private data class HistoryPointDto(
    val startUtc: String,
    val minimum: Double,
    val maximum: Double,
    val average: Double,
    val sampleCount: Int,
)

private data class HistoryHeader(
    val fromUtcMillis: Long,
    val toUtcMillis: Long,
    val resolutionSeconds: Int,
)

private fun formatUtc(timestampMillis: Long): String = Instant.ofEpochMilli(timestampMillis).toString()

private fun parseUtc(raw: String): Long? =
    try {
        OffsetDateTime.parse(raw).toInstant().toEpochMilli()
    } catch (_: DateTimeParseException) {
        null
    }

private fun Int.toFailureKind(): HistoryFailureKind =
    when (this) {
        HTTP_BAD_REQUEST_STATUS -> HistoryFailureKind.InvalidRequest
        HTTP_UNAUTHORIZED_STATUS -> HistoryFailureKind.Unauthorized
        HTTP_FORBIDDEN_STATUS -> HistoryFailureKind.Forbidden
        HTTP_NOT_FOUND_STATUS -> HistoryFailureKind.NotFound
        HTTP_UNAVAILABLE_STATUS -> HistoryFailureKind.Unavailable
        in HTTP_SERVER_ERROR_MIN..HTTP_SERVER_ERROR_MAX -> HistoryFailureKind.Server
        else -> HistoryFailureKind.InvalidResponse
    }

private fun IOException.historyFailureKind(): HistoryFailureKind =
    if (isTlsFailure()) {
        HistoryFailureKind.SecureConnection
    } else {
        HistoryFailureKind.Network
    }

private fun IOException.isTlsFailure(): Boolean =
    generateSequence<Throwable>(this) { it.cause }.any {
        it is SSLHandshakeException ||
            it is SSLPeerUnverifiedException ||
            it is CertificateException
    }

private const val HTTP_OK_STATUS = 200
private const val HTTP_BAD_REQUEST_STATUS = 400
private const val HTTP_UNAUTHORIZED_STATUS = 401
private const val HTTP_FORBIDDEN_STATUS = 403
private const val HTTP_NOT_FOUND_STATUS = 404
private const val HTTP_UNAVAILABLE_STATUS = 503
private const val HTTP_SERVER_ERROR_MIN = 500
private const val HTTP_SERVER_ERROR_MAX = 599
