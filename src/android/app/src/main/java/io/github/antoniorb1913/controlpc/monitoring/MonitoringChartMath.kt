package io.github.antoniorb1913.controlpc.monitoring

import kotlin.math.abs
import kotlin.math.max

internal fun resolveMonitoringRange(
    chart: MonitoringChart,
    history: List<SensorHistorySample>,
    currentValue: Double?,
    unit: String,
): MonitoringResolvedRange {
    val auto = autoMonitoringRange(history, currentValue, unit)
    var min = chart.rangeMin ?: auto.min
    var max = chart.rangeMax ?: auto.max

    if (max <= min) {
        if (chart.rangeMax != null && chart.rangeMin == null) {
            min = max - safeSpan(max)
        } else {
            max = min + safeSpan(min)
        }
    }

    return MonitoringResolvedRange(min = min, max = max)
}

internal fun monitoringHistoryMinMax(history: List<SensorHistorySample>): Pair<Double, Double>? {
    if (history.isEmpty()) {
        return null
    }
    return history.minOf { it.value } to history.maxOf { it.value }
}

internal fun monitoringUsesFullScale(unit: String): Boolean =
    unit.trim().let { it == PERCENT_UNIT || it == CELSIUS_UNIT }

internal fun monitoringGaugeProgress(
    value: Double?,
    range: MonitoringResolvedRange,
): Float? {
    if (value == null || !value.isFinite() || range.max <= range.min) {
        return null
    }
    return ((value - range.min) / (range.max - range.min)).toFloat().coerceIn(0f, 1f)
}

private fun autoMonitoringRange(
    history: List<SensorHistorySample>,
    currentValue: Double?,
    unit: String,
): MonitoringResolvedRange {
    val values =
        buildList {
            history.forEach { add(it.value) }
            if (currentValue != null && currentValue.isFinite()) {
                add(currentValue)
            }
        }.filter { it.isFinite() }

    return if (monitoringUsesFullScale(unit)) {
        MonitoringResolvedRange(min = FULL_SCALE_MIN, max = FULL_SCALE_MAX)
    } else if (values.isEmpty()) {
        MonitoringResolvedRange(min = EMPTY_RANGE_MIN, max = EMPTY_RANGE_MAX)
    } else {
        val dataMin = values.min()
        val dataMax = values.max()
        val dataSpan = dataMax - dataMin
        val minimumPadding =
            when {
                dataSpan == 0.0 -> max(abs(dataMin) * RANGE_PADDING_FRACTION, MIN_RANGE_PADDING)
                isStorageUnit(unit) -> {
                    max(
                        max(abs(dataMin), abs(dataMax)) * RANGE_PADDING_FRACTION,
                        MIN_RANGE_PADDING,
                    )
                }

                else -> 0.0
            }
        val padding = max(dataSpan * RANGE_PADDING_FRACTION, minimumPadding)
        MonitoringResolvedRange(
            min = dataMin - padding,
            max = dataMax + padding,
        )
    }
}

private fun safeSpan(value: Double): Double = max(abs(value) * RANGE_PADDING_FRACTION, MIN_RANGE_PADDING)

private fun isStorageUnit(unit: String): Boolean = STORAGE_UNITS.any { it.equals(unit.trim(), ignoreCase = true) }

private val STORAGE_UNITS = setOf("B", "KB", "MB", "GB", "TB", "PB")
private const val CELSIUS_UNIT = "°C"
private const val PERCENT_UNIT = "%"
private const val FULL_SCALE_MIN = 0.0
private const val FULL_SCALE_MAX = 100.0
private const val EMPTY_RANGE_MIN = 0.0
private const val EMPTY_RANGE_MAX = 100.0
private const val RANGE_PADDING_FRACTION = 0.05
private const val MIN_RANGE_PADDING = 1.0
