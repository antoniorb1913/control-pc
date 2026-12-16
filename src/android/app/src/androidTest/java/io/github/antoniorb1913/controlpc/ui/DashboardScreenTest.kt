package io.github.antoniorb1913.controlpc.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.antoniorb1913.controlpc.dashboard.DashboardGroup
import io.github.antoniorb1913.controlpc.dashboard.DashboardMetric
import io.github.antoniorb1913.controlpc.dashboard.DashboardMetricKind
import io.github.antoniorb1913.controlpc.dashboard.DashboardMetricState
import io.github.antoniorb1913.controlpc.telemetry.TelemetryConnectionState
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DashboardScreenTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun showsSectionsAndOpensSettings() {
        var settingsOpened = false

        setDashboardContent(state = connectedState(), onOpenSettings = { settingsOpened = true })

        composeTestRule.onNodeWithText("MONITORIZACIÓN").assertIsDisplayed()
        composeTestRule.onNodeWithText("TRANSFERENCIA").assertIsDisplayed()
        composeTestRule.onNodeWithText("LIMPIEZA").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Ajustes").performClick()
        composeTestRule.runOnIdle { assertTrue(settingsOpened) }
    }

    @Test
    fun showsLiveCpuAndGpuTemperatures() {
        setDashboardContent(state = connectedState())

        composeTestRule.onNodeWithText("En vivo").assertIsDisplayed()
        composeTestRule.onNodeWithText("CPU").assertIsDisplayed()
        composeTestRule.onNodeWithText("GPU").assertIsDisplayed()
        composeTestRule.onNodeWithText("47").assertIsDisplayed()
        composeTestRule.onNodeWithText("53").assertIsDisplayed()
    }

    @Test
    fun showsReconnectingStateWhenConnectionIsLost() {
        val state =
            connectedState().copy(
                connection = TelemetryConnectionState.Reconnecting(2),
            )

        setDashboardContent(state = state)

        composeTestRule.onNodeWithText("Reconectando…").assertIsDisplayed()
        composeTestRule.onNodeWithText("Sin datos en vivo").assertIsDisplayed()
    }

    private fun connectedState(): ControlPcUiState =
        ControlPcUiState(
            loaded = true,
            connection = TelemetryConnectionState.Connected("Control PC"),
            sensorCount = 2,
            telemetryStatus =
                TelemetryServiceStatusUi(
                    availability = TelemetryServiceAvailabilityUi.Available,
                    message = "",
                ),
            dashboardGroups =
                listOf(
                    group("cpu", 47.0),
                    group("gpu_nvidia", 53.0),
                ),
        )

    private fun group(
        id: String,
        temperature: Double,
    ): DashboardGroup =
        DashboardGroup(
            id = id,
            metrics =
                listOf(
                    DashboardMetric(
                        sensorId = "$id-temp",
                        kind = DashboardMetricKind.Temperature,
                        value = temperature,
                        unit = "°C",
                        state = DashboardMetricState.Ok,
                    ),
                ),
        )

    private fun setDashboardContent(
        state: ControlPcUiState,
        onOpenSettings: () -> Unit = {},
    ) {
        composeTestRule.setContent {
            ControlPcTheme {
                DashboardScreen(
                    state = state,
                    onOpenMonitoring = {},
                    onOpenTransfers = {},
                    onOpenCleanup = {},
                    onOpenSettings = onOpenSettings,
                    onRequestLocalNetwork = {},
                    onOpenAppSettings = {},
                    onDismissMessage = {},
                )
            }
        }
    }
}
