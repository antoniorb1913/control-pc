package io.github.antoniorb1913.controlpc.dashboard

import kotlin.math.roundToInt

internal data class DashboardSummary(
    val cpuPercent: Int?,
    val memoryPercent: Int?,
    val storagePercent: Int?,
)

internal enum class DashboardHealth {
    Healthy,
    HighLoad,
    Partial,
    Stale,
    NoData,
}

internal fun dashboardSummary(
    groups: List<DashboardGroup>,
    volumes: List<DashboardVolume>,
): DashboardSummary =
    DashboardSummary(
        cpuPercent = groups.usagePercentFor(CPU_GROUP_ID),
        memoryPercent = groups.usagePercentFor(MEMORY_GROUP_ID),
        storagePercent = storagePercent(volumes),
    )

internal fun dashboardHealth(
    isLive: Boolean,
    isFresh: Boolean,
    summary: DashboardSummary,
): DashboardHealth {
    val percentages = listOfNotNull(summary.cpuPercent, summary.memoryPercent, summary.storagePercent)
    return when {
        !isLive -> DashboardHealth.NoData
        !isFresh -> DashboardHealth.Stale
        percentages.size < METRIC_COUNT -> DashboardHealth.Partial
        percentages.any { it >= HIGH_LOAD_THRESHOLD } -> DashboardHealth.HighLoad
        else -> DashboardHealth.Healthy
    }
}

private fun List<DashboardGroup>.usagePercentFor(groupId: String): Int? =
    firstOrNull { it.id.trim().equals(groupId, ignoreCase = true) }
        ?.metrics
        ?.firstOrNull { metric ->
            metric.kind == DashboardMetricKind.Usage &&
                metric.state == DashboardMetricState.Ok &&
                metric.value?.isFinite() == true
        }?.value
        ?.roundToInt()
        ?.coerceIn(PERCENT_MIN, PERCENT_MAX)

private fun storagePercent(volumes: List<DashboardVolume>): Int? {
    val volume =
        volumes.firstOrNull { it.driveLetter.trim().equals(SYSTEM_VOLUME, ignoreCase = true) }
            ?: volumes.maxByOrNull { it.usedPercent }
    return volume
        ?.usedPercent
        ?.takeIf { it.isFinite() }
        ?.roundToInt()
        ?.coerceIn(PERCENT_MIN, PERCENT_MAX)
}

private const val CPU_GROUP_ID = "cpu"
private const val MEMORY_GROUP_ID = "memory"
private const val SYSTEM_VOLUME = "C:"
private const val HIGH_LOAD_THRESHOLD = 90
private const val PERCENT_MIN = 0
private const val PERCENT_MAX = 100
private const val METRIC_COUNT = 3
