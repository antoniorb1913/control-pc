package io.github.antoniorb1913.controlpc.files

import android.app.Notification
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

internal class TransferForegroundService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var contentJob: Job? = null
    private var currentContent: TransferForegroundContent? = null
    private var foregroundStarted = false
    private var cancelRequested = false
    private var canceledTaskKey: String? = null

    override fun onCreate() {
        super.onCreate()
        TransferNotifications.ensureChannel(this)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        when (intent?.action) {
            ACTION_START,
            null,
            -> {
                if (startInForeground()) {
                    observeContent()
                }
            }

            ACTION_CANCEL -> cancelFromNotification()
            else -> stopSelf()
        }

        return START_NOT_STICKY
    }

    override fun onDestroy() {
        contentJob?.cancel()
        contentJob = null
        serviceScope.cancel()
        stopForeground(STOP_FOREGROUND_REMOVE)
        foregroundStarted = false
        currentContent = null
        super.onDestroy()
    }

    private fun startInForeground(): Boolean {
        val content = TransferBackgroundSession.content.value
        if (content == null) {
            stopSelf()
            return false
        }
        currentContent = content
        return publish(
            TransferNotifications.progressNotification(this, content),
            asForeground = true,
        )
    }

    private fun observeContent() {
        if (contentJob?.isActive == true) {
            return
        }
        contentJob =
            serviceScope.launch {
                TransferBackgroundSession.content.collect { content ->
                    if (content == null) {
                        stopSelf()
                        return@collect
                    }

                    currentContent = content
                    if (cancelRequested && content.taskKey != canceledTaskKey) {
                        cancelRequested = false
                        canceledTaskKey = null
                    }
                    if (!cancelRequested) {
                        publish(
                            TransferNotifications.progressNotification(this@TransferForegroundService, content),
                            asForeground = false,
                        )
                    }
                    delay(NOTIFICATION_UPDATE_INTERVAL_MILLIS)
                }
            }
    }

    private fun cancelFromNotification() {
        TransferBackgroundSession.requestCancelActiveTransfer()
        val content = currentContent ?: return
        if (!foregroundStarted) {
            return
        }
        cancelRequested = true
        canceledTaskKey = content.taskKey
        publish(
            TransferNotifications.cancelingNotification(this, content),
            asForeground = false,
        )
    }

    private fun publish(
        notification: Notification,
        asForeground: Boolean,
    ): Boolean =
        try {
            if (asForeground) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startForeground(
                        TransferNotifications.NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
                    )
                } else {
                    startForeground(TransferNotifications.NOTIFICATION_ID, notification)
                }
                foregroundStarted = true
            } else {
                NotificationManagerCompat
                    .from(this)
                    .notify(TransferNotifications.NOTIFICATION_ID, notification)
            }
            true
        } catch (exception: SecurityException) {
            Log.w(TAG, "No se pudo mostrar la notificación de transferencia.", exception)
            stopSelf()
            false
        }

    companion object {
        const val ACTION_START = "io.github.antoniorb1913.controlpc.files.action.START"
        const val ACTION_CANCEL = "io.github.antoniorb1913.controlpc.files.action.CANCEL"
        private const val TAG = "TransferForegroundService"
        private const val NOTIFICATION_UPDATE_INTERVAL_MILLIS = 500L

        fun start(context: Context): Boolean {
            val intent =
                Intent(context, TransferForegroundService::class.java).apply {
                    action = ACTION_START
                }
            return try {
                ContextCompat.startForegroundService(context.applicationContext, intent)
                true
            } catch (exception: IllegalStateException) {
                Log.w(TAG, "No se pudo iniciar el servicio de transferencias.", exception)
                false
            } catch (exception: SecurityException) {
                Log.w(TAG, "No se pudo iniciar el servicio de transferencias.", exception)
                false
            }
        }

        fun stop(context: Context) {
            context.applicationContext.stopService(
                Intent(context.applicationContext, TransferForegroundService::class.java),
            )
        }
    }
}
