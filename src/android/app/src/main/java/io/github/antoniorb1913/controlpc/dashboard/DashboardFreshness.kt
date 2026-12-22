package io.github.antoniorb1913.controlpc.dashboard

internal const val TELEMETRY_STALE_AFTER_MILLIS = 5_000L

internal data class DashboardFreshness(
    val ageMillis: Long?,
    val isFresh: Boolean,
)

internal fun dashboardFreshness(
    lastTelemetryReceivedAtElapsedMillis: Long?,
    nowElapsedMillis: Long,
): DashboardFreshness {
    if (lastTelemetryReceivedAtElapsedMillis == null) {
        return DashboardFreshness(ageMillis = null, isFresh = false)
    }

    val ageMillis = (nowElapsedMillis - lastTelemetryReceivedAtElapsedMillis).coerceAtLeast(0L)
    return DashboardFreshness(
        ageMillis = ageMillis,
        isFresh = ageMillis <= TELEMETRY_STALE_AFTER_MILLIS,
    )
}
