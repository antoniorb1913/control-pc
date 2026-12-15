package io.github.antoniorb1913.controlpc.telemetry

import org.junit.Assert.assertEquals
import org.junit.Test

class ReconnectDelayTest {
    @Test
    fun increasesDelayExponentially() {
        assertEquals(1_000L, reconnectDelayMillis(1))
        assertEquals(2_000L, reconnectDelayMillis(2))
        assertEquals(4_000L, reconnectDelayMillis(3))
        assertEquals(8_000L, reconnectDelayMillis(4))
        assertEquals(16_000L, reconnectDelayMillis(5))
    }

    @Test
    fun capsDelayAtThirtySeconds() {
        assertEquals(30_000L, reconnectDelayMillis(6))
        assertEquals(30_000L, reconnectDelayMillis(100))
    }

    @Test
    fun fallsBackToFirstDelayForNonPositiveAttempts() {
        assertEquals(1_000L, reconnectDelayMillis(0))
        assertEquals(1_000L, reconnectDelayMillis(-5))
    }
}
