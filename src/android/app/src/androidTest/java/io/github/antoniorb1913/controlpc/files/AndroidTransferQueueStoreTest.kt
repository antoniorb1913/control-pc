package io.github.antoniorb1913.controlpc.files

import android.content.Context
import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

@RunWith(AndroidJUnit4::class)
class AndroidTransferQueueStoreTest {
    private lateinit var context: Context
    private lateinit var store: AndroidTransferQueueStore

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE).edit(commit = true) { clear() }
        store = AndroidTransferQueueStore(context, PREFERENCES_NAME)
    }

    @After
    fun tearDown() {
        context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE).edit(commit = true) { clear() }
    }

    @Test
    fun persistsTasksAndOnlyClearsTheRequestedDevice() =
        runBlocking {
            val tasks = listOf(uploadTask(id = "task-1", status = UploadTaskStatus.Uploading, transferredBytes = 4))

            store.save("device-a", tasks)
            assertEquals(tasks, AndroidTransferQueueStore(context, PREFERENCES_NAME).load("device-a"))

            assertEquals(emptyList<UploadTask>(), store.load("device-b"))
            assertNull(sharedPreferences().getString(KEY_QUEUE, null))

            store.save("device-a", tasks)
            store.clear("device-b")
            assertEquals(tasks, store.load("device-a"))

            store.clear("device-a")
            assertNull(sharedPreferences().getString(KEY_QUEUE, null))
        }

    @Test
    fun removesACorruptQueueAndReportsIt() {
        sharedPreferences().edit(commit = true) { putString(KEY_QUEUE, "no es una cola") }

        assertThrows(IOException::class.java) {
            runBlocking { store.load("device-a") }
        }
        assertNull(sharedPreferences().getString(KEY_QUEUE, null))
    }

    private fun sharedPreferences() = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    private fun uploadTask(
        id: String,
        status: UploadTaskStatus,
        transferredBytes: Long,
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
            uploadId = "upload-1",
            transferredBytes = transferredBytes,
            status = status,
        )

    private companion object {
        const val PREFERENCES_NAME = "controlpc_files_store_test"
        const val KEY_QUEUE = "uploads"
    }
}
