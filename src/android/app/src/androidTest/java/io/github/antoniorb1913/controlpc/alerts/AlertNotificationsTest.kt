package io.github.antoniorb1913.controlpc.alerts

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AlertNotificationsTest {
    private lateinit var context: Context
    private lateinit var manager: NotificationManager

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        manager = context.getSystemService(NotificationManager::class.java)
        AlertNotifications.ensureChannels(context)
    }

    @Test
    fun createsAlertAndWatchChannels() {
        val alertChannel = requireNotNull(manager.getNotificationChannel(AlertNotifications.ALERT_CHANNEL_ID))
        val watchChannel = requireNotNull(manager.getNotificationChannel(AlertNotifications.WATCH_CHANNEL_ID))

        assertEquals(NotificationManager.IMPORTANCE_HIGH, alertChannel.importance)
        assertEquals(NotificationManager.IMPORTANCE_LOW, watchChannel.importance)
    }

    @Test
    fun buildsAlertNotificationWithRuleAndFormattedValues() {
        val above =
            AlertNotifications.alertNotification(
                context,
                event(
                    ruleName = "CPU alta",
                    comparison = AlertComparison.Above,
                    threshold = 80.0,
                    value = 86.5,
                ),
            )
        val below =
            AlertNotifications.alertNotification(
                context,
                event(
                    ruleName = "Poco espacio en C:",
                    comparison = AlertComparison.Below,
                    threshold = 20.0,
                    value = 18.0,
                ),
            )
        val aboveExtras = above.extras
        val belowExtras = below.extras

        assertEquals("CPU alta", aboveExtras.getCharSequence(Notification.EXTRA_TITLE)?.toString())
        assertEquals("Valor 86,5; umbral 80 o más.", aboveExtras.getCharSequence(Notification.EXTRA_TEXT)?.toString())
        assertEquals("Poco espacio en C:", belowExtras.getCharSequence(Notification.EXTRA_TITLE)?.toString())
        assertEquals("Valor 18; umbral 20 o menos.", belowExtras.getCharSequence(Notification.EXTRA_TEXT)?.toString())
    }

    private fun event(
        ruleName: String,
        comparison: AlertComparison,
        threshold: Double,
        value: Double,
    ): AlertEvent =
        AlertEvent(
            id = 7,
            ruleId = "rule",
            ruleName = ruleName,
            sensorId = "sensor",
            kind = AlertEventKind.Raised,
            comparison = comparison,
            threshold = threshold,
            value = value,
            occurredAtUtcMillis = 1_700_000_000_000L,
            quietHours = false,
        )
}
