package io.github.antoniorb1913.controlpc.alerts

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

internal object AlertWatchController {
    fun start(context: Context) {
        val appContext = context.applicationContext
        val store = AndroidAlertWatchStore(appContext)
        store.clearCursor()
        store.setError(null)
        store.setEnabled(true)
        AlertNotifications.cancelAll(appContext)
        startService(appContext, AlertWatchService.ACTION_START, store)
    }

    fun ensureRunning(context: Context) {
        val appContext = context.applicationContext
        val store = AndroidAlertWatchStore(appContext)

        if (store.isEnabled()) {
            startService(appContext, AlertWatchService.ACTION_ENSURE, store)
        }
    }

    fun stop(context: Context) {
        val appContext = context.applicationContext
        val store = AndroidAlertWatchStore(appContext)
        store.setEnabled(false)
        store.clearCursor()
        store.setError(null)
        AlertNotifications.cancelAll(appContext)
        appContext.stopService(Intent(appContext, AlertWatchService::class.java))
    }

    private fun startService(
        context: Context,
        action: String,
        store: AlertWatchStore,
    ) {
        val intent =
            Intent(context, AlertWatchService::class.java).apply {
                this.action = action
            }

        try {
            ContextCompat.startForegroundService(context, intent)
        } catch (_: IllegalStateException) {
            failStart(store)
        } catch (_: SecurityException) {
            failStart(store)
        }
    }

    private fun failStart(store: AlertWatchStore) {
        store.setEnabled(false)
        store.setError(AlertWatchError.StartFailed)
    }
}
