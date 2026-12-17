package io.github.antoniorb1913.controlpc.alerts

import io.github.antoniorb1913.controlpc.AppContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.security.cert.CertificateException
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLPeerUnverifiedException

internal const val ALERT_EVENTS_MAX_PAGE_SIZE = 100

internal enum class AlertEventsFailureKind {
    Network,
    SecureConnection,
    Unauthorized,
    Forbidden,
    InvalidResponse,
    Unavailable,
    Server,
}

internal class AlertEventsApiException(
    val kind: AlertEventsFailureKind,
    cause: Throwable? = null,
) : Exception(cause)

internal interface AlertEventsApi : AutoCloseable {
    suspend fun fetch(
        afterId: Long,
        limit: Int,
    ): AlertEventPage

    override fun close() = Unit
}

@Suppress("TooManyFunctions")
internal class HttpAlertEventsApi(
    private val client: OkHttpClient,
    private val host: String,
    private val port: Int,
    private val token: String,
) : AlertEventsApi {
    private val json =
        Json {
            ignoreUnknownKeys = true
        }

    override suspend fun fetch(
        afterId: Long,
        limit: Int,
    ): AlertEventPage =
        withContext(Dispatchers.IO) {
            require(afterId >= 0) { "El cursor de alertas no puede ser negativo." }
            require(limit in 1..ALERT_EVENTS_MAX_PAGE_SIZE) { "El límite de alertas no es válido." }
            val request = buildRequest(afterId, limit)

            try {
                execute(request, afterId, limit)
            } catch (exception: IOException) {
                throw AlertEventsApiException(exception.alertFailureKind(), exception)
            }
        }

    override fun close() {
        client.dispatcher.executorService.shutdown()
        client.connectionPool.evictAll()
    }

    private fun buildRequest(
        afterId: Long,
        limit: Int,
    ): Request {
        val url =
            "https://$host:$port"
                .toHttpUrl()
                .newBuilder()
                .addPathSegments(AppContract.ALERT_EVENTS_PATH.removePrefix("/"))
                .addQueryParameter("afterId", afterId.toString())
                .addQueryParameter("limit", limit.toString())
                .build()

        return Request
            .Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/json")
            .get()
            .build()
    }

    private fun execute(
        request: Request,
        afterId: Long,
        limit: Int,
    ): AlertEventPage =
        client.newCall(request).execute().use { response ->
            if (response.code != HTTP_OK_STATUS) {
                throw AlertEventsApiException(response.code.toFailureKind())
            }

            return parsePage(response.body.string(), afterId, limit) ?: throw invalidResponse()
        }

    private fun parsePage(
        body: String,
        afterId: Long,
        limit: Int,
    ): AlertEventPage? {
        val dto =
            decodePage(body)
                ?.takeIf { page -> page.latestEventId >= 0 && page.events.size <= limit }
                ?: return null
        val events = parseEvents(dto.events, afterId, dto.latestEventId)

        return if (events != null) AlertEventPage(events, dto.latestEventId) else null
    }

    private fun parseEvents(
        eventDtos: List<AlertEventDto>,
        afterId: Long,
        latestEventId: Long,
    ): List<AlertEvent>? {
        val events = ArrayList<AlertEvent>(eventDtos.size)
        var previousId = afterId

        for (eventDto in eventDtos) {
            val event = parseEvent(eventDto, previousId, latestEventId) ?: return null
            events.add(event)
            previousId = event.id
        }

        return events
    }

    @Suppress("ReturnCount")
    private fun parseEvent(
        dto: AlertEventDto,
        previousId: Long,
        latestEventId: Long,
    ): AlertEvent? {
        val idValid = dto.id > previousId && dto.id <= latestEventId
        val textValid = dto.ruleId.isNotBlank() && dto.ruleName.isNotBlank() && dto.sensorId.isNotBlank()
        val numbersValid = dto.threshold.isFinite() && dto.value.isFinite()

        if (!idValid || !textValid || !numbersValid) {
            return null
        }

        val kind = parseEventKind(dto.kind)
        val comparison = parseComparison(dto.comparison)
        val occurredAtUtcMillis = parseUtc(dto.occurredAtUtc)

        if (kind == null || comparison == null || occurredAtUtcMillis == null) {
            return null
        }

        return AlertEvent(
            id = dto.id,
            ruleId = dto.ruleId,
            ruleName = dto.ruleName,
            sensorId = dto.sensorId,
            kind = kind,
            comparison = comparison,
            threshold = dto.threshold,
            value = dto.value,
            occurredAtUtcMillis = occurredAtUtcMillis,
            quietHours = dto.quietHours,
        )
    }

    private fun decodePage(body: String): AlertEventsResponseDto? =
        try {
            json.decodeFromString<AlertEventsResponseDto>(body)
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }

    private fun invalidResponse(): AlertEventsApiException =
        AlertEventsApiException(AlertEventsFailureKind.InvalidResponse)

    private fun parseEventKind(value: String): AlertEventKind? =
        when (value) {
            "raised" -> AlertEventKind.Raised
            "cleared" -> AlertEventKind.Cleared
            else -> null
        }

    private fun parseComparison(value: String): AlertComparison? =
        when (value) {
            "above" -> AlertComparison.Above
            "below" -> AlertComparison.Below
            else -> null
        }

    private companion object {
        const val HTTP_OK_STATUS = 200
    }
}

@Serializable
private data class AlertEventsResponseDto(
    val events: List<AlertEventDto> = emptyList(),
    val latestEventId: Long,
)

@Serializable
private data class AlertEventDto(
    val id: Long,
    val ruleId: String,
    val ruleName: String,
    val sensorId: String,
    val kind: String,
    val comparison: String,
    val threshold: Double,
    val value: Double,
    val occurredAtUtc: String,
    val quietHours: Boolean,
)

private fun parseUtc(raw: String): Long? =
    try {
        OffsetDateTime.parse(raw).toInstant().toEpochMilli()
    } catch (_: DateTimeParseException) {
        null
    }

private fun Int.toFailureKind(): AlertEventsFailureKind =
    when (this) {
        HTTP_UNAUTHORIZED_STATUS -> AlertEventsFailureKind.Unauthorized
        HTTP_FORBIDDEN_STATUS -> AlertEventsFailureKind.Forbidden
        HTTP_UNAVAILABLE_STATUS -> AlertEventsFailureKind.Unavailable
        in HTTP_SERVER_ERROR_MIN..HTTP_SERVER_ERROR_MAX -> AlertEventsFailureKind.Server
        else -> AlertEventsFailureKind.InvalidResponse
    }

private fun IOException.alertFailureKind(): AlertEventsFailureKind =
    if (isAlertTlsFailure()) {
        AlertEventsFailureKind.SecureConnection
    } else {
        AlertEventsFailureKind.Network
    }

private fun IOException.isAlertTlsFailure(): Boolean =
    generateSequence<Throwable>(this) { it.cause }.any {
        it is SSLHandshakeException ||
            it is SSLPeerUnverifiedException ||
            it is CertificateException
    }

private const val HTTP_UNAUTHORIZED_STATUS = 401
private const val HTTP_FORBIDDEN_STATUS = 403
private const val HTTP_UNAVAILABLE_STATUS = 503
private const val HTTP_SERVER_ERROR_MIN = 500
private const val HTTP_SERVER_ERROR_MAX = 599
