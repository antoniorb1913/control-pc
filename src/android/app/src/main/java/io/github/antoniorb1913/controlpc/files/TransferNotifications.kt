package io.github.antoniorb1913.controlpc.files

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import io.github.antoniorb1913.controlpc.MainActivity
import io.github.antoniorb1913.controlpc.R

internal object TransferNotifications {
    const val CHANNEL_ID = "controlpc_transfers"
    const val NOTIFICATION_ID = 4320

    private const val PROGRESS_MAX = 100
    private const val OPEN_APP_REQUEST_CODE = 4321
    private const val CANCEL_REQUEST_CODE = 4322
    private const val PENDING_INTENT_FLAGS =
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

    fun ensureChannel(context: Context) {
        context
            .getSystemService(NotificationManager::class.java)
            .createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.transfers_foreground_channel_name),
                    NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    description = context.getString(R.string.transfers_foreground_channel_description)
                    setShowBadge(false)
                },
            )
    }

    fun progressNotification(
        context: Context,
        content: TransferForegroundContent,
    ): Notification = buildNotification(context, content, canceling = false)

    fun cancelingNotification(
        context: Context,
        content: TransferForegroundContent,
    ): Notification = buildNotification(context, content, canceling = true)

    private fun buildNotification(
        context: Context,
        content: TransferForegroundContent,
        canceling: Boolean,
    ): Notification {
        val title =
            when {
                canceling -> context.getString(R.string.transfers_foreground_canceling)
                content.direction == FileTransferDirection.Upload ->
                    context.getString(R.string.transfers_foreground_title_upload)
                else -> context.getString(R.string.transfers_foreground_title_download)
            }
        val text = notificationText(context, content, canceling)
        val progress =
            NotificationCompat
                .Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_transfer_notification)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(openAppPendingIntent(context))
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .setShowWhen(false)
                .setCategory(NotificationCompat.CATEGORY_PROGRESS)
                .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
                .setLocalOnly(true)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setProgress(
                    PROGRESS_MAX,
                    if (canceling) 0 else content.progressPercent ?: 0,
                    canceling || content.progressPercent == null,
                )

        if (!canceling) {
            progress.addAction(
                R.drawable.ic_transfer_notification,
                context.getString(R.string.transfers_action_cancel),
                cancelPendingIntent(context),
            )
        }

        return progress.build()
    }

    private fun notificationText(
        context: Context,
        content: TransferForegroundContent,
        canceling: Boolean,
    ): String {
        if (canceling) {
            return content.displayName
        }

        val parts = mutableListOf(content.displayName)
        content.progressPercent?.let { percent ->
            parts.add(context.getString(R.string.transfers_percent_format, percent))
        }
        if (content.queuedUploadCount > 0) {
            parts.add(context.getString(R.string.transfers_queue_count_format, content.queuedUploadCount))
        }
        return parts.joinToString(" · ")
    }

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

    private fun cancelPendingIntent(context: Context): PendingIntent {
        val intent =
            Intent(context, TransferForegroundService::class.java).apply {
                action = TransferForegroundService.ACTION_CANCEL
            }
        return PendingIntent.getService(
            context,
            CANCEL_REQUEST_CODE,
            intent,
            PENDING_INTENT_FLAGS,
        )
    }
}
