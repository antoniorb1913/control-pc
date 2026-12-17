package io.github.antoniorb1913.controlpc.history

internal enum class HistoryRange(
    val cacheKey: String,
    val durationMillis: Long,
    val resolutionSeconds: Int,
) {
    OneHour("1h", HOUR_MILLIS, ONE_HOUR_RESOLUTION_SECONDS),
    SixHours("6h", SIX_HOURS_MILLIS, SIX_HOURS_RESOLUTION_SECONDS),
    TwentyFourHours("24h", DAY_MILLIS, DAY_RESOLUTION_SECONDS),
    SevenDays("7d", SEVEN_DAYS_MILLIS, SEVEN_DAYS_RESOLUTION_SECONDS),
}

internal data class HistoryPoint(
    val startUtcMillis: Long,
    val minimum: Double,
    val maximum: Double,
    val average: Double,
    val sampleCount: Int,
)

internal data class HistorySeries(
    val sensorId: String,
    val fromUtcMillis: Long,
    val toUtcMillis: Long,
    val resolutionSeconds: Int,
    val fetchedAtMillis: Long,
    val points: List<HistoryPoint>,
)

internal data class HistoryQuery(
    val fromUtcMillis: Long,
    val toUtcMillis: Long,
    val resolutionSeconds: Int,
    val sensorIds: List<String>,
)

internal data class HistoryResponse(
    val fromUtcMillis: Long,
    val toUtcMillis: Long,
    val resolutionSeconds: Int,
    val series: Map<String, List<HistoryPoint>>,
)

internal enum class HistoryFailureKind {
    MissingPairing,
    Network,
    SecureConnection,
    Unauthorized,
    Forbidden,
    InvalidRequest,
    NotFound,
    Unavailable,
    Server,
    InvalidResponse,
}

internal class HistoryApiException(
    val kind: HistoryFailureKind,
    cause: Throwable? = null,
) : Exception(cause)

internal data class HistoryRefreshResult(
    val series: Map<String, HistorySeries>,
    val cacheSaved: Boolean,
)

private const val SECOND_MILLIS = 1_000L
private const val MINUTE_MILLIS = 60L * SECOND_MILLIS
private const val HOUR_MILLIS = 60L * MINUTE_MILLIS
private const val SIX_HOURS_MILLIS = 6L * HOUR_MILLIS
private const val DAY_MILLIS = 24L * HOUR_MILLIS
private const val SEVEN_DAYS_MILLIS = 7L * DAY_MILLIS
private const val ONE_HOUR_RESOLUTION_SECONDS = 60
private const val SIX_HOURS_RESOLUTION_SECONDS = 300
private const val DAY_RESOLUTION_SECONDS = 900
private const val SEVEN_DAYS_RESOLUTION_SECONDS = 3_600
