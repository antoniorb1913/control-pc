package io.github.antoniorb1913.controlpc.dashboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardFreshnessTest {
    @Test
    fun reportsNoAgeWithoutTelemetry() {
        val freshness = dashboardFreshness(lastTelemetryReceivedAtElapsedMillis = null, nowElapsedMillis = 10_000)

        assertNull(freshness.ageMillis)
        assertFalse(freshness.isFresh)
    }

    @Test
    fun keepsDataFreshUpToTheThreshold() {
        val freshness =
            dashboardFreshness(
                lastTelemetryReceivedAtElapsedMillis = 10_000,
                nowElapsedMillis = 10_000 + TELEMETRY_STALE_AFTER_MILLIS,
            )

        assertEquals(TELEMETRY_STALE_AFTER_MILLIS, freshness.ageMillis)
        assertTrue(freshness.isFresh)
    }

    @Test
    fun marksDataStaleAfterTheThreshold() {
        val freshness =
            dashboardFreshness(
                lastTelemetryReceivedAtElapsedMillis = 10_000,
                nowElapsedMillis = 10_000 + TELEMETRY_STALE_AFTER_MILLIS + 1,
            )

        assertEquals(TELEMETRY_STALE_AFTER_MILLIS + 1, freshness.ageMillis)
        assertFalse(freshness.isFresh)
    }

    @Test
    fun clampsTimestampsFromTheFutureToZeroAge() {
        val freshness =
            dashboardFreshness(
                lastTelemetryReceivedAtElapsedMillis = 20_000,
                nowElapsedMillis = 10_000,
            )

        assertEquals(0L, freshness.ageMillis)
        assertTrue(freshness.isFresh)
    }
}
