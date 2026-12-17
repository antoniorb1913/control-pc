package io.github.antoniorb1913.controlpc.monitoring

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

internal interface MonitoringStore {
    suspend fun load(): MonitoringDocument?

    suspend fun save(document: MonitoringDocument)
}

internal class AndroidMonitoringStore(
    context: Context,
    preferencesName: String = PREFERENCES_NAME,
) : MonitoringStore {
    private val preferences =
        context.applicationContext.getSharedPreferences(
            preferencesName,
            Context.MODE_PRIVATE,
        )

    override suspend fun load(): MonitoringDocument? =
        withContext(Dispatchers.IO) {
            val raw = preferences.getString(KEY_STATE, null) ?: return@withContext null

            try {
                MonitoringCodec.decode(raw)
            } catch (exception: IllegalArgumentException) {
                preferences.edit { remove(KEY_STATE) }
                throw IOException("La configuración de monitorización no es válida.", exception)
            }
        }

    override suspend fun save(document: MonitoringDocument) =
        withContext(Dispatchers.IO) {
            val saved =
                preferences
                    .edit()
                    .putString(KEY_STATE, MonitoringCodec.encode(document))
                    .commit()

            if (!saved) {
                throw IOException("No se pudo guardar la configuración de monitorización.")
            }
        }

    private companion object {
        const val PREFERENCES_NAME = "controlpc_monitoring"
        const val KEY_STATE = "state"
    }
}
