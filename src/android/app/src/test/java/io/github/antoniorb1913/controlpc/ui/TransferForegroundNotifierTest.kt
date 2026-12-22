package io.github.antoniorb1913.controlpc.ui

import io.github.antoniorb1913.controlpc.files.DownloadTask
import io.github.antoniorb1913.controlpc.files.DownloadTaskStatus
import io.github.antoniorb1913.controlpc.files.FileTransferDirection
import io.github.antoniorb1913.controlpc.files.FilesUiState
import io.github.antoniorb1913.controlpc.files.RecentTransfersState
import io.github.antoniorb1913.controlpc.files.TransferForegroundContent
import io.github.antoniorb1913.controlpc.files.UploadTask
import io.github.antoniorb1913.controlpc.files.UploadTaskStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TransferForegroundNotifierTest {
    @Test
    fun mapsActiveUploadWithProgressAndQueueCount() {
        val state =
            baseState().copy(
                uploads =
                    listOf(
                        uploadTask("active", UploadTaskStatus.Uploading, transferredBytes = 4),
                        uploadTask("queued", UploadTaskStatus.Queued),
                    ),
            )

        val content = requireNotNull(state.transferForegroundContent())

        assertEquals("upload:active", content.taskKey)
        assertEquals(FileTransferDirection.Upload, content.direction)
        assertEquals("a.txt", content.displayName)
        assertEquals(50, content.progressPercent)
        assertEquals(1, content.queuedUploadCount)
    }

    @Test
    fun mapsActiveDownloadWithoutQueueCount() {
        val state =
            baseState().copy(
                uploads = listOf(uploadTask("queued", UploadTaskStatus.Queued)),
                downloads = listOf(downloadTask(DownloadTaskStatus.Downloading)),
            )

        val content = requireNotNull(state.transferForegroundContent())

        assertEquals("download:download-1", content.taskKey)
        assertEquals(FileTransferDirection.Download, content.direction)
        assertEquals(50, content.progressPercent)
        assertEquals(0, content.queuedUploadCount)
    }

    @Test
    fun returnsNoForegroundContentWithoutActiveTransfer() {
        val state =
            baseState().copy(
                uploads = listOf(uploadTask("queued", UploadTaskStatus.Queued)),
                downloads = listOf(downloadTask(DownloadTaskStatus.Failed)),
            )

        assertNull(state.transferForegroundContent())
    }

    @Test
    fun notifierStartsOnceAndStopsWhenTransferEnds() {
        val calls = mutableListOf<TransferForegroundContent?>()
        var starts = 0
        var stops = 0
        val notifier =
            TransferForegroundNotifier(
                publishContent = { calls.add(it) },
                startService = {
                    starts += 1
                    true
                },
                stopService = { stops += 1 },
            )
        val active = stateWithActiveUpload()
        val moreProgress =
            active.copy(
                uploads = listOf(uploadTask("active", UploadTaskStatus.Uploading, transferredBytes = 6)),
            )

        notifier.onState(active)
        notifier.onState(moreProgress)

        assertEquals(1, starts)
        assertEquals(0, stops)
        assertEquals(50, calls.first()?.progressPercent)
        assertEquals(75, calls.last()?.progressPercent)

        notifier.onState(baseState())

        assertEquals(1, stops)
        assertNull(calls.last())
    }

    @Test
    fun notifierRetriesOnlyAfterANewTransferWhenStartFails() {
        var starts = 0
        val notifier =
            TransferForegroundNotifier(
                publishContent = {},
                startService = {
                    starts += 1
                    false
                },
                stopService = {},
            )
        val active = stateWithActiveUpload()
        val moreProgress =
            active.copy(
                uploads = listOf(uploadTask("active", UploadTaskStatus.Uploading, transferredBytes = 6)),
            )

        notifier.onState(active)
        notifier.onState(moreProgress)
        assertEquals(1, starts)

        notifier.onState(baseState())
        notifier.onState(active)
        assertEquals(2, starts)
    }

    @Test
    fun stopClearsPublishedContentAndStopsOnlyOnce() {
        val calls = mutableListOf<TransferForegroundContent?>()
        var starts = 0
        var stops = 0
        val notifier =
            TransferForegroundNotifier(
                publishContent = { calls.add(it) },
                startService = {
                    starts += 1
                    true
                },
                stopService = { stops += 1 },
            )

        notifier.onState(stateWithActiveUpload())
        notifier.stop()
        notifier.stop()

        assertEquals(1, starts)
        assertEquals(1, stops)
        assertNotNull(calls.first())
        assertNull(calls.last())
    }

    @Test
    fun deliveryRemainsActiveUntilServiceIsStopped() {
        var running = false
        val notifier =
            TransferForegroundNotifier(
                publishContent = {},
                startService = {
                    running = true
                    true
                },
                stopService = { running = false },
            )

        notifier.onState(stateWithActiveUpload())
        assertTrue(running)
        notifier.onState(baseState())
        assertFalse(running)
    }

    private fun stateWithActiveUpload(): FilesUiState =
        baseState().copy(
            uploads = listOf(uploadTask("active", UploadTaskStatus.Uploading, transferredBytes = 4)),
        )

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
