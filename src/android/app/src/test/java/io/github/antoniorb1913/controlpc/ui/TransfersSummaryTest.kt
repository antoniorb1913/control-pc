package io.github.antoniorb1913.controlpc.ui

import io.github.antoniorb1913.controlpc.files.DownloadTask
import io.github.antoniorb1913.controlpc.files.DownloadTaskStatus
import io.github.antoniorb1913.controlpc.files.FileTransferDirection
import io.github.antoniorb1913.controlpc.files.FileTransferStatus
import io.github.antoniorb1913.controlpc.files.FilesFailure
import io.github.antoniorb1913.controlpc.files.FilesFailureKind
import io.github.antoniorb1913.controlpc.files.FilesUiState
import io.github.antoniorb1913.controlpc.files.RecentTransfersState
import io.github.antoniorb1913.controlpc.files.RemoteFileTransfer
import io.github.antoniorb1913.controlpc.files.UploadTask
import io.github.antoniorb1913.controlpc.files.UploadTaskStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TransfersSummaryTest {
    @Test
    fun selectsActiveUploadAndCountsQueuedAndAttention() {
        val queued = uploadTask(id = "queued", status = UploadTaskStatus.Queued)
        val paused = uploadTask(id = "paused", status = UploadTaskStatus.Paused)
        val active =
            uploadTask(
                id = "active",
                status = UploadTaskStatus.Uploading,
                transferredBytes = 4,
            )
        val conflict = uploadTask(id = "conflict", status = UploadTaskStatus.Conflict)
        val state =
            baseState().copy(
                uploads = listOf(queued, paused, active, conflict),
                downloads = listOf(downloadTask(status = DownloadTaskStatus.Downloading)),
            )

        assertEquals(ActiveTransfer.Upload(active), state.primaryActiveTransfer())
        assertEquals(1, state.queuedUploadCount())
        assertEquals(2, state.attentionTaskCount())
        val activeUpload = state.primaryActiveTransfer() as ActiveTransfer.Upload
        assertEquals(0.5f, activeUpload.progressFractionOrNull() ?: -1f, 0.001f)
        assertEquals(50, activeUpload.progressPercentOrNull())
    }

    @Test
    fun selectsActiveDownloadWhenNoUploadIsRunning() {
        val activeDownload = downloadTask(status = DownloadTaskStatus.Downloading)
        val state =
            baseState().copy(
                uploads = listOf(uploadTask(id = "queued", status = UploadTaskStatus.Queued)),
                downloads = listOf(activeDownload),
            )

        assertEquals(ActiveTransfer.Download(activeDownload), state.primaryActiveTransfer())
        assertEquals(50, state.primaryActiveTransfer()?.progressPercentOrNull())

        val failedDownload = downloadTask(status = DownloadTaskStatus.Failed)
        val failedState = baseState().copy(downloads = listOf(failedDownload))
        assertNull(failedState.primaryActiveTransfer())
        assertEquals(1, failedState.attentionTaskCount())
    }

    @Test
    fun dashboardStatusShowsPermissionAttentionActivityHistoryAndEmptyStates() {
        val active = uploadTask(id = "active", status = UploadTaskStatus.Uploading)
        val conflict = uploadTask(id = "conflict", status = UploadTaskStatus.Conflict)
        val transfer = remoteTransfer(id = "latest")
        val loadedEmpty = baseState()

        assertEquals(
            DashboardTransferStatus.PermissionRequired,
            loadedEmpty.copy(hasFilesPermission = false).dashboardTransferStatus(),
        )
        assertEquals(
            DashboardTransferStatus.NeedsAttention(1),
            loadedEmpty.copy(uploads = listOf(active, conflict)).dashboardTransferStatus(),
        )
        assertEquals(
            DashboardTransferStatus.Active(ActiveTransfer.Upload(active)),
            loadedEmpty.copy(uploads = listOf(active)).dashboardTransferStatus(),
        )
        assertEquals(
            DashboardTransferStatus.Unavailable,
            loadedEmpty
                .copy(recent = RecentTransfersState(error = FilesFailure(FilesFailureKind.Network)))
                .dashboardTransferStatus(),
        )
        assertEquals(
            DashboardTransferStatus.Loading,
            loadedEmpty.copy(recent = RecentTransfersState(loaded = false)).dashboardTransferStatus(),
        )
        assertEquals(
            DashboardTransferStatus.Latest(transfer),
            loadedEmpty
                .copy(recent = RecentTransfersState(loaded = true, transfers = listOf(transfer)))
                .dashboardTransferStatus(),
        )
        assertEquals(DashboardTransferStatus.Empty, loadedEmpty.dashboardTransferStatus())
    }

    @Test
    fun latestTransferUsesMostRecentUpdate() {
        val older = remoteTransfer(id = "older", updatedAtUtcMillis = 1_000L)
        val newer = remoteTransfer(id = "newer", updatedAtUtcMillis = 5_000L)
        val state =
            baseState().copy(
                recent =
                    RecentTransfersState(
                        loaded = true,
                        transfers = listOf(newer, older),
                    ),
            )

        assertEquals(newer, state.latestRecentTransfer())
    }

    private fun baseState(): FilesUiState =
        FilesUiState(
            hasFilesPermission = true,
            networkAvailable = true,
            recent = RecentTransfersState(loaded = true),
        )

    private fun uploadTask(
        id: String,
        status: UploadTaskStatus,
        transferredBytes: Long = 0,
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
        )

    private fun downloadTask(status: DownloadTaskStatus): DownloadTask =
        DownloadTask(
            id = "download-1",
            rootId = "root-1",
            rootName = "Descargas",
            remotePath = "docs/b.bin",
            displayName = "b.bin",
            transferredBytes = 3,
            totalBytes = 6,
            status = status,
        )

    private fun remoteTransfer(
        id: String,
        updatedAtUtcMillis: Long = 2_000L,
    ): RemoteFileTransfer =
        RemoteFileTransfer(
            id = id,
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
            updatedAtUtcMillis = updatedAtUtcMillis,
            completedAtUtcMillis = updatedAtUtcMillis,
        )
}
