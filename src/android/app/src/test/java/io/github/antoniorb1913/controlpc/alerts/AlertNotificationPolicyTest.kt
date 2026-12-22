package io.github.antoniorb1913.controlpc.alerts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AlertNotificationPolicyTest {
    @Test
    fun raisesNotificationForActiveRaisedAlert() {
        assertEquals(
            AlertNotificationAction.ShowRaised,
            alertNotificationAction(event(AlertEventKind.Raised, quietHours = false)),
        )
    }

    @Test
    fun suppressesNewNotificationDuringQuietHours() {
        assertEquals(
            AlertNotificationAction.Ignore,
            alertNotificationAction(event(AlertEventKind.Raised, quietHours = true)),
        )
    }

    @Test
    fun cancelsNotificationOnClearedEvenDuringQuietHours() {
        assertEquals(
            AlertNotificationAction.CancelCleared,
            alertNotificationAction(event(AlertEventKind.Cleared, quietHours = false)),
        )
        assertEquals(
            AlertNotificationAction.CancelCleared,
            alertNotificationAction(event(AlertEventKind.Cleared, quietHours = true)),
        )
    }

    @Test
    fun formatsNumbersForSpanishInterface() {
        assertEquals("86", formatAlertNumber(86.0))
        assertEquals("9,4", formatAlertNumber(9.4))
        assertEquals("41,75", formatAlertNumber(41.7479))
    }

    @Test
    fun cancellationKeepsTransferNotifications() {
        assertTrue(AlertNotifications.shouldCancel(AlertNotifications.ALERT_CHANNEL_ID))
        assertTrue(AlertNotifications.shouldCancel(AlertNotifications.WATCH_CHANNEL_ID))
        assertFalse(AlertNotifications.shouldCancel("controlpc_transfers"))
        assertFalse(AlertNotifications.shouldCancel(null))
    }

    private fun event(
        kind: AlertEventKind,
        quietHours: Boolean,
    ): AlertEvent =
        AlertEvent(
            id = 1,
            ruleId = "cpu-high",
            ruleName = "CPU alta",
            sensorId = "cpu-temp",
            kind = kind,
            comparison = AlertComparison.Above,
            threshold = 80.0,
            value = 86.0,
            occurredAtUtcMillis = 1_700_000_000_000L,
            quietHours = quietHours,
        )
}
