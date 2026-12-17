package io.github.antoniorb1913.controlpc.ui

import io.github.antoniorb1913.controlpc.history.HistoryRange
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

class HistoryFormatTest {
    @Test
    fun formatsShortRangesAsTimeAndLongRangesWithDate() {
        val timestamp = Instant.parse("2026-12-17T14:05:00Z").toEpochMilli()

        assertEquals(
            "14:05",
            formatHistoryAxisTime(timestamp, HistoryRange.OneHour, ZoneOffset.UTC),
        )
        assertEquals(
            "14:05",
            formatHistoryAxisTime(timestamp, HistoryRange.SixHours, ZoneOffset.UTC),
        )
        assertEquals(
            "17/12 14:05",
            formatHistoryAxisTime(timestamp, HistoryRange.TwentyFourHours, ZoneOffset.UTC),
        )
        assertEquals(
            "17/12 14:05",
            formatHistoryAxisTime(timestamp, HistoryRange.SevenDays, ZoneOffset.UTC),
        )
    }
}
