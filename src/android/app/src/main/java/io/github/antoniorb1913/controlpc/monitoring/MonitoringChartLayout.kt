package io.github.antoniorb1913.controlpc.monitoring

import kotlin.math.max

internal data class MonitoringChartPlacement(
    val chart: MonitoringChart,
    val xUnits: Int,
    val yUnits: Int,
    val widthUnits: Int,
    val heightUnits: Int,
)

internal data class MonitoringFlowLayout(
    val placements: List<MonitoringChartPlacement>,
    val totalRows: Int,
)

internal fun layoutMonitoringCharts(
    charts: List<MonitoringChart>,
    manualLayout: Boolean,
    columns: Int,
): MonitoringFlowLayout {
    val safeColumns = columns.coerceAtLeast(1)
    val placements = mutableListOf<MonitoringChartPlacement>()
    var rowStartY = 0
    var x = 0
    var rowHeight = 0

    charts.forEach { chart ->
        val width = if (manualLayout) chart.widthUnits.coerceIn(1, safeColumns) else 1
        val height =
            if (manualLayout) {
                chart.heightUnits.coerceIn(MONITORING_MIN_CHART_UNITS, MONITORING_MAX_CHART_UNITS)
            } else {
                1
            }

        if (x > 0 && x + width > safeColumns) {
            rowStartY += rowHeight
            x = 0
            rowHeight = 0
        }

        placements.add(
            MonitoringChartPlacement(
                chart = chart,
                xUnits = x,
                yUnits = rowStartY,
                widthUnits = width,
                heightUnits = height,
            ),
        )
        x += width
        rowHeight = max(rowHeight, height)
    }

    val totalRows = if (placements.isEmpty()) 0 else rowStartY + rowHeight
    return MonitoringFlowLayout(placements = placements, totalRows = totalRows)
}
