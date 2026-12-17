package io.github.antoniorb1913.controlpc.alerts

import java.text.NumberFormat
import java.util.Locale

internal enum class AlertNotificationAction {
    ShowRaised,
    CancelCleared,
    Ignore,
}

internal fun alertNotificationAction(event: AlertEvent): AlertNotificationAction =
    when {
        event.kind == AlertEventKind.Cleared -> AlertNotificationAction.CancelCleared
        event.quietHours -> AlertNotificationAction.Ignore
        else -> AlertNotificationAction.ShowRaised
    }

internal fun formatAlertNumber(value: Double): String =
    NumberFormat
        .getNumberInstance(Locale.forLanguageTag("es-ES"))
        .apply {
            maximumFractionDigits = 2
            minimumFractionDigits = 0
            isGroupingUsed = false
        }.format(value)
