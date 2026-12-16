package io.github.antoniorb1913.controlpc.dashboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DashboardPreviewTest {
    @Test
    fun selectsCpuAndGpuTemperatures() {
        val preview =
            dashboardTemperaturePreview(
                listOf(
                    group("CPU", temperature(47.0)),
                    group("gpu_nvidia", temperature(52.0)),
                    group("memory", usage()),
                ),
            )

        assertEquals(47.0, preview.cpu?.value)
        assertEquals(52.0, preview.gpu?.value)
        assertEquals(DashboardMetricKind.Temperature, preview.gpu?.kind)
    }

    @Test
    fun returnsNullWhenThereAreNoGroups() {
        val preview = dashboardTemperaturePreview(emptyList())

        assertNull(preview.cpu)
        assertNull(preview.gpu)
    }

    @Test
    fun usesHighestGpuTemperatureWhenThereAreSeveralGpuGroups() {
        val preview =
            dashboardTemperaturePreview(
                listOf(
                    group("gpu0", temperature(48.0)),
                    group("gpu1", temperature(61.5)),
                    group("gpu2", metrics = listOf(usage())),
                ),
            )

        assertEquals(61.5, preview.gpu?.value)
    }

    @Test
    fun ignoresGroupsWithoutATemperatureMetric() {
        val preview =
            dashboardTemperaturePreview(
                listOf(
                    group("cpu", metrics = listOf(usage())),
                    group("gpu_nvidia", metrics = listOf(usage())),
                ),
            )

        assertNull(preview.cpu)
        assertNull(preview.gpu)
    }

    private fun group(
        id: String,
        metric: DashboardMetric? = null,
        metrics: List<DashboardMetric> = listOfNotNull(metric),
    ): DashboardGroup = DashboardGroup(id = id, metrics = metrics)

    private fun temperature(value: Double): DashboardMetric =
        DashboardMetric(
            sensorId = "temp-$value",
            kind = DashboardMetricKind.Temperature,
            value = value,
            unit = "°C",
            state = DashboardMetricState.Ok,
        )

    private fun usage(): DashboardMetric =
        DashboardMetric(
            sensorId = "usage",
            kind = DashboardMetricKind.Usage,
            value = 12.0,
            unit = "%",
            state = DashboardMetricState.Ok,
        )
}
