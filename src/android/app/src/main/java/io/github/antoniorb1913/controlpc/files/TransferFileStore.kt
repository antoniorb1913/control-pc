package io.github.antoniorb1913.controlpc.files

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.annotation.RequiresApi
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.InputStream

internal data class LocalSourceFile(
    val uri: String,
    val displayName: String,
    val sizeBytes: Long,
)

internal data class PublishedDownload(
    val displayName: String,
    val publicDownloads: Boolean,
)

internal interface TransferFileStore {
    suspend fun describe(uri: String): LocalSourceFile

    suspend fun persistReadPermission(uri: String)

    suspend fun openInput(uri: String): InputStream

    suspend fun createPartialDownload(localId: String): File

    suspend fun publishDownload(
        partialFile: File,
        displayName: String,
    ): PublishedDownload

    suspend fun deleteFile(file: File)

    suspend fun clearTemporaryDownloads()
}

@Suppress("TooManyFunctions")
internal class AndroidTransferFileStore(
    context: Context,
) : TransferFileStore {
    private val appContext = context.applicationContext
    private val temporaryDirectory = File(appContext.cacheDir, TEMPORARY_DIRECTORY_NAME)

    override suspend fun describe(uri: String): LocalSourceFile =
        withContext(Dispatchers.IO) {
            val parsed = uri.toUri()
            var name: String? = null
            var size: Long? = null
            appContext.contentResolver
                .query(
                    parsed,
                    arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                    null,
                    null,
                    null,
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIndex >= 0) {
                            name = cursor.getString(nameIndex)
                        }
                        if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) {
                            size = cursor.getLong(sizeIndex)
                        }
                    }
                }

            val displayName = name?.takeIf { it.isNotBlank() } ?: parsed.lastPathSegment
            if (displayName.isNullOrBlank()) {
                throw IOException("No se pudo leer el nombre del archivo.")
            }

            val resolvedSize =
                size?.takeIf { it >= 0 }
                    ?: appContext.contentResolver.openAssetFileDescriptor(parsed, "r")?.use { descriptor ->
                        descriptor.length.takeIf { it >= 0 }
                    }
                    ?: throw IOException("No se pudo leer el tamaño del archivo.")
            LocalSourceFile(uri = uri, displayName = displayName, sizeBytes = resolvedSize)
        }

    override suspend fun persistReadPermission(uri: String) {
        withContext(Dispatchers.IO) {
            appContext.contentResolver.takePersistableUriPermission(
                uri.toUri(),
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
    }

    // El flujo lo consume y cierra el controlador al terminar la lectura o la subida.
    @SuppressLint("Recycle")
    override suspend fun openInput(uri: String): InputStream =
        withContext(Dispatchers.IO) {
            appContext.contentResolver.openInputStream(uri.toUri())
                ?: throw IOException("No se pudo abrir el archivo seleccionado.")
        }

    override suspend fun createPartialDownload(localId: String): File =
        withContext(Dispatchers.IO) {
            if (!temporaryDirectory.exists() && !temporaryDirectory.mkdirs()) {
                throw IOException("No se pudo preparar la descarga.")
            }
            val file = File(temporaryDirectory, "$localId.part")
            if (file.exists() && !file.delete()) {
                throw IOException("No se pudo preparar la descarga.")
            }
            file
        }

    override suspend fun publishDownload(
        partialFile: File,
        displayName: String,
    ): PublishedDownload =
        withContext(Dispatchers.IO) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                publishToDownloads(partialFile, displayName)
            } else {
                publishToAppDownloads(partialFile, displayName)
            }
        }

    override suspend fun deleteFile(file: File) {
        withContext(Dispatchers.IO) {
            if (file.exists()) {
                file.delete()
            }
        }
    }

    override suspend fun clearTemporaryDownloads() {
        withContext(Dispatchers.IO) {
            temporaryDirectory.listFiles()?.forEach { file -> file.delete() }
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    @Suppress("ThrowsCount")
    private fun publishToDownloads(
        partialFile: File,
        displayName: String,
    ): PublishedDownload {
        val uri =
            appContext.contentResolver.insert(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                    put(MediaStore.MediaColumns.MIME_TYPE, mimeTypeFor(displayName))
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                },
            ) ?: throw IOException("No se pudo crear el archivo en Descargas.")

        try {
            appContext.contentResolver.openOutputStream(uri)?.use { output ->
                partialFile.inputStream().use { input -> input.copyTo(output) }
            } ?: throw IOException("No se pudo abrir el archivo en Descargas.")
            val updated =
                appContext.contentResolver.update(
                    uri,
                    ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) },
                    null,
                    null,
                )
            if (updated <= 0) {
                throw IOException("No se pudo publicar el archivo en Descargas.")
            }
        } catch (exception: IOException) {
            appContext.contentResolver.delete(uri, null, null)
            throw exception
        } catch (exception: SecurityException) {
            appContext.contentResolver.delete(uri, null, null)
            throw exception
        }

        val actualName =
            appContext.contentResolver
                .query(uri, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                } ?: displayName
        return PublishedDownload(displayName = actualName, publicDownloads = true)
    }

    private fun publishToAppDownloads(
        partialFile: File,
        displayName: String,
    ): PublishedDownload {
        val directory =
            appContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                ?: throw IOException("No se pudo abrir la carpeta de la app.")
        if (!directory.exists() && !directory.mkdirs()) {
            throw IOException("No se pudo crear la carpeta de la app.")
        }
        val finalName =
            uniqueDownloadName(
                desiredName = displayName,
                exists = { candidate -> File(directory, candidate).exists() },
            )
        val destination = File(directory, finalName)
        partialFile.inputStream().use { input ->
            destination.outputStream().use { output -> input.copyTo(output) }
        }
        return PublishedDownload(displayName = finalName, publicDownloads = false)
    }

    private fun mimeTypeFor(displayName: String): String {
        val extension = displayName.substringAfterLast('.', "").lowercase()
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension) ?: "application/octet-stream"
    }

    private companion object {
        const val TEMPORARY_DIRECTORY_NAME = "file-transfers"
    }
}

internal fun uniqueDownloadName(
    desiredName: String,
    exists: (String) -> Boolean,
): String {
    if (!exists(desiredName)) {
        return desiredName
    }
    val dot = desiredName.lastIndexOf('.')
    val base = if (dot > 0) desiredName.substring(0, dot) else desiredName
    val extension = if (dot > 0) desiredName.substring(dot) else ""

    for (index in 1..MAX_DOWNLOAD_NAME_ATTEMPTS) {
        val candidate = "$base ($index)$extension"
        if (!exists(candidate)) {
            return candidate
        }
    }
    throw IOException("No se pudo encontrar un nombre libre para la descarga.")
}

private const val MAX_DOWNLOAD_NAME_ATTEMPTS = 10_000
