package io.github.antoniorb1913.controlpc.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.antoniorb1913.controlpc.files.BrowserMode
import io.github.antoniorb1913.controlpc.files.DownloadTask
import io.github.antoniorb1913.controlpc.files.DownloadTaskStatus
import io.github.antoniorb1913.controlpc.files.FileBrowserState
import io.github.antoniorb1913.controlpc.files.FileRoot
import io.github.antoniorb1913.controlpc.files.FileTransferDirection
import io.github.antoniorb1913.controlpc.files.FileTransferStatus
import io.github.antoniorb1913.controlpc.files.FilesFailure
import io.github.antoniorb1913.controlpc.files.FilesFailureKind
import io.github.antoniorb1913.controlpc.files.FilesUiState
import io.github.antoniorb1913.controlpc.files.PendingUpload
import io.github.antoniorb1913.controlpc.files.RecentTransfersState
import io.github.antoniorb1913.controlpc.files.RemoteEntry
import io.github.antoniorb1913.controlpc.files.RemoteEntryKind
import io.github.antoniorb1913.controlpc.files.RemoteFileTransfer
import io.github.antoniorb1913.controlpc.files.TransfersAction
import io.github.antoniorb1913.controlpc.files.UploadTask
import io.github.antoniorb1913.controlpc.files.UploadTaskStatus
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TransfersScreenTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun homeShowsTabsEmptyStateAndCallbacks() {
        val callbacks = ScreenCallbacks()
        render(
            state =
                homeState(
                    recent = RecentTransfersState(loaded = true),
                ),
            callbacks = callbacks,
        )

        composeTestRule.onNodeWithTag("transfers-progress-popup").assertDoesNotExist()
        composeTestRule.onNodeWithTag("transfers-back").assertIsDisplayed()
        composeTestRule.onNodeWithTag("transfers-tab-home").performClick()
        composeTestRule.onNodeWithTag("transfers-tab-download").performClick()
        composeTestRule.onNodeWithTag("transfers-tab-upload").performClick()
        scrollRecentTo("transfers-refresh-recent")
        composeTestRule.onNodeWithTag("transfers-refresh-recent").performClick()
        scrollRecentTo("transfers-recent-empty")
        composeTestRule
            .onNodeWithText("Todavía no hay transferencias con este PC.")
            .assertIsDisplayed()

        composeTestRule.runOnIdle {
            assertEquals(
                listOf(
                    TransfersAction.OpenDownloadBrowser,
                    TransfersAction.OpenUploadBrowser,
                    TransfersAction.RefreshRecent,
                ),
                callbacks.actions,
            )
        }
    }

    @Test
    fun homeShowsRecentLoadingState() {
        render(
            state = homeState(recent = RecentTransfersState(loading = true)),
            callbacks = ScreenCallbacks(),
        )

        scrollRecentTo("transfers-recent-loading")
        composeTestRule.onNodeWithText("Cargando transferencias…").assertIsDisplayed()
    }

    @Test
    fun modeTabsNavigateAndCloseBrowser() {
        val browser =
            FileBrowserState(
                mode = BrowserMode.Download,
                roots = listOf(root),
                maxUploadBytes = 1_000,
                maxChunkBytes = 4,
                loading = false,
                loaded = true,
            )
        val callbacks = ScreenCallbacks()
        render(
            state = homeState(browser = browser),
            callbacks = callbacks,
        )

        composeTestRule.onNodeWithTag("transfers-tab-download").performClick()
        composeTestRule.onNodeWithTag("transfers-tab-upload").performClick()
        composeTestRule.onNodeWithTag("transfers-tab-home").performClick()

        composeTestRule.runOnIdle {
            assertEquals(
                listOf(
                    TransfersAction.OpenUploadBrowser,
                    TransfersAction.CloseBrowser,
                ),
                callbacks.actions,
            )
        }
    }

    @Test
    fun missingFilePermissionExplainsHowToFixIt() {
        render(
            state = homeState(hasFilesPermission = false),
            callbacks = ScreenCallbacks(),
        )

        composeTestRule.onNodeWithTag("transfers-permission-missing").assertIsDisplayed()
        composeTestRule.onNodeWithText("Falta el permiso de archivos").assertIsDisplayed()
        composeTestRule.onNodeWithTag("transfers-navigation-rail").assertIsDisplayed()
        composeTestRule.onNodeWithTag("transfers-tab-download").assertIsDisplayed().assertIsNotEnabled()
    }

    @Test
    fun missingLocalNetworkPermissionOffersToRequestIt() {
        val callbacks = ScreenCallbacks()
        render(
            state = homeState(networkAvailable = false),
            callbacks = callbacks,
        )

        composeTestRule.onNodeWithTag("transfers-network-missing").assertIsDisplayed()
        composeTestRule.onNodeWithTag("transfers-request-local-network").performClick()
        composeTestRule.runOnIdle {
            assertTrue(callbacks.requestedLocalNetwork)
        }
    }

    @Test
    fun activeCardsShowProgressAndDispatchUploadAndDownloadActions() {
        val upload = uploadTask(id = "upload-1", status = UploadTaskStatus.Paused, transferredBytes = 4)
        val download = downloadTask(id = "download-1", status = DownloadTaskStatus.Failed, transferredBytes = 3)
        val callbacks = ScreenCallbacks()
        render(
            state = homeState(uploads = listOf(upload), downloads = listOf(download)),
            callbacks = callbacks,
        )

        scrollLocalTo("upload-card-upload-1")
        composeTestRule.onNodeWithText("4 B de 8 B").assertIsDisplayed()
        scrollLocalTo("upload-retry-upload-1")
        composeTestRule.onNodeWithTag("upload-retry-upload-1").performClick()
        scrollLocalTo("upload-remove-upload-1")
        composeTestRule.onNodeWithTag("upload-remove-upload-1").performClick()
        scrollLocalTo("download-card-download-1")
        composeTestRule.onNodeWithText("3 B de 6 B").assertIsDisplayed()
        scrollLocalTo("download-retry-download-1")
        composeTestRule.onNodeWithTag("download-retry-download-1").performClick()
        composeTestRule.onNodeWithTag("download-remove-download-1").performClick()

        composeTestRule.runOnIdle {
            assertEquals(
                listOf(
                    TransfersAction.RetryUpload("upload-1"),
                    TransfersAction.RemoveUpload("upload-1"),
                    TransfersAction.RetryDownload("download-1"),
                    TransfersAction.DismissDownload("download-1"),
                ),
                callbacks.actions,
            )
        }
    }

    @Test
    fun showsSeveralLocalDownloadsWithIndependentActions() {
        val first =
            downloadTask(
                id = "download-1",
                status = DownloadTaskStatus.Failed,
                transferredBytes = 3,
            )
        val second =
            downloadTask(
                id = "download-2",
                status = DownloadTaskStatus.Failed,
                transferredBytes = 4,
                displayName = "c.bin",
                remotePath = "docs/c.bin",
            )
        val callbacks = ScreenCallbacks()
        render(
            state = homeState(downloads = listOf(first, second)),
            callbacks = callbacks,
        )

        scrollLocalTo("download-card-download-1")
        composeTestRule.onNodeWithTag("download-card-download-1").assertIsDisplayed()
        scrollLocalTo("download-card-download-2")
        composeTestRule.onNodeWithTag("download-card-download-2").assertIsDisplayed()
        scrollLocalTo("download-retry-download-2")
        composeTestRule.onNodeWithTag("download-retry-download-2").performClick()
        composeTestRule.onNodeWithTag("download-remove-download-2").performClick()

        composeTestRule.runOnIdle {
            assertEquals(
                listOf(
                    TransfersAction.RetryDownload("download-2"),
                    TransfersAction.DismissDownload("download-2"),
                ),
                callbacks.actions,
            )
        }
    }

    @Test
    fun activeTransferShowsCenteredProgressPopup() {
        val upload =
            uploadTask(
                id = "upload-1",
                status = UploadTaskStatus.Uploading,
                transferredBytes = 4,
            )
        val queued = uploadTask(id = "upload-2", status = UploadTaskStatus.Queued)
        val callbacks = ScreenCallbacks()
        render(
            state =
                homeState(
                    uploads = listOf(upload, queued),
                    recent = RecentTransfersState(loaded = true),
                ),
            callbacks = callbacks,
        )

        composeTestRule.onNodeWithTag("transfers-progress-popup").assertIsDisplayed()
        composeTestRule.onNodeWithText("Transferencia en curso").assertIsDisplayed()
        composeTestRule.onNodeWithText("50 %").assertIsDisplayed()
        composeTestRule.onNodeWithText("1 en cola").assertIsDisplayed()
        composeTestRule.onNodeWithTag("transfers-progress-hide").assertIsDisplayed()
        composeTestRule.onNodeWithTag("transfers-floating-progress").assertDoesNotExist()

        composeTestRule.onNodeWithTag("transfers-tab-download").performTouchInput { click() }
        composeTestRule.waitForIdle()
        composeTestRule.runOnIdle {
            assertTrue(callbacks.actions.isEmpty())
        }

        Espresso.pressBack()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("transfers-progress-popup").assertDoesNotExist()
    }

    @Test
    fun progressPopupCancelsActiveUpload() {
        val upload =
            uploadTask(
                id = "upload-1",
                status = UploadTaskStatus.Uploading,
                transferredBytes = 4,
            )
        val callbacks = ScreenCallbacks()
        render(
            state = homeState(uploads = listOf(upload)),
            callbacks = callbacks,
        )

        composeTestRule.onNodeWithTag("transfers-progress-cancel").assertIsDisplayed().performClick()
        composeTestRule.runOnIdle {
            assertEquals(
                listOf(TransfersAction.RemoveUpload("upload-1")),
                callbacks.actions,
            )
        }
    }

    @Test
    fun progressPopupCancelsActiveDownload() {
        val download =
            downloadTask(
                id = "download-1",
                status = DownloadTaskStatus.Downloading,
                transferredBytes = 3,
            )
        val callbacks = ScreenCallbacks()
        render(
            state = homeState(downloads = listOf(download)),
            callbacks = callbacks,
        )

        composeTestRule.onNodeWithTag("transfers-progress-cancel").assertIsDisplayed().performClick()
        composeTestRule.runOnIdle {
            assertEquals(
                listOf(TransfersAction.DismissDownload("download-1")),
                callbacks.actions,
            )
        }
    }

    @Test
    fun hidingProgressPopupReturnsToTheTransferScreen() {
        val upload =
            uploadTask(
                id = "upload-1",
                status = UploadTaskStatus.Uploading,
                transferredBytes = 4,
            )
        val callbacks = ScreenCallbacks()
        render(
            state =
                homeState(
                    uploads = listOf(upload),
                    recent = RecentTransfersState(loaded = true),
                ),
            callbacks = callbacks,
        )

        composeTestRule.onNodeWithTag("transfers-progress-hide").performTouchInput { click() }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("transfers-progress-popup").assertDoesNotExist()
        composeTestRule.onNodeWithText("Cancelar").assertIsDisplayed()

        composeTestRule.onNodeWithTag("transfers-tab-download").performClick()
        composeTestRule.runOnIdle {
            assertEquals(
                listOf<TransfersAction>(TransfersAction.OpenDownloadBrowser),
                callbacks.actions,
            )
        }
    }

    @Test
    fun uploadConflictRequiresOverwriteConfirmation() {
        val conflict =
            uploadTask(
                id = "conflict-1",
                status = UploadTaskStatus.Conflict,
                failure = FilesFailure(FilesFailureKind.Conflict, "file_conflict"),
            )
        val callbacks = ScreenCallbacks()
        render(
            state = homeState(uploads = listOf(conflict)),
            callbacks = callbacks,
        )

        scrollLocalTo("upload-overwrite-conflict-1")
        composeTestRule.onNodeWithTag("upload-overwrite-conflict-1").performClick()
        composeTestRule.onNodeWithText("Ya existe un archivo").assertIsDisplayed()
        composeTestRule.onNodeWithTag("transfers-confirm-overwrite").performClick()

        composeTestRule.runOnIdle {
            assertEquals(listOf<TransfersAction>(TransfersAction.OverwriteUpload("conflict-1")), callbacks.actions)
        }
    }

    @Test
    fun recentTransferOpensDetailAndReturnsToHome() {
        val transfer = remoteTransfer()
        val callbacks = ScreenCallbacks()
        render(
            state =
                homeState(
                    recent =
                        RecentTransfersState(
                            loaded = true,
                            transfers = listOf(transfer),
                        ),
                ),
            callbacks = callbacks,
        )

        scrollRecentTo("recent-${transfer.id}")
        composeTestRule.onNodeWithTag("recent-${transfer.id}").performClick()
        composeTestRule.onNodeWithText("Detalle").assertIsDisplayed()
        composeTestRule.onNodeWithTag("transfers-detail").assertIsDisplayed()
        composeTestRule.onNodeWithText(transfer.name).assertIsDisplayed()

        composeTestRule.onNodeWithTag("transfers-back").performClick()
        composeTestRule.onNodeWithTag("transfers-tab-download").assertIsDisplayed()
        composeTestRule.runOnIdle {
            assertTrue(callbacks.actions.isEmpty())
        }
    }

    @Test
    fun recentErrorOffersRetry() {
        val callbacks = ScreenCallbacks()
        render(
            state =
                homeState(
                    recent =
                        RecentTransfersState(
                            error = FilesFailure(FilesFailureKind.Network),
                        ),
                ),
            callbacks = callbacks,
        )

        scrollRecentTo("transfers-recent-error")
        composeTestRule.onNodeWithTag("transfers-recent-error").assertIsDisplayed()
        composeTestRule.onNodeWithTag("transfers-failure-retry").performClick()
        composeTestRule.runOnIdle {
            assertEquals(listOf<TransfersAction>(TransfersAction.RefreshRecent), callbacks.actions)
        }
    }

    @Test
    fun clearHistoryRequiresConfirmation() {
        val callbacks = ScreenCallbacks()
        render(
            state =
                homeState(
                    recent =
                        RecentTransfersState(
                            loaded = true,
                            transfers = listOf(remoteTransfer()),
                        ),
                ),
            callbacks = callbacks,
        )

        scrollRecentTo("transfers-clear-recent")
        composeTestRule.onNodeWithTag("transfers-clear-recent").performClick()
        composeTestRule.onNodeWithText("¿Borrar el historial de transferencias?").assertIsDisplayed()
        composeTestRule.onNodeWithTag("transfers-confirm-clear-history").performClick()

        composeTestRule.runOnIdle {
            assertEquals(
                listOf<TransfersAction>(TransfersAction.ClearRecentTransfers),
                callbacks.actions,
            )
        }
    }

    @Test
    fun remoteDetailAllowsDeletingHistoryEntry() {
        val transfer = remoteTransfer()
        val callbacks = ScreenCallbacks()
        render(
            state =
                homeState(
                    recent =
                        RecentTransfersState(
                            loaded = true,
                            transfers = listOf(transfer),
                        ),
                ),
            callbacks = callbacks,
        )

        scrollRecentTo("recent-${transfer.id}")
        composeTestRule.onNodeWithTag("recent-${transfer.id}").performClick()
        composeTestRule.onNodeWithTag("transfers-navigation-rail").assertIsDisplayed()
        composeTestRule.onNodeWithTag("transfers-tab-home").assertIsDisplayed()
        composeTestRule
            .onNodeWithTag("transfers-detail")
            .performScrollToNode(hasTestTag("transfers-detail-delete-history"))
        composeTestRule.onNodeWithTag("transfers-detail-delete-history").performClick()
        composeTestRule.onNodeWithText("¿Borrar del historial?").assertIsDisplayed()
        composeTestRule.onNodeWithTag("transfers-confirm-delete-history").performClick()

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("transfers-tab-home").assertIsDisplayed()
        composeTestRule.runOnIdle {
            assertEquals(
                listOf<TransfersAction>(TransfersAction.DeleteRecentTransfer(transfer.id)),
                callbacks.actions,
            )
        }
    }

    @Test
    fun uploadBrowserShowsPendingFilesAndEnqueues() {
        val uploadBrowser =
            FileBrowserState(
                mode = BrowserMode.UploadDestination,
                pendingUploads =
                    listOf(
                        PendingUpload("content://pruebas/a.txt", "a.txt", 8),
                        PendingUpload("content://pruebas/b.txt", "b.txt", 4),
                    ),
                roots = listOf(root),
                maxUploadBytes = 1_000,
                maxChunkBytes = 4,
                currentRoot = root,
                path = "docs",
                entries = listOf(folderEntry(), fileEntry()),
                loading = false,
                loaded = true,
            )
        val callbacks = ScreenCallbacks()
        render(
            state = homeState(browser = uploadBrowser),
            callbacks = callbacks,
        )

        composeTestRule.onNodeWithText("Descargas › docs").assertIsDisplayed()
        composeTestRule.onNodeWithTag("transfers-tab-upload").assertIsDisplayed()
        composeTestRule.onNodeWithTag("transfers-browser-pick-files").performClick()
        composeTestRule.onNodeWithText("2 archivos seleccionados").assertIsDisplayed()
        composeTestRule.onNodeWithTag("transfers-browser-upload-here").performClick()

        composeTestRule.runOnIdle {
            assertEquals(listOf<TransfersAction>(TransfersAction.EnqueueUploads), callbacks.actions)
            assertTrue(callbacks.pickedFiles)
        }
    }

    @Test
    fun browserListsRootsAndOpensThem() {
        val browser =
            FileBrowserState(
                mode = BrowserMode.Download,
                roots = listOf(root, otherRoot),
                maxUploadBytes = 1_000,
                maxChunkBytes = 4,
                loading = false,
                loaded = true,
            )
        val callbacks = ScreenCallbacks()
        render(
            state = homeState(browser = browser),
            callbacks = callbacks,
        )

        composeTestRule.onNodeWithTag("transfers-tab-download").assertIsDisplayed()
        composeTestRule.onNodeWithText("Descargas").assertIsDisplayed()
        composeTestRule.onNodeWithTag("root-${otherRoot.id}").performClick()

        composeTestRule.runOnIdle {
            assertEquals(listOf<TransfersAction>(TransfersAction.OpenRoot(otherRoot)), callbacks.actions)
        }
    }

    @Test
    fun browserConfirmsDownloadAndDeleteActions() {
        val file = fileEntry()
        val folder = folderEntry()
        val browser =
            FileBrowserState(
                mode = BrowserMode.Download,
                roots = listOf(root),
                maxUploadBytes = 1_000,
                maxChunkBytes = 4,
                currentRoot = root,
                path = "docs",
                entries = listOf(folder, file),
                loading = false,
                loaded = true,
            )
        val callbacks = ScreenCallbacks()
        render(
            state = homeState(browser = browser),
            callbacks = callbacks,
        )

        scrollBrowserTo("entry-open-docs/sub")
        composeTestRule.onNodeWithTag("entry-open-docs/sub").performClick()
        scrollBrowserTo("entry-download-docs/a.txt")
        composeTestRule.onNodeWithTag("entry-download-docs/a.txt").performClick()
        scrollBrowserTo("entry-delete-docs/a.txt")
        composeTestRule.onNodeWithTag("entry-delete-docs/a.txt").performClick()
        composeTestRule.onNodeWithText("¿Mover a la papelera?").assertIsDisplayed()
        composeTestRule.onNodeWithTag("transfers-confirm-delete").performClick()

        composeTestRule.runOnIdle {
            assertEquals(
                listOf(
                    TransfersAction.OpenDirectory(folder),
                    TransfersAction.StartDownloads(listOf(file)),
                    TransfersAction.DeleteEntry(file),
                ),
                callbacks.actions,
            )
        }
    }

    @Test
    fun downloadBrowserAllowsSelectingSeveralFiles() {
        val first = fileEntry()
        val second = fileEntry(name = "b.txt", path = "docs/b.txt")
        val browser =
            FileBrowserState(
                mode = BrowserMode.Download,
                roots = listOf(root),
                maxUploadBytes = 1_000,
                maxChunkBytes = 4,
                currentRoot = root,
                path = "docs",
                entries = listOf(folderEntry(), first, second),
                loading = false,
                loaded = true,
            )
        val callbacks = ScreenCallbacks()
        render(
            state = homeState(browser = browser),
            callbacks = callbacks,
        )

        composeTestRule.onNodeWithTag("transfers-browser-select").performClick()
        composeTestRule.onNodeWithTag("transfers-browser-cancel-selection").assertIsDisplayed()
        composeTestRule.onNodeWithTag("transfers-browser-selection-bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("entry-download-docs/a.txt").assertDoesNotExist()
        scrollBrowserTo("entry-docs/a.txt")
        composeTestRule.onNodeWithTag("entry-docs/a.txt").performClick()
        scrollBrowserTo("entry-docs/b.txt")
        composeTestRule.onNodeWithTag("entry-docs/b.txt").performClick()
        composeTestRule.onNodeWithText("2 archivos seleccionados").assertIsDisplayed()
        composeTestRule
            .onNodeWithTag("transfers-browser-download-selected")
            .assertIsDisplayed()
            .performClick()

        composeTestRule.runOnIdle {
            assertEquals(
                listOf<TransfersAction>(TransfersAction.StartDownloads(listOf(first, second))),
                callbacks.actions,
            )
        }
    }

    @Test
    fun browserErrorOffersRetry() {
        val browser =
            FileBrowserState(
                mode = BrowserMode.Download,
                loading = false,
                loaded = false,
                error = FilesFailure(FilesFailureKind.Network),
            )
        val callbacks = ScreenCallbacks()
        render(
            state = homeState(browser = browser),
            callbacks = callbacks,
        )

        composeTestRule.onNodeWithTag("transfers-browser-error").assertIsDisplayed()
        composeTestRule.onNodeWithTag("transfers-failure-retry").performClick()
        composeTestRule.runOnIdle {
            assertEquals(listOf<TransfersAction>(TransfersAction.RefreshBrowser), callbacks.actions)
        }
    }

    private fun render(
        state: FilesUiState,
        callbacks: ScreenCallbacks,
    ) {
        composeTestRule.setContent {
            ControlPcTheme {
                TransfersScreen(
                    state = state,
                    onAction = { action -> callbacks.actions += action },
                    onPickFiles = { callbacks.pickedFiles = true },
                    onRequestLocalNetwork = { callbacks.requestedLocalNetwork = true },
                    onBack = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.runOnIdle {
            callbacks.actions.clear()
        }
    }

    private fun scrollLocalTo(tag: String) {
        val listTag =
            if (composeTestRule.onAllNodesWithTag("transfers-local-column").fetchSemanticsNodes().isNotEmpty()) {
                "transfers-local-column"
            } else {
                "transfers-home-list"
            }
        composeTestRule
            .onNodeWithTag(listTag)
            .performScrollToNode(hasTestTag(tag))
    }

    private fun scrollRecentTo(tag: String) {
        val listTag =
            if (composeTestRule.onAllNodesWithTag("transfers-recent-column").fetchSemanticsNodes().isNotEmpty()) {
                "transfers-recent-column"
            } else {
                "transfers-home-list"
            }
        composeTestRule
            .onNodeWithTag(listTag)
            .performScrollToNode(hasTestTag(tag))
    }

    private fun scrollBrowserTo(tag: String) {
        composeTestRule
            .onNodeWithTag("transfers-browser-list")
            .performScrollToNode(hasTestTag(tag))
    }

    private fun homeState(
        uploads: List<UploadTask> = emptyList(),
        downloads: List<DownloadTask> = emptyList(),
        recent: RecentTransfersState = RecentTransfersState(),
        browser: FileBrowserState? = null,
        hasFilesPermission: Boolean = true,
        networkAvailable: Boolean = true,
    ): FilesUiState =
        FilesUiState(
            hasFilesPermission = hasFilesPermission,
            networkAvailable = networkAvailable,
            recent = recent,
            uploads = uploads,
            downloads = downloads,
            browser = browser,
        )

    private fun uploadTask(
        id: String,
        status: UploadTaskStatus,
        transferredBytes: Long = 0,
        failure: FilesFailure? = FilesFailure(FilesFailureKind.Network),
    ): UploadTask =
        UploadTask(
            id = id,
            uri = "content://pruebas/a.txt",
            displayName = "a.txt",
            sizeBytes = 8,
            rootId = root.id,
            rootName = root.name,
            directoryPath = "docs",
            chunkBytes = 4,
            sha256 = null,
            uploadId = if (status == UploadTaskStatus.Conflict) null else "up-1",
            transferredBytes = transferredBytes,
            status = status,
            failure = failure,
        )

    private fun downloadTask(
        id: String,
        status: DownloadTaskStatus,
        transferredBytes: Long,
        displayName: String = "b.bin",
        remotePath: String = "docs/b.bin",
    ): DownloadTask =
        DownloadTask(
            id = id,
            rootId = root.id,
            rootName = root.name,
            remotePath = remotePath,
            displayName = displayName,
            transferredBytes = transferredBytes,
            totalBytes = 6,
            status = status,
            failure = FilesFailure(FilesFailureKind.Network),
        )

    private fun remoteTransfer(): RemoteFileTransfer =
        RemoteFileTransfer(
            id = "recent-1",
            rootId = root.id,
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

    private fun folderEntry(): RemoteEntry =
        RemoteEntry(
            name = "sub",
            path = "docs/sub",
            kind = RemoteEntryKind.Directory,
            sizeBytes = null,
            createdAtUtcMillis = 1_000L,
            modifiedAtUtcMillis = 2_000L,
        )

    private fun fileEntry(
        name: String = "a.txt",
        path: String = "docs/a.txt",
        sizeBytes: Long = 8,
    ): RemoteEntry =
        RemoteEntry(
            name = name,
            path = path,
            kind = RemoteEntryKind.File,
            sizeBytes = sizeBytes,
            createdAtUtcMillis = 1_000L,
            modifiedAtUtcMillis = 2_000L,
        )

    private class ScreenCallbacks {
        val actions: MutableList<TransfersAction> = mutableListOf()
        var pickedFiles: Boolean = false
        var requestedLocalNetwork: Boolean = false
    }

    private companion object {
        val root = FileRoot(id = "root-1", name = "Descargas", path = "Datos/Descargas")
        val otherRoot = FileRoot(id = "root-2", name = "Documentos", path = "Datos/Documentos")
    }
}
