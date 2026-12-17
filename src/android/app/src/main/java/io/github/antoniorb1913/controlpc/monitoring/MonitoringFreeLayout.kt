package io.github.antoniorb1913.controlpc.monitoring

internal fun defaultMonitoringFreeBounds(charts: List<MonitoringChart>): MonitoringChartBounds {
    val existing = charts.mapNotNull { it.bounds }
    FREE_CHART_SLOT_LAYOUTS.forEach { (columns, rows) ->
        for (row in 0 until rows) {
            for (column in 0 until columns) {
                val candidate =
                    MonitoringChartBounds(
                        left = column.toFloat() / columns,
                        top = row.toFloat() / rows,
                        width = 1f / columns,
                        height = 1f / rows,
                    )
                if (existing.none { rectanglesOverlap(it, candidate) }) {
                    return candidate
                }
            }
        }
    }
    return MonitoringChartBounds(
        left = 0f,
        top = 0f,
        width = 1f / FREE_CHART_SLOT_LAYOUTS.first().first,
        height = 1f / FREE_CHART_SLOT_LAYOUTS.first().second,
    )
}

private fun rectanglesOverlap(
    first: MonitoringChartBounds,
    second: MonitoringChartBounds,
): Boolean =
    first.left < second.left + second.width &&
        second.left < first.left + first.width &&
        first.top < second.top + second.height &&
        second.top < first.top + first.height

private val FREE_CHART_SLOT_LAYOUTS = listOf(4 to 2, 4 to 4)
