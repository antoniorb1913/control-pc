package io.github.antoniorb1913.controlpc.ui

import android.text.TextPaint
import android.text.TextUtils
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

internal fun formatHistoryReportDateTime(
    timestampMillis: Long,
    zoneId: ZoneId,
): String =
    PDF_DATE_TIME_FORMAT.format(
        Instant.ofEpochMilli(timestampMillis).atZone(zoneId),
    )

internal fun formatHistoryReportPdfPeak(
    timestampMillis: Long,
    zoneId: ZoneId,
): String =
    PDF_PEAK_FORMAT.format(
        Instant.ofEpochMilli(timestampMillis).atZone(zoneId),
    )

internal fun ellipsizeHistoryReportPdfText(
    text: String,
    paint: TextPaint,
    maxWidth: Float,
): String =
    TextUtils
        .ellipsize(
            text.replace('\n', ' ').replace('\r', ' '),
            paint,
            maxWidth,
            TextUtils.TruncateAt.END,
        ).toString()

private val PDF_DATE_TIME_FORMAT =
    DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", Locale.ROOT)
private val PDF_PEAK_FORMAT =
    DateTimeFormatter.ofPattern("dd/MM HH:mm", Locale.ROOT)
