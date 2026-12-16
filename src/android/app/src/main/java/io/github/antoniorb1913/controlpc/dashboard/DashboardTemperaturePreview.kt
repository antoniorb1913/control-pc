package io.github.antoniorb1913.controlpc.dashboard

internal data class DashboardTemperaturePreview(
    val cpu: DashboardMetric?,
    val gpu: DashboardMetric?,
)

internal fun dashboardTemperaturePreview(groups: List<DashboardGroup>): DashboardTemperaturePreview {
    val cpu = groups.firstOrNull { it.id.trim().equals(CPU_GROUP_ID, ignoreCase = true) }

    return DashboardTemperaturePreview(
        cpu = cpu?.temperatureMetric(),
        gpu =
            groups
                .filter { it.id.trim().startsWith(GPU_GROUP_PREFIX, ignoreCase = true) }
                .mapNotNull { it.temperatureMetric() }
                .maxByOrNull { it.value ?: Double.NEGATIVE_INFINITY },
    )
}

private fun DashboardGroup.temperatureMetric(): DashboardMetric? =
    metrics.firstOrNull { it.kind == DashboardMetricKind.Temperature }

private const val CPU_GROUP_ID = "cpu"
private const val GPU_GROUP_PREFIX = "gpu"
