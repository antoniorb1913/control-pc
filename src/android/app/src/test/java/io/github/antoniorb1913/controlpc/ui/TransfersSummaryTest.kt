package io.github.antoniorb1913.controlpc.ui

import io.github.antoniorb1913.controlpc.files.DownloadTask
import io.github.antoniorb1913.controlpc.files.DownloadTaskStatus
import io.github.antoniorb1913.controlpc.files.FilesUiState
import io.github.antoniorb1913.controlpc.files.RecentTransfersState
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
}
