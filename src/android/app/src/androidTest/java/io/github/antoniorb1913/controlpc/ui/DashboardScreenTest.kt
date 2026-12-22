package io.github.antoniorb1913.controlpc.ui

import android.os.SystemClock
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.antoniorb1913.controlpc.dashboard.DashboardGroup
import io.github.antoniorb1913.controlpc.dashboard.DashboardMetric
import io.github.antoniorb1913.controlpc.dashboard.DashboardMetricKind
import io.github.antoniorb1913.controlpc.dashboard.DashboardMetricState
import io.github.antoniorb1913.controlpc.dashboard.DashboardVolume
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
    fun showsBrandAndAccessibleSections() {
        setDashboardContent(state = connectedState())

        composeTestRule.onNodeWithText("MonitorPro").assertIsDisplayed()
        composeTestRule.onNodeWithText("Rendimiento en tus manos").assertIsDisplayed()
        composeTestRule.onNodeWithText("Monitorización").assertIsDisplayed()
        composeTestRule.onNodeWithText("Transferencia").assertIsDisplayed()
        composeTestRule.onNodeWithText("Limpieza").assertIsDisplayed()
    }

    @Test
    fun showsLiveCpuMemoryAndStorageSummary() {
        setDashboardContent(state = connectedState())

        composeTestRule.onNodeWithText("En vivo").assertIsDisplayed()
        composeTestRule.onNodeWithText("Todo en perfecto estado").assertIsDisplayed()
        composeTestRule.onNodeWithText("CPU").assertIsDisplayed()
        composeTestRule.onNodeWithText("RAM").assertIsDisplayed()
        composeTestRule.onNodeWithText("Almacenamiento").assertIsDisplayed()
        composeTestRule.onNodeWithText("34%").assertIsDisplayed()
        composeTestRule.onNodeWithText("67%").assertIsDisplayed()
        composeTestRule.onNodeWithText("72%").assertIsDisplayed()
        composeTestRule.onNodeWithText("Datos de hace", substring = true).assertIsDisplayed()
    }

    @Test
    fun opensSettingsAndEachSection() {
        var settingsOpened = false
        var monitoringOpened = false
        var transfersOpened = false
        var cleanupOpened = false

        setDashboardContent(
            state = connectedState(),
            onOpenSettings = { settingsOpened = true },
            onOpenMonitoring = { monitoringOpened = true },
            onOpenTransfers = { transfersOpened = true },
            onOpenCleanup = { cleanupOpened = true },
        )

        composeTestRule.onNodeWithContentDescription("Ajustes").performClick()
        composeTestRule.onNodeWithTag("dashboard-monitoring-card").performClick()
        composeTestRule.onNodeWithTag("dashboard-transfers-card").performClick()
        composeTestRule.onNodeWithTag("dashboard-cleanup-card").performClick()

        composeTestRule.runOnIdle {
            assertTrue(settingsOpened)
            assertTrue(monitoringOpened)
            assertTrue(transfersOpened)
            assertTrue(cleanupOpened)
        }
    }

    @Test
    fun settingsButtonHasAccessibleTouchTarget() {
        setDashboardContent(state = connectedState())

        composeTestRule
            .onNodeWithContentDescription("Ajustes")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun reportsHighLoadWhenAnyResourceReachesNinetyPercent() {
        setDashboardContent(
            state =
                connectedState().copy(
                    dashboardGroups =
                        listOf(
                            usageGroup("CPU", 93.0),
                            usageGroup("memory", 51.0),
                        ),
                ),
        )

        composeTestRule.onNodeWithText("Carga elevada").assertIsDisplayed()
        composeTestRule.onNodeWithText("93%").assertIsDisplayed()
    }

    @Test
    fun reportsPartialDataWhenAMetricIsMissing() {
        setDashboardContent(
            state =
                connectedState().copy(
                    dashboardGroups = listOf(usageGroup("CPU", 34.0)),
                ),
        )

        composeTestRule.onNodeWithText("Datos parciales").assertIsDisplayed()
    }

    @Test
    fun reportsStaleDataWhenTelemetryStopsArriving() {
        setDashboardContent(
            state =
                connectedState().copy(
                    lastTelemetryReceivedAtElapsedMillis =
                        SystemClock.elapsedRealtime() - STALE_TELEMETRY_MILLIS,
                ),
        )

        composeTestRule.onNodeWithText("Datos atrasados").assertIsDisplayed()
        composeTestRule.onNodeWithText("Sin datos").assertIsDisplayed()
        composeTestRule.onNodeWithText("Última lectura hace", substring = true).assertIsDisplayed()
    }

    @Test
    fun showsNoLiveDataWhenConnectionIsReconnecting() {
        val state =
            connectedState().copy(
                connection = TelemetryConnectionState.Reconnecting(2),
            )

        setDashboardContent(state = state)

        composeTestRule.onNodeWithText("Reconectando…").assertIsDisplayed()
        composeTestRule.onNodeWithText("Sin datos en vivo").assertIsDisplayed()
    }

    @Test
    fun hasNoManualRefreshBar() {
        setDashboardContent(state = connectedState())

        composeTestRule.onNodeWithText("Actualizar").assertDoesNotExist()
    }

    private fun connectedState(): ControlPcUiState =
        ControlPcUiState(
            loaded = true,
            connection = TelemetryConnectionState.Connected("Control PC"),
            sensorCount = 2,
            lastTelemetryReceivedAtElapsedMillis = SystemClock.elapsedRealtime(),
            telemetryStatus =
                TelemetryServiceStatusUi(
                    availability = TelemetryServiceAvailabilityUi.Available,
                    message = "",
                ),
            dashboardGroups =
                listOf(
                    usageGroup("CPU", 34.4),
                    usageGroup("memory", 66.6),
                ),
            dashboardVolumes = listOf(volume("C:", 71.6f)),
        )

    private fun usageGroup(
        id: String,
        usage: Double,
    ): DashboardGroup =
        DashboardGroup(
            id = id,
            metrics =
                listOf(
                    DashboardMetric(
                        sensorId = "$id-usage",
                        kind = DashboardMetricKind.Usage,
                        value = usage,
                        unit = "%",
                        state = DashboardMetricState.Ok,
                    ),
                ),
        )

    private fun volume(
        letter: String,
        usedPercent: Float,
    ): DashboardVolume =
        DashboardVolume(
            id = "volume:$letter",
            driveLetter = letter,
            label = "Disco",
            fileSystem = "NTFS",
            usedBytes = 0,
            freeBytes = 0,
            totalBytes = 0,
            usedPercent = usedPercent,
            temperature = null,
        )

    private fun setDashboardContent(
        state: ControlPcUiState,
        onOpenSettings: () -> Unit = {},
        onOpenMonitoring: () -> Unit = {},
        onOpenTransfers: () -> Unit = {},
        onOpenCleanup: () -> Unit = {},
    ) {
        composeTestRule.setContent {
            ControlPcTheme {
                DashboardScreen(
                    state = state,
                    onOpenMonitoring = onOpenMonitoring,
                    onOpenTransfers = onOpenTransfers,
                    onOpenCleanup = onOpenCleanup,
                    onOpenSettings = onOpenSettings,
                    onRequestLocalNetwork = {},
                    onOpenAppSettings = {},
                    onDismissMessage = {},
                )
            }
        }
    }

    private companion object {
        const val STALE_TELEMETRY_MILLIS = 10_000L
    }
}
