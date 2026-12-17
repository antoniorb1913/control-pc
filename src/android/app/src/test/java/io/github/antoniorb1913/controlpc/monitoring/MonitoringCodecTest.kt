package io.github.antoniorb1913.controlpc.monitoring

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class MonitoringCodecTest {
    @Test
    fun roundTripsProfilesAndCharts() {
        val document =
            MonitoringDocument(
                profiles =
                    listOf(
                        MonitoringProfile(
                            id = "profile-1",
                            name = "Juegos",
                            charts =
                                listOf(
                                    MonitoringChart(
                                        id = "chart-1",
                                        sensorId = "cpu-temp",
                                        type = MonitoringChartType.Circular,
                                        colorArgb = 0xFFABCDEFL,
                                        rangeMin = 20.0,
                                        rangeMax = 90.0,
                                    ),
                                ),
                            manualLayout = true,
                        ),
                    ),
                selectedProfileId = "profile-1",
            )

        val decoded = MonitoringCodec.decode(MonitoringCodec.encode(document))

        assertEquals(document, decoded)
    }

    @Test
    fun roundTripsChartTitlesAndFreeLayout() {
        val document =
            MonitoringDocument(
                profiles =
                    listOf(
                        MonitoringProfile(
                            id = "profile-1",
                            name = "General",
                            charts =
                                listOf(
                                    MonitoringChart(
                                        id = "chart-1",
                                        sensorId = "cpu-temp",
                                        title = "TEMP CPU",
                                        bounds = MonitoringChartBounds(0.1f, 0.2f, 0.5f, 0.4f),
                                    ),
                                ),
                            freeLayout = true,
                        ),
                    ),
                selectedProfileId = "profile-1",
            )

        val decoded = MonitoringCodec.decode(MonitoringCodec.encode(document))

        assertEquals(document, decoded)
    }

    @Test
    fun rejectsAnUnsupportedVersion() {
        val document =
            MonitoringDocument(
                version = 2,
                profiles = listOf(MonitoringProfile("profile-1", "General")),
                selectedProfileId = "profile-1",
            )

        assertThrows(IllegalArgumentException::class.java) {
            MonitoringCodec.encode(document)
        }
    }

    @Test
    fun rejectsDuplicateProfileNamesIgnoringCase() {
        val document =
            MonitoringDocument(
                profiles =
                    listOf(
                        MonitoringProfile("profile-1", "General"),
                        MonitoringProfile("profile-2", "general"),
                    ),
                selectedProfileId = "profile-1",
            )

        assertThrows(IllegalArgumentException::class.java) {
            MonitoringCodec.encode(document)
        }
    }

    @Test
    fun rejectsInvalidChartRangesAndSizes() {
        val baseChart = MonitoringChart(id = "chart-1", sensorId = "cpu-temp")
        val invalidCharts =
            listOf(
                baseChart.copy(rangeMin = 80.0, rangeMax = 20.0),
                baseChart.copy(rangeMin = Double.NaN),
                baseChart.copy(widthUnits = 9),
                baseChart.copy(heightUnits = 9),
                baseChart.copy(heightUnits = 0),
                baseChart.copy(colorArgb = -1L),
            )

        invalidCharts.forEach { chart ->
            val document =
                MonitoringDocument(
                    profiles = listOf(MonitoringProfile("profile-1", "General", listOf(chart))),
                    selectedProfileId = "profile-1",
                )
            assertThrows(IllegalArgumentException::class.java) {
                MonitoringCodec.encode(document)
            }
        }
    }

    @Test
    fun rejectsInvalidTitlesBoundsAndFreeLayoutConsistency() {
        val validBounds = MonitoringChartBounds(0.1f, 0.2f, 0.5f, 0.4f)
        val baseChart = MonitoringChart(id = "chart-1", sensorId = "cpu-temp", bounds = validBounds)
        val invalidFreeCharts =
            listOf(
                baseChart.copy(title = " "),
                baseChart.copy(title = "x".repeat(MONITORING_MAX_CHART_TITLE_LENGTH + 1)),
                baseChart.copy(bounds = validBounds.copy(left = -0.1f)),
                baseChart.copy(bounds = validBounds.copy(width = 0f)),
                baseChart.copy(bounds = validBounds.copy(left = 0.8f)),
                baseChart.copy(bounds = validBounds.copy(top = 0.9f)),
            )
        invalidFreeCharts.forEach { chart ->
            assertInvalidProfile(
                MonitoringProfile(
                    id = "profile-1",
                    name = "General",
                    charts = listOf(chart),
                    freeLayout = true,
                ),
            )
        }

        assertInvalidProfile(
            MonitoringProfile(
                id = "profile-1",
                name = "General",
                charts = listOf(MonitoringChart(id = "chart-1", sensorId = "cpu-temp")),
                freeLayout = true,
            ),
        )
        assertInvalidProfile(
            MonitoringProfile(
                id = "profile-1",
                name = "General",
                charts = listOf(baseChart),
            ),
        )
    }

    private fun assertInvalidProfile(profile: MonitoringProfile) {
        val document =
            MonitoringDocument(
                profiles = listOf(profile),
                selectedProfileId = profile.id,
            )
        assertThrows(IllegalArgumentException::class.java) {
            MonitoringCodec.encode(document)
        }
    }

    @Test
    fun rejectsMissingSelectedProfileAndEmptyProfiles() {
        assertThrows(IllegalArgumentException::class.java) {
            MonitoringCodec.encode(MonitoringDocument(profiles = emptyList(), selectedProfileId = null))
        }
        assertThrows(IllegalArgumentException::class.java) {
            MonitoringCodec.encode(
                MonitoringDocument(
                    profiles = listOf(MonitoringProfile("profile-1", "General")),
                    selectedProfileId = "other",
                ),
            )
        }
    }
}
