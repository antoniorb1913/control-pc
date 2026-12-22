package io.github.antoniorb1913.controlpc.alerts

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import io.github.antoniorb1913.controlpc.MainActivity
import io.github.antoniorb1913.controlpc.R

internal enum class AlertWatchNotificationStatus {
    Starting,
    Watching,
    Disconnected,
}

internal object AlertNotifications {
    const val WATCH_NOTIFICATION_ID = 4300
    const val ALERT_NOTIFICATION_ID = 4301
    const val ALERT_CHANNEL_ID = "controlpc_alerts"
    const val WATCH_CHANNEL_ID = "controlpc_alert_watch"

    private const val OPEN_APP_REQUEST_CODE = 4310
    private const val STOP_WATCH_REQUEST_CODE = 4311
    private const val TAG = "AlertNotifications"
    private const val PENDING_INTENT_FLAGS =
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                ALERT_CHANNEL_ID,
                context.getString(R.string.alert_channel_name),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = context.getString(R.string.alert_channel_description)
            },
        )
        manager.createNotificationChannel(
            NotificationChannel(
                WATCH_CHANNEL_ID,
                context.getString(R.string.alert_watch_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = context.getString(R.string.alert_watch_channel_description)
                setShowBadge(false)
            },
        )
    }

    fun watchNotification(
        context: Context,
        status: AlertWatchNotificationStatus,
    ): Notification {
        val textResource =
            when (status) {
                AlertWatchNotificationStatus.Starting -> R.string.alert_watch_notification_starting
                AlertWatchNotificationStatus.Watching -> R.string.alert_watch_notification_watching
                AlertWatchNotificationStatus.Disconnected -> R.string.alert_watch_notification_disconnected
            }

        return NotificationCompat
            .Builder(context, WATCH_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_alert_notification)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(context.getString(textResource))
            .setContentIntent(openAppPendingIntent(context))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(
                R.drawable.ic_alert_notification,
                context.getString(R.string.alert_watch_notification_stop),
                stopWatchPendingIntent(context),
            ).build()
    }

    fun alertNotification(
        context: Context,
        event: AlertEvent,
    ): Notification {
        val textResource =
            if (event.comparison == AlertComparison.Above) {
                R.string.alert_notification_above
            } else {
                R.string.alert_notification_below
            }
        val text =
            context.getString(
                textResource,
                formatAlertNumber(event.value),
                formatAlertNumber(event.threshold),
            )

        return NotificationCompat
            .Builder(context, ALERT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_alert_notification)
            .setContentTitle(event.ruleName)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setWhen(event.occurredAtUtcMillis)
            .setShowWhen(true)
            .setAutoCancel(true)
            .setContentIntent(openAppPendingIntent(context))
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setLocalOnly(true)
            .build()
    }

    fun deliverAlert(
        context: Context,
        event: AlertEvent,
    ) {
        val manager = NotificationManagerCompat.from(context)
        when (alertNotificationAction(event)) {
            AlertNotificationAction.ShowRaised -> {
                try {
                    manager.notify(
                        event.ruleId,
                        ALERT_NOTIFICATION_ID,
                        alertNotification(context, event),
                    )
                } catch (exception: SecurityException) {
                    Log.w(TAG, "No se pudo mostrar la notificación de alerta.", exception)
                }
            }

            AlertNotificationAction.CancelCleared -> {
                manager.cancel(event.ruleId, ALERT_NOTIFICATION_ID)
            }

            AlertNotificationAction.Ignore -> Unit
        }
    }

    fun cancelAll(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        val notifications = NotificationManagerCompat.from(context)
        manager.activeNotifications.forEach { active ->
            if (shouldCancel(active.notification.channelId)) {
                notifications.cancel(active.tag, active.id)
            }
        }
    }

    fun shouldCancel(channelId: String?): Boolean = channelId == ALERT_CHANNEL_ID || channelId == WATCH_CHANNEL_ID

    private fun openAppPendingIntent(context: Context): PendingIntent {
        val intent =
            Intent(context, MainActivity::class.java).apply {
                flags =
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
        return PendingIntent.getActivity(
            context,
            OPEN_APP_REQUEST_CODE,
            intent,
            PENDING_INTENT_FLAGS,
        )
    }

    private fun stopWatchPendingIntent(context: Context): PendingIntent {
        val intent =
            Intent(context, AlertWatchService::class.java).apply {
                action = AlertWatchService.ACTION_STOP
            }
        return PendingIntent.getService(
            context,
            STOP_WATCH_REQUEST_CODE,
            intent,
            PENDING_INTENT_FLAGS,
        )
    }
}

internal class AndroidAlertEventNotifier(
    private val context: Context,
) : AlertEventNotifier {
    override fun deliver(event: AlertEvent) {
        AlertNotifications.deliverAlert(context, event)
    }
}
