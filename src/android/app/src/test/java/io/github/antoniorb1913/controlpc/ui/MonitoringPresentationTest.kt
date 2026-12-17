package io.github.antoniorb1913.controlpc.ui

import androidx.compose.ui.unit.dp
import io.github.antoniorb1913.controlpc.monitoring.MonitoringChart
import io.github.antoniorb1913.controlpc.monitoring.isValidMonitoringChartBounds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MonitoringPresentationTest {
    @Test
    fun usesFourColumnsForEightChartsInLandscape() {
        val metrics = presentationChartMetrics(charts(8), manualLayout = false, maxWidth = 800.dp, maxHeight = 350.dp)

        assertEquals(4, metrics.columns)
        assertEquals(169f, metrics.cellHeight.value, 0.01f)
    }

    @Test
    fun usesTwoColumnsAndFullHeightForTwoCharts() {
        val metrics = presentationChartMetrics(charts(2), manualLayout = false, maxWidth = 800.dp, maxHeight = 350.dp)

        assertEquals(2, metrics.columns)
        assertEquals(350f, metrics.cellHeight.value, 0.01f)
    }

    @Test
    fun targetsTwoRowsForSixCharts() {
        val metrics = presentationChartMetrics(charts(6), manualLayout = false, maxWidth = 800.dp, maxHeight = 350.dp)

        assertEquals(3, metrics.columns)
        assertEquals(169f, metrics.cellHeight.value, 0.01f)
    }

    @Test
    fun limitsColumnsByWidthInPortrait() {
        val metrics = presentationChartMetrics(charts(8), manualLayout = false, maxWidth = 336.dp, maxHeight = 760.dp)

        assertEquals(2, metrics.columns)
        assertEquals(181f, metrics.cellHeight.value, 0.01f)
    }

    @Test
    fun convertsGridPlacementsToValidFreeBounds() {
        val charts = charts(8)
        val metrics =
            presentationChartMetrics(
                charts = charts,
                manualLayout = false,
                maxWidth = 800.dp,
                maxHeight = 350.dp,
            )
        val bounds =
            monitoringFreeBoundsFromGrid(
                charts = charts,
                manualLayout = false,
                metrics = metrics,
                maxWidth = 800.dp,
                maxHeight = 350.dp,
            )

        assertEquals(charts.map { it.id }.toSet(), bounds.keys)
        assertTrue(bounds.values.all(::isValidMonitoringChartBounds))

        val tallCharts =
            charts.map { chart ->
                chart.copy(heightUnits = 8)
            }
        val tallMetrics =
            presentationChartMetrics(
                charts = tallCharts,
                manualLayout = true,
                maxWidth = 800.dp,
                maxHeight = 350.dp,
            )
        val tallBounds =
            monitoringFreeBoundsFromGrid(
                charts = tallCharts,
                manualLayout = true,
                metrics = tallMetrics,
                maxWidth = 800.dp,
                maxHeight = 350.dp,
            )

        assertEquals(tallCharts.map { it.id }.toSet(), tallBounds.keys)
        assertTrue(tallBounds.values.all(::isValidMonitoringChartBounds))
    }

    private fun charts(count: Int): List<MonitoringChart> =
        List(count) { index ->
            MonitoringChart(id = "chart-$index", sensorId = "sensor-$index")
        }
}
