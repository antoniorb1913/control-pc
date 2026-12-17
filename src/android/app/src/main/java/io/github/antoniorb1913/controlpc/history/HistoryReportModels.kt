package io.github.antoniorb1913.controlpc.history

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

internal const val HISTORY_REPORT_MAX_SENSORS = 32
internal const val HISTORY_REPORT_MAX_POINTS_PER_SERIES = 600
internal const val HISTORY_REPORT_MIN_RANGE_MILLIS = 60_000L
internal const val HISTORY_REPORT_MAX_RANGE_MILLIS = 7L * 24 * 60 * 60 * 1_000L

internal data class HistoryReportSensorInfo(
    val id: String,
    val hardwareName: String,
    val name: String,
    val unit: String,
)

internal data class HistoryReportRequest(
    val sensors: List<HistoryReportSensorInfo>,
    val fromUtcMillis: Long,
    val toUtcMillis: Long,
)

internal enum class HistoryReportValidationError {
    NoSensors,
    TooManySensors,
    InvalidRange,
    RangeTooShort,
    RangeTooLong,
    EndInFuture,
}

internal data class HistoryReportRow(
    val sensor: HistoryReportSensorInfo,
    val hasData: Boolean,
    val minimum: Double?,
    val maximum: Double?,
    val average: Double?,
    val peakUtcMillis: Long?,
)

internal data class HistoryReport(
    val pcName: String,
    val fromUtcMillis: Long,
    val toUtcMillis: Long,
    val resolutionSeconds: Int,
    val generatedAtMillis: Long,
    val rows: List<HistoryReportRow>,
) {
    val hasData: Boolean
        get() = rows.any { row -> row.hasData }
}

internal data class HistoryReportFile(
    val fileName: String,
    val publicDownloads: Boolean,
)

internal fun validateHistoryReportRequest(
    sensorCount: Int,
    fromUtcMillis: Long,
    toUtcMillis: Long,
    nowMillis: Long,
): HistoryReportValidationError? {
    val durationMillis = toUtcMillis - fromUtcMillis

    return when {
        sensorCount <= 0 -> HistoryReportValidationError.NoSensors
        sensorCount > HISTORY_REPORT_MAX_SENSORS -> HistoryReportValidationError.TooManySensors
        durationMillis <= 0 -> HistoryReportValidationError.InvalidRange
        durationMillis < HISTORY_REPORT_MIN_RANGE_MILLIS -> HistoryReportValidationError.RangeTooShort
        durationMillis > HISTORY_REPORT_MAX_RANGE_MILLIS -> HistoryReportValidationError.RangeTooLong
        toUtcMillis > nowMillis -> HistoryReportValidationError.EndInFuture
        else -> null
    }
}

internal fun historyReportResolutionSeconds(durationMillis: Long): Int {
    val durationSeconds = (durationMillis.coerceAtLeast(HISTORY_REPORT_MIN_RANGE_MILLIS) + 999L) / 1_000L
    return REPORT_RESOLUTIONS.firstOrNull { resolution ->
        val points = (durationSeconds + resolution - 1) / resolution
        points <= HISTORY_REPORT_MAX_POINTS_PER_SERIES
    } ?: REPORT_RESOLUTIONS.last()
}

internal fun historyReportFileName(
    report: HistoryReport,
    zoneId: ZoneId,
): String {
    val timestamp =
        FILE_NAME_FORMAT.format(
            Instant.ofEpochMilli(report.generatedAtMillis).atZone(zoneId),
        )
    return "Informe-ControlPC-$timestamp.pdf"
}

private val REPORT_RESOLUTIONS = intArrayOf(60, 300, 900, 1_800, 3_600, 21_600, 86_400)
private val FILE_NAME_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd-HHmm", Locale.ROOT)
