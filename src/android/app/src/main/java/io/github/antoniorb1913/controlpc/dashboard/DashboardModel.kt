package io.github.antoniorb1913.controlpc.dashboard

internal enum class DashboardMetricKind {
    Usage,
    Temperature,
}

internal enum class DashboardMetricState {
    Ok,
    NoDisponible,
    Obsoleto,
    Error,
    SinDatos,
}

internal data class DashboardMetric(
    val sensorId: String,
    val kind: DashboardMetricKind,
    val value: Double?,
    val unit: String,
    val state: DashboardMetricState,
)

internal data class DashboardGroup(
    val id: String,
    val metrics: List<DashboardMetric>,
)

internal data class DashboardVolume(
    val id: String,
    val driveLetter: String,
    val label: String,
    val fileSystem: String,
    val usedBytes: Long,
    val freeBytes: Long,
    val totalBytes: Long,
    val usedPercent: Float,
    val temperature: DashboardMetric?,
)

internal data class DashboardTelemetry(
    val groups: List<DashboardGroup> = emptyList(),
    val volumes: List<DashboardVolume> = emptyList(),
)
