package io.github.antoniorb1913.controlpc.alerts

internal enum class AlertEventKind {
    Raised,
    Cleared,
}

internal enum class AlertComparison {
    Above,
    Below,
}

internal data class AlertEvent(
    val id: Long,
    val ruleId: String,
    val ruleName: String,
    val sensorId: String,
    val kind: AlertEventKind,
    val comparison: AlertComparison,
    val threshold: Double,
    val value: Double,
    val occurredAtUtcMillis: Long,
    val quietHours: Boolean,
)

internal data class AlertEventPage(
    val events: List<AlertEvent>,
    val latestEventId: Long,
)
