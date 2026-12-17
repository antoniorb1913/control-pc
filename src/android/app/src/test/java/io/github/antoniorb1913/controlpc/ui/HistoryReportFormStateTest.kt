package io.github.antoniorb1913.controlpc.ui

import io.github.antoniorb1913.controlpc.history.HISTORY_REPORT_MAX_SENSORS
import io.github.antoniorb1913.controlpc.history.HistoryRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HistoryReportFormStateTest {
    @Test
    fun appliesPresetAlignedToMinuteAndCustomSelectionClearsPreset() {
        val now = 1_800_000_123_456L
        val aligned = now - now % 60_000L
        val form = HistoryReportFormState(now)

        assertEquals(aligned, form.toUtcMillis)
        assertEquals(aligned - HistoryRange.OneHour.durationMillis, form.fromUtcMillis)
        assertEquals(HistoryRange.OneHour, form.selectedPreset)

        form.applyPreset(HistoryRange.SixHours, now)

        assertEquals(aligned, form.toUtcMillis)
        assertEquals(aligned - HistoryRange.SixHours.durationMillis, form.fromUtcMillis)
        assertEquals(HistoryRange.SixHours, form.selectedPreset)

        form.setFrom(aligned - 123_000L)

        assertNull(form.selectedPreset)
    }

    @Test
    fun limitsSelectedSensorsAndAllowsDeselecting() {
        val form = HistoryReportFormState(1_800_000_000_000L)

        repeat(HISTORY_REPORT_MAX_SENSORS + 1) { index ->
            form.toggleSensor("sensor-$index")
        }

        assertEquals(HISTORY_REPORT_MAX_SENSORS, form.selectedSensorIds.size)

        form.toggleSensor("sensor-0")

        assertEquals(HISTORY_REPORT_MAX_SENSORS - 1, form.selectedSensorIds.size)
    }
}
