package io.github.antoniorb1913.controlpc.alerts

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import io.github.antoniorb1913.controlpc.network.AgentTls
import io.github.antoniorb1913.controlpc.network.LocalNetworkPermission
import io.github.antoniorb1913.controlpc.network.NotificationAccess
import io.github.antoniorb1913.controlpc.pairing.AndroidPairingStore
import io.github.antoniorb1913.controlpc.pairing.PairingRecord
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Suppress("TooManyFunctions")
internal class AlertWatchService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val store by lazy { AndroidAlertWatchStore(applicationContext) }
    private var loopJob: Job? = null

    @Volatile
    private var foregroundStarted = false

    @Volatile
    private var watchStatus = AlertWatchNotificationStatus.Starting

    override fun onCreate() {
        super.onCreate()
        AlertNotifications.ensureChannels(this)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    @Suppress("ReturnCount")
    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopWatching()
                return START_NOT_STICKY
            }

            ACTION_START,
            ACTION_ENSURE,
            null,
            -> Unit

            else -> {
                stopSelf()
                return START_NOT_STICKY
            }
        }

        if (!ensureForeground()) {
            return START_NOT_STICKY
        }

        if (!store.isEnabled()) {
            stopSelf()
            return START_NOT_STICKY
        }

        startWatchLoop()
        return START_STICKY
    }

    override fun onDestroy() {
        serviceScope.cancel()
        loopJob = null
        foregroundStarted = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    private fun ensureForeground(): Boolean {
        if (foregroundStarted) {
            updateWatchStatus(watchStatus)
            return true
        }

        val notification = AlertNotifications.watchNotification(this, watchStatus)

        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    AlertNotifications.WATCH_NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
                )
            } else {
                startForeground(AlertNotifications.WATCH_NOTIFICATION_ID, notification)
            }
            foregroundStarted = true
            true
        } catch (_: SecurityException) {
            store.setEnabled(false)
            store.setError(AlertWatchError.StartFailed)
            stopSelf()
            false
        }
    }

    private fun startWatchLoop() {
        if (loopJob?.isActive == true) {
            return
        }

        loopJob = serviceScope.launch(Dispatchers.IO) { runWatchLoop() }
    }

    private suspend fun runWatchLoop() {
        val pairing =
            try {
                loadPairing()
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                failWatch(AlertWatchError.StartFailed)
                return
            }

        val api = prepareApi(pairing) ?: return
        val synchronizer =
            AlertEventSynchronizer(
                api = api,
                store = store,
                notifier = AndroidAlertEventNotifier(applicationContext),
            )

        try {
            pollEvents(synchronizer)
        } finally {
            withContext(NonCancellable + Dispatchers.IO) {
                api.close()
            }
        }
    }

    @Suppress("ReturnCount", "TooGenericExceptionCaught")
    private suspend fun prepareApi(pairing: PairingRecord?): AlertEventsApi? {
        if (pairing == null) {
            failWatch(AlertWatchError.MissingPairing)
            return null
        }

        if (MONITOR_PERMISSION !in pairing.permissions) {
            failWatch(AlertWatchError.MissingMonitorPermission)
            return null
        }

        if (!canWatch()) {
            return null
        }

        val api = createApi(pairing)

        if (api == null) {
            failWatch(AlertWatchError.StartFailed)
            return null
        }

        return api
    }

    @Suppress("ReturnCount", "TooGenericExceptionCaught")
    private suspend fun pollEvents(synchronizer: AlertEventSynchronizer) {
        var connected: Boolean? = null

        while (currentCoroutineContext().isActive) {
            if (!store.isEnabled() || !canWatch()) {
                return
            }

            try {
                synchronizer.syncOnce()

                if (connected != true) {
                    updateWatchStatus(AlertWatchNotificationStatus.Watching)
                    connected = true
                }

                delay(POLL_INTERVAL_MILLIS)
            } catch (exception: AlertEventsApiException) {
                if (handleApiFailure(exception)) {
                    return
                }

                connected = markDisconnected(connected)
                delay(RETRY_INTERVAL_MILLIS)
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                Log.w(TAG, "Fallo inesperado al consultar las alertas del PC.", exception)
                connected = markDisconnected(connected)
                delay(RETRY_INTERVAL_MILLIS)
            }
        }
    }

    private suspend fun handleApiFailure(exception: AlertEventsApiException): Boolean =
        when (exception.kind) {
            AlertEventsFailureKind.Unauthorized -> {
                failWatch(AlertWatchError.Unauthorized)
                true
            }

            AlertEventsFailureKind.Forbidden -> {
                failWatch(AlertWatchError.Forbidden)
                true
            }

            AlertEventsFailureKind.SecureConnection -> {
                failWatch(AlertWatchError.SecureConnection)
                true
            }

            else -> false
        }

    private suspend fun loadPairing(): PairingRecord? = AndroidPairingStore(applicationContext).load()

    private suspend fun canWatch(): Boolean {
        val error =
            when {
                !NotificationAccess.canNotify(applicationContext) -> AlertWatchError.NotificationsDisabled
                !LocalNetworkPermission.isGranted(applicationContext) -> AlertWatchError.LocalNetworkPermission
                else -> null
            }

        if (error != null) {
            failWatch(error)
            return false
        }

        return true
    }

    private fun createApi(pairing: PairingRecord): AlertEventsApi? =
        try {
            HttpAlertEventsApi(
                client = AgentTls.createHttpClient(pairing.fingerprint),
                host = pairing.host,
                port = pairing.port,
                token = pairing.token,
            )
        } catch (_: IllegalArgumentException) {
            null
        }

    private fun markDisconnected(connected: Boolean?): Boolean? {
        if (connected != false) {
            updateWatchStatus(AlertWatchNotificationStatus.Disconnected)
        }

        return false
    }

    private fun updateWatchStatus(status: AlertWatchNotificationStatus) {
        watchStatus = status

        if (foregroundStarted) {
            try {
                NotificationManagerCompat
                    .from(this)
                    .notify(
                        AlertNotifications.WATCH_NOTIFICATION_ID,
                        AlertNotifications.watchNotification(this, status),
                    )
            } catch (exception: SecurityException) {
                Log.w(TAG, "No se pudo actualizar la notificación de vigilancia.", exception)
            }
        }
    }

    private suspend fun failWatch(error: AlertWatchError) {
        store.setEnabled(false)
        store.setError(error)
        withContext(Dispatchers.Main.immediate) {
            stopSelf()
        }
    }

    private fun stopWatching() {
        store.setEnabled(false)
        store.clearCursor()
        store.setError(null)
        AlertNotifications.cancelAll(this)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    companion object {
        const val ACTION_START = "io.github.antoniorb1913.controlpc.alerts.action.START"
        const val ACTION_ENSURE = "io.github.antoniorb1913.controlpc.alerts.action.ENSURE"
        const val ACTION_STOP = "io.github.antoniorb1913.controlpc.alerts.action.STOP"

        private const val TAG = "AlertWatchService"
        private const val MONITOR_PERMISSION = "monitor"
        private const val POLL_INTERVAL_MILLIS = 15_000L
        private const val RETRY_INTERVAL_MILLIS = 30_000L
    }
}
