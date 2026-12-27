package io.github.antoniorb1913.controlpc.dashboard

import java.text.NumberFormat
import java.util.Locale

internal fun formatDashboardNumber(
    value: Double,
    locale: Locale = Locale.getDefault(),
): String =
    NumberFormat
        .getNumberInstance(locale)
        .apply {
            maximumFractionDigits = 1
            minimumFractionDigits = 0
        }.format(value)

internal fun formatSensorNumber(
    value: Double,
    unit: String,
    locale: Locale = Locale.getDefault(),
): String =
    NumberFormat
        .getNumberInstance(locale)
        .apply {
            maximumFractionDigits = sensorFractionDigits(unit)
            minimumFractionDigits = 0
        }.format(value)

private fun sensorFractionDigits(unit: String): Int =
    when (unit.trim()) {
        "V", "A", "W", "mWh" -> ELECTRICAL_FRACTION_DIGITS
        "GB", "MB" -> STORAGE_FRACTION_DIGITS
        else -> DEFAULT_FRACTION_DIGITS
    }

internal fun formatDashboardBytes(
    bytes: Long,
    locale: Locale = Locale.getDefault(),
): String {
    val gigabytes = bytes.coerceAtLeast(0L) / BYTES_PER_GIBIBYTE
    return if (gigabytes >= GIBIBYTES_PER_TEBIBYTE) {
        "${formatDashboardNumber(gigabytes / GIBIBYTES_PER_TEBIBYTE, locale)} TB"
    } else {
        "${formatDashboardNumber(gigabytes, locale)} GB"
    }
}

internal fun dashboardVolumeDriveLetter(volumeId: String): String? {
    if (!volumeId.startsWith("volume:")) {
        return null
    }

    val candidate = volumeId.removePrefix("volume:").trim()
    return candidate.takeIf { it.length == 2 && it[0].isLetter() && it[1] == ':' }
}

private const val BYTES_PER_GIBIBYTE = 1024.0 * 1024.0 * 1024.0
private const val GIBIBYTES_PER_TEBIBYTE = 1024.0
private const val DEFAULT_FRACTION_DIGITS = 1
private const val STORAGE_FRACTION_DIGITS = 2
private const val ELECTRICAL_FRACTION_DIGITS = 3
