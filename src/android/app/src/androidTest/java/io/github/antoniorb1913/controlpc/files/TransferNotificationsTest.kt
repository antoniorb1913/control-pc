package io.github.antoniorb1913.controlpc.files

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TransferNotificationsTest {
    private lateinit var context: Context
    private lateinit var manager: NotificationManager

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        manager = context.getSystemService(NotificationManager::class.java)
        TransferNotifications.ensureChannel(context)
    }

    @Test
    fun createsLowImportanceTransferChannel() {
        val channel = requireNotNull(manager.getNotificationChannel(TransferNotifications.CHANNEL_ID))

        assertEquals(NotificationManager.IMPORTANCE_LOW, channel.importance)
        assertEquals(false, channel.canShowBadge())
    }

    @Test
    fun buildsUploadNotificationWithProgressAndQueue() {
        val content =
            TransferForegroundContent(
                taskKey = "upload:1",
                direction = FileTransferDirection.Upload,
                displayName = "a.txt",
                progressPercent = 50,
                queuedUploadCount = 2,
            )

        val notification = TransferNotifications.progressNotification(context, content)

        assertTitle(notification, "Subiendo archivos")
        assertText(notification, "a.txt · 50 % · 2 en cola")
        assertEquals(TransferNotifications.CHANNEL_ID, notification.channelId)
        assertEquals(100, notification.extras.getInt(Notification.EXTRA_PROGRESS_MAX))
        assertEquals(50, notification.extras.getInt(Notification.EXTRA_PROGRESS))
        assertEquals(false, notification.extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE))
        assertNotNull(notification.actions)
        assertTrue(notification.actions.isNotEmpty())
    }

    @Test
    fun buildsDownloadNotificationWithIndeterminateProgress() {
        val content =
            TransferForegroundContent(
                taskKey = "download:1",
                direction = FileTransferDirection.Download,
                displayName = "b.bin",
                progressPercent = null,
                queuedUploadCount = 0,
            )

        val notification = TransferNotifications.progressNotification(context, content)

        assertTitle(notification, "Descargando archivos")
        assertText(notification, "b.bin")
        assertEquals(true, notification.extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE))
    }

    @Test
    fun buildsCancelingNotificationWithoutCancelAction() {
        val content =
            TransferForegroundContent(
                taskKey = "upload:1",
                direction = FileTransferDirection.Upload,
                displayName = "a.txt",
                progressPercent = 50,
                queuedUploadCount = 2,
            )

        val notification = TransferNotifications.cancelingNotification(context, content)

        assertTitle(notification, "Cancelando transferencia…")
        assertText(notification, "a.txt")
        assertNull(notification.actions)
    }

    private fun assertText(
        notification: Notification,
        expected: String,
    ) {
        assertEquals(expected, notification.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString())
    }

    private fun assertTitle(
        notification: Notification,
        expected: String,
    ) {
        assertEquals(expected, notification.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString())
    }
}
