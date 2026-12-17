package io.github.antoniorb1913.controlpc.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.antoniorb1913.controlpc.history.HistoryFailureKind
import io.github.antoniorb1913.controlpc.history.HistoryPoint
import io.github.antoniorb1913.controlpc.history.HistoryRange
import io.github.antoniorb1913.controlpc.history.HistorySeries
import io.github.antoniorb1913.controlpc.history.HistoryUiState
import io.github.antoniorb1913.controlpc.monitoring.MonitoringChart
import io.github.antoniorb1913.controlpc.monitoring.MonitoringChartType
import io.github.antoniorb1913.controlpc.monitoring.MonitoringProfile
import io.github.antoniorb1913.controlpc.protocol.v1.SensorDescriptor
import io.github.antoniorb1913.controlpc.telemetry.TelemetryData
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant

@RunWith(AndroidJUnit4::class)
class HistoryScreenTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun showsLoadingStateRangeOptionsAndBack() {
        var selectedRange: HistoryRange? = null
        var backPressed = false

        setHistoryContent(
            profile = profile(),
            historyState =
                HistoryUiState(
                    loaded = true,
                    loading = true,
                    profileId = PROFILE_ID,
                ),
            onRangeSelected = { range -> selectedRange = range },
            onBack = { backPressed = true },
        )

        composeTestRule.onNodeWithText("Historial").assertIsDisplayed()
        composeTestRule.onNodeWithText("Perfil: General").assertIsDisplayed()
        composeTestRule.onNodeWithText("Cargando historial…").assertIsDisplayed()
        composeTestRule.onNodeWithTag("history-range-1h").assertIsDisplayed().assertIsSelected()
        composeTestRule.onNodeWithTag("history-range-24h").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("history-back").performClick()

        composeTestRule.runOnIdle {
            assertEquals(HistoryRange.TwentyFourHours, selectedRange)
            assertTrue(backPressed)
        }
    }

    @Test
    fun showsErrorStateAndRetries() {
        var retried = false

        setHistoryContent(
            profile = profile(),
            historyState =
                HistoryUiState(
                    loaded = true,
                    profileId = PROFILE_ID,
                    failure = HistoryFailureKind.Network,
                ),
            onRetry = { retried = true },
        )

        composeTestRule
            .onNodeWithText("No se pudo conectar con el PC. Comprueba que está abierto y en la misma red local.")
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("history-retry").performClick()
        composeTestRule.runOnIdle { assertTrue(retried) }
    }

    @Test
    fun showsEmptyRangeState() {
        setHistoryContent(
            profile = profile(),
            historyState =
                HistoryUiState(
                    loaded = true,
                    profileId = PROFILE_ID,
                    series = mapOf(SENSOR_ID to emptySeries()),
                ),
        )

        composeTestRule.onNodeWithTag("history-empty").assertIsDisplayed()
        composeTestRule.onNodeWithText("Sin datos en este rango").assertIsDisplayed()
        composeTestRule
            .onNodeWithText("El PC no tiene historial guardado para el periodo seleccionado.")
            .assertIsDisplayed()
    }

    @Test
    fun showsEmptyProfileState() {
        setHistoryContent(
            profile = profile(charts = emptyList()),
            historyState = HistoryUiState(loaded = true, profileId = PROFILE_ID),
        )

        composeTestRule.onNodeWithTag("history-empty-profile").assertIsDisplayed()
        composeTestRule.onNodeWithText("Sin gráficos en este perfil").assertIsDisplayed()
        composeTestRule.onNodeWithTag("history-range-1h").assertDoesNotExist()
    }

    @Test
    fun showsChartWithCachedWarningAndChangesRange() {
        var selectedRange: HistoryRange? = null

        setHistoryContent(
            profile = profile(),
            historyState =
                HistoryUiState(
                    loaded = true,
                    profileId = PROFILE_ID,
                    series = mapOf(SENSOR_ID to series()),
                    failure = HistoryFailureKind.Network,
                    usingCache = true,
                ),
            onRangeSelected = { range -> selectedRange = range },
        )

        composeTestRule.onNodeWithTag("history-chart-chart-1").assertExists()
        composeTestRule.onNodeWithTag("history-chart-plot-chart-1").assertExists()
        composeTestRule.onNodeWithText("CPU temp").assertIsDisplayed()
        composeTestRule.onNodeWithText("50 °C").assertIsDisplayed()
        composeTestRule.onNodeWithText("mín. 40 °C").assertExists()
        composeTestRule.onNodeWithText("máx. 60 °C").assertExists()
        composeTestRule
            .onNodeWithText("Se muestran los últimos datos guardados en el móvil.")
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("history-range-7d").performClick()

        composeTestRule.runOnIdle {
            assertEquals(HistoryRange.SevenDays, selectedRange)
        }
    }

    private fun setHistoryContent(
        profile: MonitoringProfile?,
        historyState: HistoryUiState,
        onRangeSelected: (HistoryRange) -> Unit = {},
        onRetry: () -> Unit = {},
        onBack: () -> Unit = {},
    ) {
        composeTestRule.setContent {
            ControlPcTheme {
                HistoryScreen(
                    state =
                        ControlPcUiState(
                            loaded = true,
                            telemetryData = TelemetryData(sensors = listOf(cpuSensor())),
                        ),
                    profile = profile,
                    historyState = historyState,
                    onRangeSelected = onRangeSelected,
                    onRetry = onRetry,
                    onBack = onBack,
                )
            }
        }
    }

    private fun profile(charts: List<MonitoringChart> = listOf(chart())): MonitoringProfile =
        MonitoringProfile(
            id = PROFILE_ID,
            name = "General",
            charts = charts,
        )

    private fun chart(): MonitoringChart =
        MonitoringChart(
            id = "chart-1",
            sensorId = SENSOR_ID,
            type = MonitoringChartType.Line,
        )

    private fun series(): HistorySeries =
        HistorySeries(
            sensorId = SENSOR_ID,
            fromUtcMillis = FROM_MILLIS,
            toUtcMillis = TO_MILLIS,
            resolutionSeconds = 60,
            fetchedAtMillis = TO_MILLIS,
            points =
                listOf(
                    HistoryPoint(
                        startUtcMillis = FROM_MILLIS + 60_000L,
                        minimum = 40.0,
                        maximum = 42.0,
                        average = 41.0,
                        sampleCount = 60,
                    ),
                    HistoryPoint(
                        startUtcMillis = FROM_MILLIS + 120_000L,
                        minimum = 44.0,
                        maximum = 60.0,
                        average = 50.0,
                        sampleCount = 60,
                    ),
                ),
        )

    private fun emptySeries(): HistorySeries = series().copy(points = emptyList())

    private fun cpuSensor(): SensorDescriptor =
        SensorDescriptor
            .newBuilder()
            .setId(SENSOR_ID)
            .setName("CPU temp")
            .setUnit("°C")
            .setSensorType("Temperature")
            .setHardwareId("cpu")
            .setHardwareName("CPU")
            .setHardwareGroup("cpu")
            .build()

    private companion object {
        const val PROFILE_ID = "profile-1"
        const val SENSOR_ID = "cpu-temp"
        val FROM_MILLIS: Long = Instant.parse("2026-12-17T13:00:00Z").toEpochMilli()
        val TO_MILLIS: Long = Instant.parse("2026-12-17T14:00:00Z").toEpochMilli()
    }
}
