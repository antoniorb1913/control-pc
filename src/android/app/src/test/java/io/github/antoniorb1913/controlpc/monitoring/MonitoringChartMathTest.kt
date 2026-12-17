package io.github.antoniorb1913.controlpc.monitoring

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MonitoringChartMathTest {
    @Test
    fun percentChartsDefaultToZeroToHundred() {
        val range =
            resolveMonitoringRange(chart = chart(), history = samples(40.0, 70.0), currentValue = null, unit = "%")

        assertEquals(MonitoringResolvedRange(0.0, 100.0), range)
    }

    @Test
    fun percentChartsStayAtZeroToHundred() {
        val range =
            resolveMonitoringRange(chart = chart(), history = samples(40.0, 130.0), currentValue = -5.0, unit = "%")

        assertEquals(MonitoringResolvedRange(0.0, 100.0), range)
    }

    @Test
    fun nonPercentChartsUseDataWithPadding() {
        val range =
            resolveMonitoringRange(chart = chart(), history = samples(40.0, 60.0), currentValue = null, unit = "V")

        assertEquals(39.0, range.min, 0.0001)
        assertEquals(61.0, range.max, 0.0001)
    }

    @Test
    fun singleValueDataGetsAUsableRange() {
        val range = resolveMonitoringRange(chart = chart(), history = samples(50.0), currentValue = null, unit = "RPM")

        assertEquals(47.5, range.min, 0.0001)
        assertEquals(52.5, range.max, 0.0001)
    }

    @Test
    fun temperaturesUseZeroToHundred() {
        val range =
            resolveMonitoringRange(
                chart = chart(),
                history = samples(44.0, 44.5),
                currentValue = 44.0,
                unit = "°C",
            )

        assertEquals(MonitoringResolvedRange(0.0, 100.0), range)
        assertTrue(monitoringUsesFullScale("%"))
        assertTrue(monitoringUsesFullScale("°C"))
        assertFalse(monitoringUsesFullScale("V"))
    }

    @Test
    fun storageUnitsKeepSmallVariationsFromMovingTheGauge() {
        val range =
            resolveMonitoringRange(
                chart = chart(),
                history = samples(420.1, 420.2),
                currentValue = 420.2,
                unit = "GB",
            )

        assertEquals(399.09, range.min, 0.0001)
        assertEquals(441.21, range.max, 0.0001)
    }

    @Test
    fun megabyteUnitsUseTheSameStableMargin() {
        val range =
            resolveMonitoringRange(
                chart = chart(),
                history = samples(511.9, 512.0),
                currentValue = 512.0,
                unit = "MB",
            )

        assertEquals(486.3, range.min, 0.0001)
        assertEquals(537.6, range.max, 0.0001)
    }

    @Test
    fun configuredRangeOverridesTheAutomaticOne() {
        val chart = chart().copy(rangeMin = 20.0, rangeMax = 80.0)
        val range =
            resolveMonitoringRange(chart = chart, history = samples(40.0, 60.0), currentValue = null, unit = "°C")

        assertEquals(MonitoringResolvedRange(20.0, 80.0), range)
    }

    @Test
    fun historiesWithoutSamplesHaveNoMinOrMax() {
        assertNull(monitoringHistoryMinMax(emptyList()))
        assertEquals(40.0 to 60.0, monitoringHistoryMinMax(samples(40.0, 60.0)))
    }

    @Test
    fun gaugeProgressIsClampedToTheConfiguredRange() {
        val range = MonitoringResolvedRange(0.0, 100.0)

        assertEquals(0.5f, monitoringGaugeProgress(50.0, range))
        assertEquals(0f, monitoringGaugeProgress(-10.0, range))
        assertEquals(1f, monitoringGaugeProgress(120.0, range))
        assertNull(monitoringGaugeProgress(null, range))
    }

    private fun chart(): MonitoringChart = MonitoringChart(id = "chart", sensorId = "sensor")

    private fun samples(vararg values: Double): List<SensorHistorySample> =
        values.mapIndexed { index, value ->
            SensorHistorySample(timestampMillis = index.toLong(), value = value)
        }
}
