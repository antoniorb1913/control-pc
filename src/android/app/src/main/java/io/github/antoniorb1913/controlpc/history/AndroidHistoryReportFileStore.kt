package io.github.antoniorb1913.controlpc.history

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

internal class AndroidHistoryReportFileStore(
    context: Context,
) : HistoryReportFileStore {
    private val appContext = context.applicationContext

    override suspend fun save(
        fileName: String,
        bytes: ByteArray,
    ): HistoryReportFile =
        withContext(Dispatchers.IO) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                saveToDownloads(fileName, bytes)
            } else {
                saveToAppDownloads(fileName, bytes)
            }
        }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun saveToDownloads(
        fileName: String,
        bytes: ByteArray,
    ): HistoryReportFile {
        val uri = createDownloadEntry(fileName)

        try {
            writeAndPublish(uri, bytes)
        } catch (exception: IOException) {
            appContext.contentResolver.delete(uri, null, null)
            throw exception
        } catch (exception: SecurityException) {
            appContext.contentResolver.delete(uri, null, null)
            throw exception
        }

        return HistoryReportFile(fileName = fileName, publicDownloads = true)
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun createDownloadEntry(fileName: String): Uri {
        val values =
            ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
        return appContext.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("No se pudo crear el informe en Descargas.")
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun writeAndPublish(
        uri: Uri,
        bytes: ByteArray,
    ) {
        val resolver = appContext.contentResolver
        resolver.openOutputStream(uri)?.use { stream -> stream.write(bytes) }
            ?: throw IOException("No se pudo abrir el informe en Descargas.")
        val updated =
            resolver.update(
                uri,
                ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) },
                null,
                null,
            )
        if (updated <= 0) {
            throw IOException("No se pudo publicar el informe en Descargas.")
        }
    }

    private fun saveToAppDownloads(
        fileName: String,
        bytes: ByteArray,
    ): HistoryReportFile {
        val directory =
            appContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                ?: throw IOException("No se pudo abrir la carpeta de la app.")
        if (!directory.exists() && !directory.mkdirs()) {
            throw IOException("No se pudo crear la carpeta de la app.")
        }
        File(directory, fileName).writeBytes(bytes)
        return HistoryReportFile(fileName = fileName, publicDownloads = false)
    }
}
