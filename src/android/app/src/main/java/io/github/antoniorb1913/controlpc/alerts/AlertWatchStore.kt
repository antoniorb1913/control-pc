package io.github.antoniorb1913.controlpc.alerts

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

internal data class AlertCursor(
    val initialized: Boolean,
    val afterId: Long,
)

internal enum class AlertWatchError {
    MissingPairing,
    MissingMonitorPermission,
    NotificationsDisabled,
    LocalNetworkPermission,
    SecureConnection,
    Unauthorized,
    Forbidden,
    StartFailed,
}

internal interface AlertWatchStore {
    fun isEnabled(): Boolean

    fun setEnabled(enabled: Boolean)

    fun readCursor(): AlertCursor

    fun saveCursor(cursor: AlertCursor)

    fun clearCursor()

    fun readError(): AlertWatchError?

    fun setError(error: AlertWatchError?)

    fun observeUiChanges(onChanged: () -> Unit): AutoCloseable
}

internal class AndroidAlertWatchStore(
    context: Context,
    preferencesName: String = PREFERENCES_NAME,
) : AlertWatchStore {
    private val preferences =
        context.applicationContext.getSharedPreferences(
            preferencesName,
            Context.MODE_PRIVATE,
        )

    override fun isEnabled(): Boolean = preferences.getBoolean(KEY_ENABLED, false)

    override fun setEnabled(enabled: Boolean) {
        preferences.edit { putBoolean(KEY_ENABLED, enabled) }
    }

    override fun readCursor(): AlertCursor {
        if (!preferences.getBoolean(KEY_CURSOR_INITIALIZED, false)) {
            return AlertCursor(initialized = false, afterId = 0)
        }

        val afterId = preferences.getLong(KEY_CURSOR_AFTER_ID, 0)
        return if (afterId >= 0) {
            AlertCursor(initialized = true, afterId = afterId)
        } else {
            AlertCursor(initialized = false, afterId = 0)
        }
    }

    override fun saveCursor(cursor: AlertCursor) {
        require(!cursor.initialized || cursor.afterId >= 0) {
            "El cursor de alertas no puede ser negativo."
        }

        preferences.edit {
            if (cursor.initialized) {
                putBoolean(KEY_CURSOR_INITIALIZED, true)
                putLong(KEY_CURSOR_AFTER_ID, cursor.afterId)
            } else {
                remove(KEY_CURSOR_INITIALIZED)
                remove(KEY_CURSOR_AFTER_ID)
            }
        }
    }

    override fun clearCursor() {
        preferences.edit {
            remove(KEY_CURSOR_INITIALIZED)
            remove(KEY_CURSOR_AFTER_ID)
        }
    }

    override fun readError(): AlertWatchError? =
        preferences
            .getString(KEY_ERROR, null)
            ?.let { raw -> AlertWatchError.entries.firstOrNull { it.name == raw } }

    override fun setError(error: AlertWatchError?) {
        preferences.edit {
            if (error == null) {
                remove(KEY_ERROR)
            } else {
                putString(KEY_ERROR, error.name)
            }
        }
    }

    override fun observeUiChanges(onChanged: () -> Unit): AutoCloseable {
        val listener =
            SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                if (key == null || key == KEY_ENABLED || key == KEY_ERROR) {
                    onChanged()
                }
            }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        return AutoCloseable {
            preferences.unregisterOnSharedPreferenceChangeListener(listener)
        }
    }

    private companion object {
        const val PREFERENCES_NAME = "controlpc_alert_watch"
        const val KEY_ENABLED = "enabled"
        const val KEY_CURSOR_INITIALIZED = "cursor_initialized"
        const val KEY_CURSOR_AFTER_ID = "cursor_after_id"
        const val KEY_ERROR = "error"
    }
}
