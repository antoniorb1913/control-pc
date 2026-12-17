package io.github.antoniorb1913.controlpc.history

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

class HistoryReportModelsTest {
    @Test
    fun validatesSensorCountRangeAndFutureEnd() {
        val now = Instant.parse("2026-12-17T17:00:00Z").toEpochMilli()
        val hour = 3_600_000L
        val day = 24L * hour

        assertNull(validateHistoryReportRequest(1, now - hour, now, now))
        assertEquals(
            HistoryReportValidationError.NoSensors,
            validateHistoryReportRequest(0, now - hour, now, now),
        )
        assertEquals(
            HistoryReportValidationError.TooManySensors,
            validateHistoryReportRequest(33, now - hour, now, now),
        )
        assertEquals(
            HistoryReportValidationError.InvalidRange,
            validateHistoryReportRequest(1, now, now - hour, now),
        )
        assertEquals(
            HistoryReportValidationError.RangeTooShort,
            validateHistoryReportRequest(1, now - 30_000L, now, now),
        )
        assertEquals(
            HistoryReportValidationError.RangeTooLong,
            validateHistoryReportRequest(1, now - 8L * day, now, now),
        )
        assertEquals(
            HistoryReportValidationError.EndInFuture,
            validateHistoryReportRequest(1, now - hour, now + 1L, now),
        )
        assertNull(validateHistoryReportRequest(HISTORY_REPORT_MAX_SENSORS, now - hour, now, now))
        assertNull(validateHistoryReportRequest(1, now - 7L * day, now, now))
    }

    @Test
    fun picksResolutionForEachAgreedRange() {
        assertEquals(60, historyReportResolutionSeconds(3_600_000L))
        assertEquals(60, historyReportResolutionSeconds(6 * 3_600_000L))
        assertEquals(300, historyReportResolutionSeconds(24 * 3_600_000L))
        assertEquals(1_800, historyReportResolutionSeconds(7 * 24 * 3_600_000L))
    }

    @Test
    fun summarizesWeightedAverageAndEarliestMaximumBucket() {
        val sensor = HistoryReportSensorInfo("sensor", "Hardware", "Sensor", "°C")
        val emptySensor = HistoryReportSensorInfo("empty", "Hardware", "Vacío", "°C")
        val request =
            HistoryReportRequest(
                sensors = listOf(sensor, emptySensor),
                fromUtcMillis = 1_000L,
                toUtcMillis = 5_000L,
            )
        val secondPeakStart = 3_000L
        val series =
            mapOf(
                "sensor" to
                    HistorySeries(
                        sensorId = "sensor",
                        fromUtcMillis = 1_000L,
                        toUtcMillis = 5_000L,
                        resolutionSeconds = 60,
                        fetchedAtMillis = 6_000L,
                        points =
                            listOf(
                                HistoryPoint(
                                    startUtcMillis = 2_000L,
                                    minimum = 10.0,
                                    maximum = 20.0,
                                    average = 15.0,
                                    sampleCount = 2,
                                ),
                                HistoryPoint(
                                    startUtcMillis = secondPeakStart,
                                    minimum = 12.0,
                                    maximum = 30.0,
                                    average = 20.0,
                                    sampleCount = 4,
                                ),
                            ),
                    ),
            )

        val report =
            buildHistoryReport(
                pcName = "PC",
                request = request,
                resolutionSeconds = 60,
                seriesBySensor = series,
                generatedAtMillis = 7_000L,
            )

        assertTrue(report.hasData)
        val row = report.rows.first()
        assertTrue(row.hasData)
        assertEquals(10.0, row.minimum!!, 0.0)
        assertEquals(30.0, row.maximum!!, 0.0)
        assertEquals(110.0 / 6.0, row.average!!, 0.000_001)
        assertEquals(secondPeakStart, row.peakUtcMillis)
        assertFalse(report.rows[1].hasData)
        assertNull(report.rows[1].minimum)
    }

    @Test
    fun buildsFileNameFromGeneratedTime() {
        val report =
            HistoryReport(
                pcName = "PC",
                fromUtcMillis = 1_000L,
                toUtcMillis = 2_000L,
                resolutionSeconds = 60,
                generatedAtMillis = Instant.parse("2026-12-17T17:05:00Z").toEpochMilli(),
                rows = emptyList(),
            )

        assertEquals(
            "Informe-ControlPC-20261217-1705.pdf",
            historyReportFileName(report, ZoneOffset.UTC),
        )
    }
}
