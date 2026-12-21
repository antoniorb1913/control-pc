package io.github.antoniorb1913.controlpc.files

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class TransferQueueCodecTest {
    @Test
    fun roundTripsUploadTasks() {
        val tasks =
            listOf(
                uploadTask(id = "task-1", status = UploadTaskStatus.Uploading, transferredBytes = 4),
                uploadTask(
                    id = "task-2",
                    status = UploadTaskStatus.Conflict,
                    failure = FilesFailure(FilesFailureKind.Conflict),
                ),
            )

        val encoded = TransferQueueCodec.encode(TEST_DEVICE_ID, tasks)
        val decoded = TransferQueueCodec.decode(encoded)

        assertEquals(TEST_DEVICE_ID, decoded.deviceId)
        assertEquals(tasks, decoded.uploads)
        assertEquals("docs/a.txt", decoded.uploads.first().targetPath)
    }

    @Test
    fun rejectsInvalidTasksAndCorruptQueues() {
        assertThrows(IllegalArgumentException::class.java) {
            TransferQueueCodec.encode(
                TEST_DEVICE_ID,
                listOf(uploadTask(transferredBytes = 20)),
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            TransferQueueCodec.decode("no es json")
        }
    }

    @Test
    fun picksAFreeDownloadNameWithoutLosingTheExtension() {
        val existing = setOf("foto.jpg", "foto (1).jpg", "notas")

        assertEquals("foto (2).jpg", uniqueDownloadName("foto.jpg") { candidate -> candidate in existing })
        assertEquals("notas (1)", uniqueDownloadName("notas") { candidate -> candidate in existing })
        assertEquals("libre.txt", uniqueDownloadName("libre.txt") { candidate -> candidate in existing })
        assertEquals("nuevo", uniqueDownloadName("nuevo") { candidate -> candidate in existing })
    }

    private fun uploadTask(
        id: String = "task-1",
        status: UploadTaskStatus = UploadTaskStatus.Queued,
        transferredBytes: Long = 0,
        failure: FilesFailure? = null,
    ): UploadTask =
        UploadTask(
            id = id,
            uri = "content://pruebas/$id",
            displayName = "a.txt",
            sizeBytes = 8,
            rootId = TEST_ROOT_ID,
            rootName = "Descargas",
            directoryPath = "docs",
            chunkBytes = 4,
            sha256 = sha256Hex(ByteArray(8)),
            uploadId = if (status == UploadTaskStatus.Conflict) null else "up-$id",
            transferredBytes = transferredBytes,
            status = status,
            failure = failure,
        )
}
