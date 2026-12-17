package io.github.antoniorb1913.controlpc.monitoring

import org.junit.Assert.assertEquals
import org.junit.Test

class MonitoringChartLayoutTest {
    @Test
    fun autoLayoutPlacesChartsInTwoColumnsIgnoringStoredSizes() {
        val charts =
            listOf(
                chart("a", widthUnits = 2, heightUnits = 2),
                chart("b"),
                chart("c"),
            )

        val layout = layoutMonitoringCharts(charts = charts, manualLayout = false, columns = 2)

        assertEquals(listOf(0, 1, 0), layout.placements.map { it.xUnits })
        assertEquals(listOf(0, 0, 1), layout.placements.map { it.yUnits })
        assertEquals(listOf(1, 1, 1), layout.placements.map { it.widthUnits })
        assertEquals(1, layout.placements[0].heightUnits)
        assertEquals(2, layout.totalRows)
    }

    @Test
    fun manualLayoutUsesStoredWidthsAndHeights() {
        val charts =
            listOf(
                chart("a", widthUnits = 2, heightUnits = 2),
                chart("b"),
                chart("c"),
            )

        val layout = layoutMonitoringCharts(charts = charts, manualLayout = true, columns = 2)

        assertEquals(listOf(0, 0, 1), layout.placements.map { it.xUnits })
        assertEquals(listOf(0, 2, 2), layout.placements.map { it.yUnits })
        assertEquals(listOf(2, 1, 1), layout.placements.map { it.widthUnits })
        assertEquals(3, layout.totalRows)
    }

    @Test
    fun narrowLayoutsForceSingleColumn() {
        val layout =
            layoutMonitoringCharts(
                charts = listOf(chart("a", widthUnits = 2), chart("b")),
                manualLayout = true,
                columns = 1,
            )

        assertEquals(listOf(0, 0), layout.placements.map { it.xUnits })
        assertEquals(listOf(0, 1), layout.placements.map { it.yUnits })
        assertEquals(listOf(1, 1), layout.placements.map { it.widthUnits })
        assertEquals(2, layout.totalRows)
    }

    @Test
    fun manualLayoutAllowsLargeSizes() {
        val layout =
            layoutMonitoringCharts(
                charts = listOf(chart("a", widthUnits = 4, heightUnits = 8), chart("b")),
                manualLayout = true,
                columns = 4,
            )

        assertEquals(4, layout.placements[0].widthUnits)
        assertEquals(8, layout.placements[0].heightUnits)
        assertEquals(8, layout.placements[1].yUnits)
        assertEquals(9, layout.totalRows)
    }

    private fun chart(
        id: String,
        widthUnits: Int = 1,
        heightUnits: Int = 1,
    ): MonitoringChart =
        MonitoringChart(
            id = id,
            sensorId = "sensor-$id",
            widthUnits = widthUnits,
            heightUnits = heightUnits,
        )
}
