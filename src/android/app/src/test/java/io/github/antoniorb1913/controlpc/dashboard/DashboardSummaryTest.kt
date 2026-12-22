package io.github.antoniorb1913.controlpc.dashboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DashboardSummaryTest {
    @Test
    fun mapsCpuMemoryAndSystemVolumePercentages() {
        val summary =
            dashboardSummary(
                groups =
                    listOf(
                        group("CPU", usage(34.4)),
                        group("memory", usage(66.6)),
                    ),
                volumes =
                    listOf(
                        volume("D:", 95.0),
                        volume("C:", 71.6),
                    ),
            )

        assertEquals(34, summary.cpuPercent)
        assertEquals(67, summary.memoryPercent)
        assertEquals(72, summary.storagePercent)
        assertEquals(DashboardHealth.Healthy, dashboardHealth(true, summary))
    }

    @Test
    fun ignoresUnavailableMetricsAndUsesTheMostUsedVolumeWithoutC() {
        val summary =
            dashboardSummary(
                groups =
                    listOf(
                        group("cpu", usage(40.0, DashboardMetricState.Obsoleto)),
                        group("memory", usage(50.0)),
                    ),
                volumes = listOf(volume("D:", 40.0), volume("E:", 80.0)),
            )

        assertNull(summary.cpuPercent)
        assertEquals(50, summary.memoryPercent)
        assertEquals(80, summary.storagePercent)
        assertEquals(DashboardHealth.Partial, dashboardHealth(true, summary))
    }

    @Test
    fun reportsNoDataWithoutLiveTelemetry() {
        val summary = DashboardSummary(cpuPercent = 20, memoryPercent = 30, storagePercent = 40)

        assertEquals(DashboardHealth.NoData, dashboardHealth(false, summary))
    }

    @Test
    fun marksHighLoadFromNinetyPercent() {
        val healthy = DashboardSummary(cpuPercent = 89, memoryPercent = 80, storagePercent = 70)
        val atLimit = healthy.copy(memoryPercent = 90)

        assertEquals(DashboardHealth.Healthy, dashboardHealth(true, healthy))
        assertEquals(DashboardHealth.HighLoad, dashboardHealth(true, atLimit))
    }

    @Test
    fun clampsOutOfRangeValues() {
        val summary =
            dashboardSummary(
                groups = listOf(group("cpu", usage(140.0)), group("memory", usage(-5.0))),
                volumes = listOf(volume("C:", 130.0)),
            )

        assertEquals(100, summary.cpuPercent)
        assertEquals(0, summary.memoryPercent)
        assertEquals(100, summary.storagePercent)
    }

    private fun group(
        id: String,
        metric: DashboardMetric,
    ): DashboardGroup = DashboardGroup(id = id, metrics = listOf(metric))

    private fun usage(
        value: Double,
        state: DashboardMetricState = DashboardMetricState.Ok,
    ): DashboardMetric =
        DashboardMetric(
            sensorId = "usage-$value",
            kind = DashboardMetricKind.Usage,
            value = value,
            unit = "%",
            state = state,
        )

    private fun volume(
        letter: String,
        usedPercent: Double,
    ): DashboardVolume =
        DashboardVolume(
            id = "volume:$letter",
            driveLetter = letter,
            label = "Disco",
            fileSystem = "NTFS",
            usedBytes = 0,
            freeBytes = 0,
            totalBytes = 0,
            usedPercent = usedPercent.toFloat(),
            temperature = null,
        )
}
