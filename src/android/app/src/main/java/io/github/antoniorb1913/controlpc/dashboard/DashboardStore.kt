package io.github.antoniorb1913.controlpc.dashboard

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

internal interface DashboardLayoutStore {
    suspend fun load(): DashboardLayout?

    suspend fun save(layout: DashboardLayout)
}

internal class AndroidDashboardLayoutStore(
    context: Context,
    preferencesName: String = PREFERENCES_NAME,
) : DashboardLayoutStore {
    private val preferences =
        context.applicationContext.getSharedPreferences(
            preferencesName,
            Context.MODE_PRIVATE,
        )

    override suspend fun load(): DashboardLayout? =
        withContext(Dispatchers.IO) {
            val stored = preferences.getString(KEY_LAYOUT, null) ?: return@withContext null

            try {
                DashboardLayoutCodec.decode(stored)
            } catch (exception: IllegalArgumentException) {
                preferences.edit(commit = true) { remove(KEY_LAYOUT) }
                throw IOException("La personalización del panel no es válida.", exception)
            }
        }

    override suspend fun save(layout: DashboardLayout) =
        withContext(Dispatchers.IO) {
            val saved =
                preferences
                    .edit()
                    .putString(KEY_LAYOUT, DashboardLayoutCodec.encode(layout))
                    .commit()

            if (!saved) {
                throw IOException("No se pudo guardar la personalización del panel.")
            }
        }

    private companion object {
        const val PREFERENCES_NAME = "controlpc_dashboard"
        const val KEY_LAYOUT = "layout"
    }
}
