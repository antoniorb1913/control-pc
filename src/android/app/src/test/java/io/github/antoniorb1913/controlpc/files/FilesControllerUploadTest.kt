package io.github.antoniorb1913.controlpc.files

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream

@OptIn(ExperimentalCoroutinesApi::class)
class FilesControllerUploadTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun uploadsQueuedFileByChunksToCompletion() =
        runTest {
            val fileStore = FakeTransferFileStore(temporaryFolder.newFolder())
            val queueStore = FakeTransferQueueStore()
            val api = FakeFilesApi()
            val bytes = "abcdefgh".toByteArray()
            val uri = "content://pruebas/a.txt"
            fileStore.addSource(uri, "a.txt", bytes)

            val received = ByteArrayOutputStream()
            api.createUploadHandler = { request ->
                remoteTransfer(
                    id = "up1",
                    status = FileTransferStatus.InProgress,
                    totalBytes = request.sizeBytes,
                    transferredBytes = 0,
                    sha256 = request.sha256,
                )
            }
            api.uploadChunkHandler = { uploadId, _, totalBytes, data ->
                received.write(data)
                val transferred = received.size().toLong()
                remoteTransfer(
                    id = uploadId,
                    status = uploadStatus(transferred, totalBytes),
                    totalBytes = totalBytes,
                    transferredBytes = transferred,
                    sha256 = sha256Hex(bytes),
                )
            }

            val controller = filesController(api, fileStore, queueStore)
            controller.setPairing(testPairing())
            advanceUntilIdle()

            controller.handle(TransfersAction.PrepareUpload(listOf(uri)))
            advanceUntilIdle()
            var browser = requireNotNull(controller.state.value.browser)
            assertEquals(BrowserMode.UploadDestination, browser.mode)
            assertEquals(1, browser.pendingUploads.size)
            assertTrue(browser.loaded)
            assertEquals(listOf(uri), fileStore.persistedPermissions)

            controller.handle(TransfersAction.OpenRoot(testRoot()))
            advanceUntilIdle()
            controller.handle(TransfersAction.EnqueueUploads)
            advanceUntilIdle()

            assertTrue(
                controller.state.value.uploads
                    .isEmpty(),
            )
            assertTrue(queueStore.uploads.isEmpty())
            assertEquals(bytes.toList(), received.toByteArray().toList())
            val create = api.createCalls.single()
            assertEquals("a.txt", create.path)
            assertEquals(sha256Hex(bytes), create.sha256)
            assertFalse(create.overwrite)
            assertEquals(listOf(0L, 4L), api.chunkCalls.map { it.start })
            assertEquals(listOf(4, 4), api.chunkCalls.map { it.bytes.size })
            assertTrue(api.getUploadCalls.isEmpty())
        }

    @Test
    fun attachesFilesToOpenUploadBrowserAndClosesIt() =
        runTest {
            val fileStore = FakeTransferFileStore(temporaryFolder.newFolder())
            val queueStore = FakeTransferQueueStore()
            val api = FakeFilesApi()
            val uri = "content://pruebas/a.txt"
            fileStore.addSource(uri, "a.txt", "abcd".toByteArray())
            val controller = filesController(api, fileStore, queueStore)
            controller.setPairing(testPairing())
            advanceUntilIdle()

            controller.handle(TransfersAction.OpenUploadBrowser)
            advanceUntilIdle()
            controller.handle(TransfersAction.OpenRoot(testRoot()))
            advanceUntilIdle()
            controller.handle(TransfersAction.PrepareUpload(listOf(uri)))
            advanceUntilIdle()

            val browser = requireNotNull(controller.state.value.browser)
            assertEquals(BrowserMode.UploadDestination, browser.mode)
            assertEquals(testRoot(), browser.currentRoot)
            assertEquals(listOf(uri), browser.pendingUploads.map { upload -> upload.uri })
            assertTrue(browser.loaded)

            controller.handle(TransfersAction.CloseBrowser)
            advanceUntilIdle()
            assertNull(controller.state.value.browser)
        }

    @Test
    fun reportsLocalFileErrorWhenSelectionCannotBeRead() =
        runTest {
            val api = FakeFilesApi()
            val controller =
                filesController(
                    api = api,
                    fileStore = FakeTransferFileStore(temporaryFolder.newFolder()),
                    queueStore = FakeTransferQueueStore(),
                )
            controller.setPairing(testPairing())
            advanceUntilIdle()

            controller.handle(TransfersAction.PrepareUpload(listOf("content://desconocido/a.txt")))
            advanceUntilIdle()

            assertNull(controller.state.value.browser)
            assertEquals(
                FilesFailureKind.LocalFile,
                controller.state.value.error
                    ?.kind,
            )
        }

    @Test
    @Suppress("LongMethod")
    fun resumesStoredUploadFromServerOffsetAfterRestart() =
        runTest {
            val fileStore = FakeTransferFileStore(temporaryFolder.newFolder())
            val queueStore = FakeTransferQueueStore()
            val api = FakeFilesApi()
            val bytes = "abcdefgh".toByteArray()
            val sha256 = sha256Hex(bytes)
            val uri = "content://pruebas/a.txt"
            fileStore.addSource(uri, "a.txt", bytes)
            queueStore.save(
                TEST_DEVICE_ID,
                listOf(
                    UploadTask(
                        id = "task-1",
                        uri = uri,
                        displayName = "a.txt",
                        sizeBytes = bytes.size.toLong(),
                        rootId = TEST_ROOT_ID,
                        rootName = "Descargas",
                        directoryPath = "",
                        chunkBytes = 4,
                        sha256 = sha256,
                        uploadId = "up1",
                        transferredBytes = 0,
                        status = UploadTaskStatus.Uploading,
                    ),
                ),
            )

            api.getUploadHandler = { uploadId ->
                remoteTransfer(
                    id = uploadId,
                    status = FileTransferStatus.InProgress,
                    totalBytes = bytes.size.toLong(),
                    transferredBytes = 2,
                    sha256 = sha256,
                )
            }
            api.uploadChunkHandler = { uploadId, start, totalBytes, data ->
                val transferred = start + data.size.toLong()
                remoteTransfer(
                    id = uploadId,
                    status = uploadStatus(transferred, totalBytes),
                    totalBytes = totalBytes,
                    transferredBytes = transferred,
                    sha256 = sha256,
                )
            }

            val controller = filesController(api, fileStore, queueStore)
            controller.setPairing(testPairing())
            advanceUntilIdle()

            assertTrue(
                controller.state.value.uploads
                    .isEmpty(),
            )
            assertTrue(queueStore.uploads.isEmpty())
            assertTrue(api.createCalls.isEmpty())
            assertEquals(listOf("up1"), api.getUploadCalls)
            assertEquals(listOf(2L, 6L), api.chunkCalls.map { it.start })
            assertEquals(
                bytes.copyOfRange(2, bytes.size).toList(),
                api.chunkCalls.flatMap { chunk -> chunk.bytes.toList() },
            )
            assertEquals(1, fileStore.openInputCalls)
        }

    @Test
    @Suppress("LongMethod")
    fun pausesOnNetworkFailureAndResumesOnRetry() =
        runTest {
            val fileStore = FakeTransferFileStore(temporaryFolder.newFolder())
            val queueStore = FakeTransferQueueStore()
            val api = FakeFilesApi()
            val bytes = "abcdefgh".toByteArray()
            val sha256 = sha256Hex(bytes)
            val uri = "content://pruebas/a.txt"
            fileStore.addSource(uri, "a.txt", bytes)
            api.createUploadHandler = { request ->
                remoteTransfer(
                    id = "up1",
                    status = FileTransferStatus.InProgress,
                    totalBytes = request.sizeBytes,
                    transferredBytes = 0,
                    sha256 = request.sha256,
                )
            }
            var chunkCalls = 0
            api.uploadChunkHandler = { uploadId, _, totalBytes, _ ->
                chunkCalls += 1
                if (chunkCalls == 1) {
                    remoteTransfer(
                        id = uploadId,
                        status = FileTransferStatus.InProgress,
                        totalBytes = totalBytes,
                        transferredBytes = 4,
                        sha256 = sha256,
                    )
                } else {
                    throw FilesApiException(FilesFailure(FilesFailureKind.Network))
                }
            }

            val controller = filesController(api, fileStore, queueStore)
            controller.setPairing(testPairing())
            advanceUntilIdle()
            uploadSelectedFile(controller, uri)

            val paused =
                controller.state.value.uploads
                    .single()
            assertEquals(UploadTaskStatus.Paused, paused.status)
            assertEquals(FilesFailureKind.Network, paused.failure?.kind)
            assertEquals("up1", paused.uploadId)
            assertEquals(4, paused.transferredBytes)

            api.getUploadHandler = { uploadId ->
                remoteTransfer(
                    id = uploadId,
                    status = FileTransferStatus.InProgress,
                    totalBytes = bytes.size.toLong(),
                    transferredBytes = 4,
                    sha256 = sha256,
                )
            }
            api.uploadChunkHandler = { uploadId, start, totalBytes, data ->
                remoteTransfer(
                    id = uploadId,
                    status = FileTransferStatus.Completed,
                    totalBytes = totalBytes,
                    transferredBytes = start + data.size,
                    sha256 = sha256,
                )
            }

            controller.handle(TransfersAction.RetryUpload(paused.id))
            advanceUntilIdle()

            assertTrue(
                controller.state.value.uploads
                    .isEmpty(),
            )
            assertEquals(listOf("up1"), api.getUploadCalls)
            assertEquals("up1", api.chunkCalls.last().uploadId)
            assertEquals(4L, api.chunkCalls.last().start)
            assertEquals(
                "efgh",
                api.chunkCalls
                    .last()
                    .bytes
                    .toString(Charsets.UTF_8),
            )
        }

    @Test
    fun marksConflictAndAllowsOverwrite() =
        runTest {
            val fileStore = FakeTransferFileStore(temporaryFolder.newFolder())
            val queueStore = FakeTransferQueueStore()
            val api = FakeFilesApi()
            val bytes = "abcd".toByteArray()
            val uri = "content://pruebas/a.txt"
            fileStore.addSource(uri, "a.txt", bytes)
            var createCalls = 0
            api.createUploadHandler = { request ->
                createCalls += 1
                if (createCalls == 1) {
                    throw FilesApiException(FilesFailure(FilesFailureKind.Conflict, "file_conflict"))
                }
                remoteTransfer(
                    id = "up1",
                    status = FileTransferStatus.InProgress,
                    totalBytes = request.sizeBytes,
                    transferredBytes = 0,
                    sha256 = request.sha256,
                )
            }
            api.uploadChunkHandler = { uploadId, _, totalBytes, data ->
                remoteTransfer(
                    id = uploadId,
                    status = FileTransferStatus.Completed,
                    totalBytes = totalBytes,
                    transferredBytes = data.size.toLong(),
                    sha256 = sha256Hex(bytes),
                )
            }

            val controller = filesController(api, fileStore, queueStore)
            controller.setPairing(testPairing())
            advanceUntilIdle()
            uploadSelectedFile(controller, uri)

            val conflict =
                controller.state.value.uploads
                    .single()
            assertEquals(UploadTaskStatus.Conflict, conflict.status)
            assertEquals("file_conflict", conflict.failure?.code)
            assertEquals(1, api.createCalls.size)

            controller.handle(TransfersAction.OverwriteUpload(conflict.id))
            advanceUntilIdle()

            assertTrue(
                controller.state.value.uploads
                    .isEmpty(),
            )
            assertEquals(2, api.createCalls.size)
            assertFalse(api.createCalls.first().overwrite)
            assertTrue(api.createCalls.last().overwrite)
        }

    private fun TestScope.uploadSelectedFile(
        controller: FilesController,
        uri: String,
    ) {
        controller.handle(TransfersAction.PrepareUpload(listOf(uri)))
        advanceUntilIdle()
        controller.handle(TransfersAction.OpenRoot(testRoot()))
        advanceUntilIdle()
        controller.handle(TransfersAction.EnqueueUploads)
        advanceUntilIdle()
    }
}
