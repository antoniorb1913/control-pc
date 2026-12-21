package io.github.antoniorb1913.controlpc.files

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException

@Serializable
internal enum class UploadTaskStatus {
    Queued,
    Hashing,
    Uploading,
    Conflict,
    Paused,
    Failed,
}

@Serializable
internal data class UploadTask(
    val id: String,
    val uri: String,
    val displayName: String,
    val sizeBytes: Long,
    val rootId: String,
    val rootName: String,
    val directoryPath: String,
    val chunkBytes: Int,
    val overwrite: Boolean = false,
    val sha256: String? = null,
    val uploadId: String? = null,
    val transferredBytes: Long = 0,
    val status: UploadTaskStatus = UploadTaskStatus.Queued,
    val failure: FilesFailure? = null,
) {
    val targetPath: String
        get() = if (directoryPath.isEmpty()) displayName else "$directoryPath/$displayName"
}

@Serializable
internal data class StoredUploadQueue(
    val deviceId: String,
    val uploads: List<UploadTask>,
)

internal interface TransferQueueStore {
    suspend fun load(deviceId: String): List<UploadTask>

    suspend fun save(
        deviceId: String,
        uploads: List<UploadTask>,
    )

    suspend fun clear(deviceId: String)
}

internal class AndroidTransferQueueStore(
    context: Context,
    preferencesName: String = PREFERENCES_NAME,
) : TransferQueueStore {
    private val preferences =
        context.applicationContext.getSharedPreferences(
            preferencesName,
            Context.MODE_PRIVATE,
        )

    override suspend fun load(deviceId: String): List<UploadTask> =
        withContext(Dispatchers.IO) {
            val raw = preferences.getString(KEY_QUEUE, null) ?: return@withContext emptyList()
            val queue =
                try {
                    TransferQueueCodec.decode(raw)
                } catch (_: IllegalArgumentException) {
                    preferences.edit { remove(KEY_QUEUE) }
                    throw IOException("La cola de archivos no es válida.")
                }

            if (queue.deviceId != deviceId) {
                preferences.edit { remove(KEY_QUEUE) }
                return@withContext emptyList()
            }

            queue.uploads
        }

    override suspend fun save(
        deviceId: String,
        uploads: List<UploadTask>,
    ) {
        withContext(Dispatchers.IO) {
            if (uploads.isEmpty()) {
                preferences.edit { remove(KEY_QUEUE) }
                return@withContext
            }

            val saved =
                preferences
                    .edit()
                    .putString(KEY_QUEUE, TransferQueueCodec.encode(deviceId, uploads))
                    .commit()

            if (!saved) {
                throw IOException("No se pudo guardar la cola de archivos.")
            }
        }
    }

    override suspend fun clear(deviceId: String) {
        withContext(Dispatchers.IO) {
            val raw = preferences.getString(KEY_QUEUE, null) ?: return@withContext
            val queue =
                try {
                    TransferQueueCodec.decode(raw)
                } catch (_: IllegalArgumentException) {
                    preferences.edit { remove(KEY_QUEUE) }
                    return@withContext
                }
            if (queue.deviceId == deviceId) {
                preferences.edit { remove(KEY_QUEUE) }
            }
        }
    }

    private companion object {
        const val PREFERENCES_NAME = "controlpc_files"
        const val KEY_QUEUE = "uploads"
    }
}

internal object TransferQueueCodec {
    private val json =
        Json {
            encodeDefaults = true
            ignoreUnknownKeys = true
        }

    fun encode(
        deviceId: String,
        uploads: List<UploadTask>,
    ): String {
        require(deviceId.isNotBlank()) { "El dispositivo es obligatorio." }
        uploads.forEach(::validateTask)
        return json.encodeToString(StoredUploadQueue(deviceId, uploads))
    }

    fun decode(raw: String): StoredUploadQueue =
        try {
            json.decodeFromString<StoredUploadQueue>(raw).also { queue ->
                require(queue.deviceId.isNotBlank()) { "El dispositivo es obligatorio." }
                queue.uploads.forEach(::validateTask)
            }
        } catch (exception: SerializationException) {
            throw IllegalArgumentException("La cola de archivos no es válida.", exception)
        }

    private fun validateTask(task: UploadTask) {
        require(task.id.isNotBlank()) { "La tarea no es válida." }
        require(task.uri.isNotBlank()) { "La tarea no es válida." }
        require(task.displayName.isNotBlank()) { "La tarea no es válida." }
        require(task.rootId.isNotBlank()) { "La tarea no es válida." }
        require(task.rootName.isNotBlank()) { "La tarea no es válida." }
        require(task.sizeBytes >= 0) { "La tarea no es válida." }
        require(task.chunkBytes > 0) { "La tarea no es válida." }
        require(task.transferredBytes in 0..task.sizeBytes) { "La tarea no es válida." }
    }
}
