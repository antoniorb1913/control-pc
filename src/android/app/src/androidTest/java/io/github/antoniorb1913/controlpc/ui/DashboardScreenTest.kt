package io.github.antoniorb1913.controlpc.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.antoniorb1913.controlpc.dashboard.DashboardCard
import io.github.antoniorb1913.controlpc.dashboard.DashboardCardType
import io.github.antoniorb1913.controlpc.dashboard.DashboardGroup
import io.github.antoniorb1913.controlpc.dashboard.DashboardLayout
import io.github.antoniorb1913.controlpc.dashboard.DashboardMetric
import io.github.antoniorb1913.controlpc.dashboard.DashboardMetricKind
import io.github.antoniorb1913.controlpc.dashboard.DashboardMetricState
import io.github.antoniorb1913.controlpc.dashboard.DashboardVolume
import io.github.antoniorb1913.controlpc.telemetry.TelemetryConnectionState
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DashboardScreenTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun showsGroupGaugesAndLiveConnection() {
        val state =
            ControlPcUiState(
                loaded = true,
                dashboardLayoutLoaded = true,
                dashboardLayout =
                    DashboardLayout(
                        listOf(DashboardCard(DashboardCardType.Group, "cpu")),
                    ),
                dashboardGroups =
                    listOf(
                        DashboardGroup(
                            id = "cpu",
                            metrics =
                                listOf(
                                    metric(DashboardMetricKind.Usage, 12.5, "%"),
                                    metric(DashboardMetricKind.Temperature, 47.0, "°C"),
                                ),
                        ),
                    ),
                connection = TelemetryConnectionState.Connected("Control PC"),
                sensorCount = 2,
                telemetryStatus =
                    TelemetryServiceStatusUi(
                        availability = TelemetryServiceAvailabilityUi.Available,
                        message = "",
                    ),
            )

        setDashboardContent(state)

        composeTestRule.onNodeWithText("CPU").assertIsDisplayed()
        composeTestRule.onNodeWithText("Uso").assertIsDisplayed()
        composeTestRule.onNodeWithText("Temp. máx.").assertIsDisplayed()
        composeTestRule.onNodeWithText("Conectado").assertIsDisplayed()
        composeTestRule.onNodeWithText("2 sensores").assertIsDisplayed()
    }

    @Test
    fun showsOfflineStateAndVolumeCard() {
        val state =
            ControlPcUiState(
                loaded = true,
                dashboardLayoutLoaded = true,
                dashboardLayout =
                    DashboardLayout(
                        listOf(DashboardCard(DashboardCardType.Volume, "volume:C:", wide = true)),
                    ),
                dashboardVolumes =
                    listOf(
                        DashboardVolume(
                            id = "volume:C:",
                            driveLetter = "C:",
                            label = "Sistema",
                            fileSystem = "NTFS",
                            usedBytes = 100L,
                            freeBytes = 200L,
                            totalBytes = 300L,
                            usedPercent = 33.3f,
                            temperature =
                                DashboardMetric(
                                    sensorId = "disk-temp",
                                    kind = DashboardMetricKind.Temperature,
                                    value = 45.0,
                                    unit = "°C",
                                    state = DashboardMetricState.Ok,
                                ),
                        ),
                    ),
                connection = TelemetryConnectionState.Reconnecting(2),
                sensorCount = 2,
                telemetryStatus =
                    TelemetryServiceStatusUi(
                        availability = TelemetryServiceAvailabilityUi.Available,
                        message = "",
                    ),
            )

        setDashboardContent(state)

        composeTestRule.onNodeWithText("Reconectando… (intento 2)").assertIsDisplayed()
        composeTestRule.onNodeWithText("C:").assertIsDisplayed()
        composeTestRule.onNodeWithText("Usado").assertIsDisplayed()
        composeTestRule.onNodeWithText("Sin datos en vivo").assertIsDisplayed()
    }

    private fun setDashboardContent(state: ControlPcUiState) {
        composeTestRule.setContent {
            ControlPcTheme {
                DashboardScreen(
                    state = state,
                    onOpenConnection = {},
                    onOpenCustomize = {},
                    onRequestLocalNetwork = {},
                    onOpenSettings = {},
                    onDismissMessage = {},
                )
            }
        }
    }

    private fun metric(
        kind: DashboardMetricKind,
        value: Double,
        unit: String,
    ): DashboardMetric =
        DashboardMetric(
            sensorId = "sensor-${kind.name}",
            kind = kind,
            value = value,
            unit = unit,
            state = DashboardMetricState.Ok,
        )
}
