package io.github.antoniorb1913.controlpc.ui

import io.github.antoniorb1913.controlpc.history.HistoryRange
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

internal fun formatHistoryAxisTime(
    timestampMillis: Long,
    range: HistoryRange,
    zoneId: ZoneId = ZoneId.systemDefault(),
): String {
    val pattern =
        if (range == HistoryRange.TwentyFourHours || range == HistoryRange.SevenDays) {
            DATE_TIME_PATTERN
        } else {
            TIME_PATTERN
        }
    return DateTimeFormatter.ofPattern(pattern, Locale.ROOT).format(
        Instant.ofEpochMilli(timestampMillis).atZone(zoneId),
    )
}

private const val DATE_TIME_PATTERN = "dd/MM HH:mm"
private const val TIME_PATTERN = "HH:mm"
