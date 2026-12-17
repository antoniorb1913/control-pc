package io.github.antoniorb1913.controlpc.monitoring

import kotlinx.serialization.Serializable

internal const val MONITORING_DOCUMENT_VERSION = 1
internal const val MONITORING_MAX_PROFILES = 16
internal const val MONITORING_MAX_CHARTS_PER_PROFILE = 32
internal const val MONITORING_MAX_PROFILE_NAME_LENGTH = 40
internal const val MONITORING_MAX_ID_LENGTH = 64
internal const val MONITORING_MAX_SENSOR_ID_LENGTH = 200
internal const val MONITORING_MIN_CHART_UNITS = 1
internal const val MONITORING_MAX_CHART_UNITS = 8
internal const val MONITORING_DEFAULT_CHART_WIDTH_UNITS = 1
internal const val MONITORING_DEFAULT_CHART_HEIGHT_UNITS = 1
internal const val MONITORING_MAX_CHART_COLOR_ARGB = 0xFFFFFFFFL
internal const val MONITORING_DEFAULT_CHART_COLOR_ARGB = 0xFF4FD8F5L
internal const val MONITORING_DEFAULT_PROFILE_NAME = "General"
internal const val MONITORING_MAX_CHART_TITLE_LENGTH = 40

@Serializable
internal enum class MonitoringChartType {
    Circular,
    Bars,
    Line,
}

@Serializable
internal data class MonitoringChart(
    val id: String,
    val sensorId: String,
    val type: MonitoringChartType = MonitoringChartType.Line,
    val colorArgb: Long = MONITORING_DEFAULT_CHART_COLOR_ARGB,
    val rangeMin: Double? = null,
    val rangeMax: Double? = null,
    val widthUnits: Int = MONITORING_DEFAULT_CHART_WIDTH_UNITS,
    val heightUnits: Int = MONITORING_DEFAULT_CHART_HEIGHT_UNITS,
    val title: String? = null,
    val bounds: MonitoringChartBounds? = null,
)

@Serializable
internal data class MonitoringChartBounds(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
)

@Serializable
internal data class MonitoringProfile(
    val id: String,
    val name: String,
    val charts: List<MonitoringChart> = emptyList(),
    val manualLayout: Boolean = false,
    val freeLayout: Boolean = false,
)

@Serializable
internal data class MonitoringDocument(
    val version: Int = MONITORING_DOCUMENT_VERSION,
    val profiles: List<MonitoringProfile> = emptyList(),
    val selectedProfileId: String? = null,
)
