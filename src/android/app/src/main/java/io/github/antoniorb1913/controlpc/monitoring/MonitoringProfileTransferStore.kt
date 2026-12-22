package io.github.antoniorb1913.controlpc.monitoring

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream

internal interface MonitoringProfileTransferStore {
    suspend fun read(uri: Uri): String

    suspend fun write(
        uri: Uri,
        content: String,
    )
}

internal class AndroidMonitoringProfileTransferStore(
    context: Context,
) : MonitoringProfileTransferStore {
    private val resolver = context.applicationContext.contentResolver

    override suspend fun read(uri: Uri): String =
        withContext(Dispatchers.IO) {
            val bytes =
                resolver.openInputStream(uri)?.use(::readLimited)
                    ?: throw IOException("No se pudo abrir el archivo de perfiles.")
            bytes.toString(Charsets.UTF_8)
        }

    override suspend fun write(
        uri: Uri,
        content: String,
    ) {
        withContext(Dispatchers.IO) {
            val stream =
                resolver.openOutputStream(uri)
                    ?: throw IOException("No se pudo abrir el archivo de perfiles.")
            stream.use { it.write(content.toByteArray(Charsets.UTF_8)) }
        }
    }

    private fun readLimited(stream: InputStream): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(BUFFER_SIZE)
        var total = 0

        while (true) {
            val read = stream.read(buffer)
            if (read < 0) {
                break
            }
            total += read
            if (total > MONITORING_PROFILE_TRANSFER_MAX_BYTES) {
                throw IOException("El archivo de perfiles es demasiado grande.")
            }
            output.write(buffer, 0, read)
        }

        return output.toByteArray()
    }

    private companion object {
        const val BUFFER_SIZE = 8_192
    }
}
