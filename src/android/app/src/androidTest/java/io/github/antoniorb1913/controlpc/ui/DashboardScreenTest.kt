package io.github.antoniorb1913.controlpc.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.antoniorb1913.controlpc.cleanup.CleanupCategory
import io.github.antoniorb1913.controlpc.cleanup.CleanupPreview
import io.github.antoniorb1913.controlpc.cleanup.CleanupUiState
import io.github.antoniorb1913.controlpc.dashboard.DashboardGroup
import io.github.antoniorb1913.controlpc.dashboard.DashboardMetric
import io.github.antoniorb1913.controlpc.dashboard.DashboardMetricKind
import io.github.antoniorb1913.controlpc.dashboard.DashboardMetricState
import io.github.antoniorb1913.controlpc.files.FileTransferDirection
import io.github.antoniorb1913.controlpc.files.FileTransferStatus
import io.github.antoniorb1913.controlpc.files.FilesFailure
import io.github.antoniorb1913.controlpc.files.FilesFailureKind
import io.github.antoniorb1913.controlpc.files.FilesUiState
import io.github.antoniorb1913.controlpc.files.RecentTransfersState
import io.github.antoniorb1913.controlpc.files.RemoteFileTransfer
import io.github.antoniorb1913.controlpc.files.UploadTask
import io.github.antoniorb1913.controlpc.files.UploadTaskStatus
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
        composeTestRule.onNodeWithText("Sin transferencias todavía").assertIsDisplayed()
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

    @Test
    fun showsActiveUploadProgressInTransfersCard() {
        val active =
            uploadTask(
                id = "upload-1",
                status = UploadTaskStatus.Uploading,
                transferredBytes = 4,
            )
        val queued = uploadTask(id = "upload-2", status = UploadTaskStatus.Queued)

        setDashboardContent(
            state = connectedState(),
            filesState = dashboardFilesState(uploads = listOf(active, queued)),
        )

        composeTestRule.onNodeWithText("Subiendo…").assertIsDisplayed()
        composeTestRule.onNodeWithText("50 %").assertIsDisplayed()
        composeTestRule.onNodeWithText("4 B de 8 B").assertIsDisplayed()
        composeTestRule.onNodeWithText("1 en cola").assertIsDisplayed()
    }

    @Test
    fun attentionIsShownBeforeAnActiveTransfer() {
        val active =
            uploadTask(
                id = "upload-1",
                status = UploadTaskStatus.Uploading,
                transferredBytes = 4,
            )
        val conflict =
            uploadTask(
                id = "upload-2",
                status = UploadTaskStatus.Conflict,
                failure = FilesFailure(FilesFailureKind.Conflict, "file_conflict"),
            )

        setDashboardContent(
            state = connectedState(),
            filesState = dashboardFilesState(uploads = listOf(active, conflict)),
        )

        composeTestRule.onNodeWithText("1 transferencia necesita atención").assertIsDisplayed()
        composeTestRule.onNodeWithText("Conflicto, pausa o error").assertIsDisplayed()
        composeTestRule.onNodeWithText("Subiendo…").assertDoesNotExist()
    }

    @Test
    fun showsLatestTransferWhenNothingIsActive() {
        val transfer = remoteTransfer()

        setDashboardContent(
            state = connectedState(),
            filesState =
                dashboardFilesState(
                    recent =
                        RecentTransfersState(
                            loaded = true,
                            transfers = listOf(transfer),
                        ),
                ),
        )

        composeTestRule.onNodeWithText("Última descarga").assertIsDisplayed()
        composeTestRule.onNodeWithText(transfer.name).assertIsDisplayed()
        composeTestRule.onNodeWithText("Completada").assertIsDisplayed()
        composeTestRule.onNodeWithText("8 B").assertIsDisplayed()
    }

    @Test
    fun clickingTransfersCardStillOpensTransfers() {
        var transfersOpened = false

        setDashboardContent(
            state = connectedState(),
            onOpenTransfers = { transfersOpened = true },
        )

        composeTestRule.onNodeWithTag("dashboard-transfers-card").performClick()
        composeTestRule.runOnIdle { assertTrue(transfersOpened) }
    }

    @Test
    fun showsCleanupSizeAndOpensCleanup() {
        var cleanupOpened = false

        setDashboardContent(
            state = connectedState(),
            onOpenCleanup = { cleanupOpened = true },
        )

        composeTestRule.onNodeWithText("1 GB").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dashboard-cleanup-card").performClick()
        composeTestRule.runOnIdle { assertTrue(cleanupOpened) }
    }

    @Test
    fun showsCleanupPermissionStateOnCard() {
        setDashboardContent(
            state = connectedState(),
            cleanupState = CleanupUiState(hasCleanupPermission = false),
        )

        composeTestRule.onNodeWithText("Sin permiso").assertIsDisplayed()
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

    private fun dashboardFilesState(
        uploads: List<UploadTask> = emptyList(),
        recent: RecentTransfersState = RecentTransfersState(loaded = true),
    ): FilesUiState =
        FilesUiState(
            hasFilesPermission = true,
            networkAvailable = true,
            recent = recent,
            uploads = uploads,
        )

    private fun dashboardCleanupState(): CleanupUiState =
        CleanupUiState(
            hasCleanupPermission = true,
            networkAvailable = true,
            loaded = true,
            preview =
                CleanupPreview(
                    confirmationToken = "token-1",
                    expiresAtUtcMillis = 1_800_000_000_000L,
                    categories =
                        listOf(
                            CleanupCategory(
                                id = "downloads",
                                name = "Descargas",
                                available = true,
                                files = 1,
                                bytes = 1_073_741_824,
                                unavailableReason = null,
                            ),
                        ),
                ),
        )

    private fun uploadTask(
        id: String,
        status: UploadTaskStatus,
        transferredBytes: Long = 0,
        failure: FilesFailure? = null,
    ): UploadTask =
        UploadTask(
            id = id,
            uri = "content://pruebas/a.txt",
            displayName = "a.txt",
            sizeBytes = 8,
            rootId = "root-1",
            rootName = "Descargas",
            directoryPath = "docs",
            chunkBytes = 4,
            sha256 = null,
            uploadId = null,
            transferredBytes = transferredBytes,
            status = status,
            failure = failure,
        )

    private fun remoteTransfer(): RemoteFileTransfer =
        RemoteFileTransfer(
            id = "recent-1",
            rootId = "root-1",
            path = "docs/a.txt",
            name = "a.txt",
            direction = FileTransferDirection.Download,
            status = FileTransferStatus.Completed,
            totalBytes = 8,
            transferredBytes = 8,
            sha256 = null,
            errorCode = null,
            createdAtUtcMillis = 1_000L,
            updatedAtUtcMillis = 2_000L,
            completedAtUtcMillis = 2_000L,
        )

    private fun setDashboardContent(
        state: ControlPcUiState,
        filesState: FilesUiState = dashboardFilesState(),
        cleanupState: CleanupUiState = dashboardCleanupState(),
        onOpenSettings: () -> Unit = {},
        onOpenTransfers: () -> Unit = {},
        onOpenCleanup: () -> Unit = {},
    ) {
        composeTestRule.setContent {
            ControlPcTheme {
                DashboardScreen(
                    state = state,
                    filesState = filesState,
                    cleanupState = cleanupState,
                    onOpenMonitoring = {},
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
}
