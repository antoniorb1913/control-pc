package io.github.antoniorb1913.controlpc.files

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class FilesControllerDownloadTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun retriesDownloadFromPartialFileWithRange() =
        runTest {
            val fileStore = FakeTransferFileStore(temporaryFolder.newFolder())
            val api = FakeFilesApi()
            val bytes = "abcdef".toByteArray()
            val totalBytes = bytes.size.toLong()
            val file = remoteEntry(name = "a.bin", path = "a.bin", sizeBytes = bytes.size.toLong())
            api.listings["$TEST_ROOT_ID:"] = FileListing(TEST_ROOT_ID, "", listOf(file))

            var attempts = 0
            api.downloadHandler = { _, _, offset, sink ->
                attempts += 1
                if (attempts == 1) {
                    sink.onResponse(FilesDownloadResponse(statusCode = 200, offset = 0, totalBytes = totalBytes))
                    sink.write("abc".toByteArray(), 3)
                    throw FilesApiException(FilesFailure(FilesFailureKind.Network))
                }
                sink.onResponse(FilesDownloadResponse(statusCode = 206, offset = offset, totalBytes = totalBytes))
                sink.write("def".toByteArray(), 3)
            }

            val controller = filesController(api, fileStore, FakeTransferQueueStore())
            controller.setPairing(testPairing())
            advanceUntilIdle()
            controller.handle(TransfersAction.OpenDownloadBrowser)
            advanceUntilIdle()
            controller.handle(TransfersAction.OpenRoot(testRoot()))
            advanceUntilIdle()
            controller.handle(TransfersAction.StartDownloads(listOf(file)))
            advanceUntilIdle()

            var download =
                controller.state.value.downloads
                    .single()
            assertEquals(DownloadTaskStatus.Failed, download.status)
            assertEquals(FilesFailureKind.Network, download.failure?.kind)
            assertNull(fileStore.published)
            assertNull(controller.state.value.browser)

            controller.handle(TransfersAction.RetryDownload(download.id))
            advanceUntilIdle()

            download =
                controller.state.value.downloads
                    .single()
            assertEquals(DownloadTaskStatus.Completed, download.status)
            assertEquals("a.bin", download.savedName)
            assertEquals(true, download.publicDownloads)
            assertEquals(bytes.size.toLong(), download.transferredBytes)
            assertEquals(bytes.size.toLong(), download.totalBytes)
            assertEquals(bytes.toList(), fileStore.publishedBytes?.toList())
            assertEquals(listOf(0L, 3L), api.downloadCalls.map { it.offset })
        }

    @Test
    fun startsMultipleDownloadsTogether() =
        runTest {
            val fileStore = FakeTransferFileStore(temporaryFolder.newFolder())
            val api = FakeFilesApi()
            val first = remoteEntry(name = "a.bin", path = "a.bin", sizeBytes = 4)
            val second = remoteEntry(name = "b.bin", path = "b.bin", sizeBytes = 3)
            api.listings["$TEST_ROOT_ID:"] = FileListing(TEST_ROOT_ID, "", listOf(first, second))
            val firstGate = CompletableDeferred<Unit>()
            val secondGate = CompletableDeferred<Unit>()
            val started = mutableListOf<String>()
            api.downloadHandler = { _, path, _, sink ->
                started += path
                when (path) {
                    "a.bin" -> firstGate.await()
                    "b.bin" -> secondGate.await()
                }
                val bytes = if (path == "a.bin") "abcd".toByteArray() else "xyz".toByteArray()
                sink.onResponse(
                    FilesDownloadResponse(
                        statusCode = 200,
                        offset = 0,
                        totalBytes = bytes.size.toLong(),
                    ),
                )
                sink.write(bytes, bytes.size)
            }

            val controller = filesController(api, fileStore, FakeTransferQueueStore())
            controller.setPairing(testPairing())
            advanceUntilIdle()
            controller.handle(TransfersAction.OpenDownloadBrowser)
            advanceUntilIdle()
            controller.handle(TransfersAction.OpenRoot(testRoot()))
            advanceUntilIdle()
            controller.handle(TransfersAction.StartDownloads(listOf(first, second)))
            advanceUntilIdle()

            assertEquals(setOf("a.bin", "b.bin"), started.toSet())
            assertEquals(2, api.downloadCalls.size)
            assertEquals(
                listOf(DownloadTaskStatus.Starting, DownloadTaskStatus.Starting),
                controller.state.value.downloads
                    .map { it.status },
            )

            firstGate.complete(Unit)
            secondGate.complete(Unit)
            advanceUntilIdle()

            assertEquals(
                listOf(DownloadTaskStatus.Completed, DownloadTaskStatus.Completed),
                controller.state.value.downloads
                    .map { it.status },
            )
            val byPath =
                controller.state.value.downloads
                    .associateBy { it.remotePath }
            assertEquals(4L, byPath.getValue("a.bin").transferredBytes)
            assertEquals(3L, byPath.getValue("b.bin").transferredBytes)
        }
}
