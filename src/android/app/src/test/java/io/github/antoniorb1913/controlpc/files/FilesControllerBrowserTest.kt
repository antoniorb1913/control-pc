package io.github.antoniorb1913.controlpc.files

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class FilesControllerBrowserTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    @Suppress("LongMethod")
    fun browsesFoldersDeletesAndNavigatesBack() =
        runTest {
            val fileStore = FakeTransferFileStore(temporaryFolder.newFolder())
            val queueStore = FakeTransferQueueStore()
            val api = FakeFilesApi()
            val folder = remoteEntry(name = "docs", path = "docs", kind = RemoteEntryKind.Directory)
            val first = remoteEntry(name = "a.txt", path = "docs/a.txt", sizeBytes = 4)
            val second = remoteEntry(name = "b.txt", path = "docs/b.txt", sizeBytes = 4)
            api.listings["$TEST_ROOT_ID:"] = FileListing(TEST_ROOT_ID, "", listOf(folder))
            api.listings["$TEST_ROOT_ID:docs"] = FileListing(TEST_ROOT_ID, "docs", listOf(first, second))

            val controller = filesController(api, fileStore, queueStore)
            controller.setPairing(testPairing())
            advanceUntilIdle()

            controller.handle(TransfersAction.OpenDownloadBrowser)
            advanceUntilIdle()
            var browser = requireNotNull(controller.state.value.browser)
            assertEquals(BrowserMode.Download, browser.mode)
            assertEquals(listOf(testRoot()), browser.roots)
            assertTrue(browser.loaded)

            controller.handle(TransfersAction.OpenRoot(testRoot()))
            advanceUntilIdle()
            browser = requireNotNull(controller.state.value.browser)
            assertEquals(testRoot(), browser.currentRoot)
            assertEquals("", browser.path)
            assertEquals(listOf(folder), browser.entries)
            assertTrue(browser.loaded)

            controller.handle(TransfersAction.OpenDirectory(folder))
            advanceUntilIdle()
            browser = requireNotNull(controller.state.value.browser)
            assertEquals("docs", browser.path)
            assertEquals(listOf(first, second), browser.entries)

            controller.handle(TransfersAction.DeleteEntry(first))
            advanceUntilIdle()
            assertEquals(listOf(TEST_ROOT_ID to "docs/a.txt"), api.deleted)
            browser = requireNotNull(controller.state.value.browser)
            assertEquals(listOf(second), browser.entries)
            assertNull(browser.deletingPath)
            assertNull(controller.state.value.error)

            api.deleteFailure = FilesFailure(FilesFailureKind.Conflict, "file_conflict")
            controller.handle(TransfersAction.DeleteEntry(second))
            advanceUntilIdle()
            assertEquals(
                FilesFailureKind.Conflict,
                controller.state.value.error
                    ?.kind,
            )
            browser = requireNotNull(controller.state.value.browser)
            assertEquals(listOf(second), browser.entries)
            assertNull(browser.deletingPath)

            controller.handle(TransfersAction.NavigateBrowserBack)
            advanceUntilIdle()
            browser = requireNotNull(controller.state.value.browser)
            assertEquals(testRoot(), browser.currentRoot)
            assertEquals("", browser.path)
            assertEquals(listOf(folder), browser.entries)

            controller.handle(TransfersAction.NavigateBrowserBack)
            advanceUntilIdle()
            browser = requireNotNull(controller.state.value.browser)
            assertNull(browser.currentRoot)
            assertEquals("", browser.path)
            assertTrue(browser.entries.isEmpty())

            controller.handle(TransfersAction.NavigateBrowserBack)
            advanceUntilIdle()
            assertNull(controller.state.value.browser)
        }

    @Test
    fun showsRootErrorAndRecoversOnRetry() =
        runTest {
            val api = FakeFilesApi()
            api.rootsFailure = FilesFailure(FilesFailureKind.Network)
            val controller =
                filesController(
                    api = api,
                    fileStore = FakeTransferFileStore(temporaryFolder.newFolder()),
                    queueStore = FakeTransferQueueStore(),
                )
            controller.setPairing(testPairing())
            advanceUntilIdle()

            controller.handle(TransfersAction.OpenDownloadBrowser)
            advanceUntilIdle()
            var browser = requireNotNull(controller.state.value.browser)
            assertFalse(browser.loaded)
            assertFalse(browser.loading)
            assertEquals(FilesFailureKind.Network, browser.error?.kind)

            api.rootsFailure = null
            controller.handle(TransfersAction.RefreshBrowser)
            advanceUntilIdle()
            browser = requireNotNull(controller.state.value.browser)
            assertTrue(browser.loaded)
            assertNull(browser.error)
            assertEquals(listOf(testRoot()), browser.roots)
        }

    @Test
    fun historyRequiresFilesPermissionAndKeepsTransfersOnFailure() =
        runTest {
            val api = FakeFilesApi()
            val fileStore = FakeTransferFileStore(temporaryFolder.newFolder())
            val queueStore = FakeTransferQueueStore()

            val withoutFiles = filesController(api, fileStore, queueStore)
            withoutFiles.setPairing(testPairing(permissions = setOf("monitor")))
            advanceUntilIdle()
            withoutFiles.handle(TransfersAction.RefreshRecent)
            advanceUntilIdle()
            assertFalse(withoutFiles.state.value.hasFilesPermission)
            assertEquals(
                FilesFailureKind.FilePermissionRequired,
                withoutFiles.state.value.error
                    ?.kind,
            )

            api.transfers = listOf(remoteTransfer(id = "transfer-1", direction = FileTransferDirection.Download))
            val controller = filesController(api, fileStore, queueStore)
            controller.setPairing(testPairing())
            advanceUntilIdle()
            controller.handle(TransfersAction.RefreshRecent)
            advanceUntilIdle()
            assertTrue(controller.state.value.recent.loaded)
            assertEquals(
                listOf("transfer-1"),
                controller.state.value.recent.transfers
                    .map { it.id },
            )

            api.transfersFailure = FilesFailure(FilesFailureKind.Network)
            controller.handle(TransfersAction.RefreshRecent)
            advanceUntilIdle()
            assertEquals(
                FilesFailureKind.Network,
                controller.state.value.recent.error
                    ?.kind,
            )
            assertEquals(
                listOf("transfer-1"),
                controller.state.value.recent.transfers
                    .map { it.id },
            )
        }
}
