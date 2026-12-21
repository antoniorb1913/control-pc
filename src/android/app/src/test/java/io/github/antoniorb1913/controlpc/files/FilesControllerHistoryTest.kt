package io.github.antoniorb1913.controlpc.files

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class FilesControllerHistoryTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun deletesAndClearsHistoryWithFeedback() =
        runTest {
            val api = FakeFilesApi()
            val fileStore = FakeTransferFileStore(temporaryFolder.newFolder())
            val queueStore = FakeTransferQueueStore()
            val controller = filesController(api, fileStore, queueStore)
            controller.setPairing(testPairing())
            advanceUntilIdle()
            api.transfers =
                listOf(
                    remoteTransfer(id = "done", status = FileTransferStatus.Completed),
                    remoteTransfer(id = "failed", status = FileTransferStatus.Failed),
                    remoteTransfer(id = "active", status = FileTransferStatus.InProgress),
                )

            controller.handle(TransfersAction.RefreshRecent)
            advanceUntilIdle()
            assertEquals(
                listOf("done", "failed", "active"),
                controller.state.value.recent.transfers
                    .map { transfer -> transfer.id },
            )

            controller.handle(TransfersAction.DeleteRecentTransfer("done"))
            advanceUntilIdle()
            assertEquals(listOf("done"), api.deletedTransferIds)
            assertFalse(controller.state.value.recent.mutating)
            assertEquals(
                listOf("failed", "active"),
                controller.state.value.recent.transfers
                    .map { transfer -> transfer.id },
            )

            controller.handle(TransfersAction.ClearRecentTransfers)
            advanceUntilIdle()
            assertEquals(1, api.clearTransfersCalls)
            assertEquals(
                listOf("active"),
                controller.state.value.recent.transfers
                    .map { transfer -> transfer.id },
            )

            api.clearTransfersFailure = FilesFailure(FilesFailureKind.Network)
            controller.handle(TransfersAction.ClearRecentTransfers)
            advanceUntilIdle()
            assertFalse(controller.state.value.recent.mutating)
            assertEquals(
                FilesFailureKind.Network,
                controller.state.value.recent.error
                    ?.kind,
            )
            assertEquals(
                listOf("active"),
                controller.state.value.recent.transfers
                    .map { transfer -> transfer.id },
            )
        }
}
