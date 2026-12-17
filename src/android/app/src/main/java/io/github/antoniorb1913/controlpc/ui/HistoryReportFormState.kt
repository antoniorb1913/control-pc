@file:Suppress("MagicNumber")

package io.github.antoniorb1913.controlpc.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import io.github.antoniorb1913.controlpc.history.HISTORY_REPORT_MAX_SENSORS
import io.github.antoniorb1913.controlpc.history.HistoryRange

internal class HistoryReportFormState(
    nowMillis: Long,
) {
    private val initialToUtcMillis = nowMillis - nowMillis % MINUTE_MILLIS

    var fromUtcMillis by mutableLongStateOf(initialToUtcMillis - HistoryRange.OneHour.durationMillis)
    var toUtcMillis by mutableLongStateOf(initialToUtcMillis)
    var selectedSensorIds by mutableStateOf(emptySet<String>())
    var selectedPreset by mutableStateOf<HistoryRange?>(HistoryRange.OneHour)
    var showSensorPicker by mutableStateOf(false)

    fun applyPreset(
        range: HistoryRange,
        nowMillis: Long,
    ) {
        val alignedEnd = nowMillis - nowMillis % MINUTE_MILLIS
        toUtcMillis = alignedEnd
        fromUtcMillis = alignedEnd - range.durationMillis
        selectedPreset = range
    }

    fun setFrom(timestampMillis: Long) {
        fromUtcMillis = timestampMillis
        selectedPreset = null
    }

    fun setTo(timestampMillis: Long) {
        toUtcMillis = timestampMillis
        selectedPreset = null
    }

    fun toggleSensor(sensorId: String) {
        val current = selectedSensorIds
        selectedSensorIds =
            when {
                sensorId in current -> current - sensorId
                current.size < HISTORY_REPORT_MAX_SENSORS -> current + sensorId
                else -> current
            }
    }

    companion object {
        val saver: Saver<HistoryReportFormState, Any> =
            listSaver(
                save = { state ->
                    listOf(
                        state.fromUtcMillis,
                        state.toUtcMillis,
                        state.selectedPreset?.name.orEmpty(),
                        ArrayList(state.selectedSensorIds),
                        state.showSensorPicker,
                    )
                },
                restore = { values ->
                    HistoryReportFormState(System.currentTimeMillis()).apply {
                        fromUtcMillis = values[0] as Long
                        toUtcMillis = values[1] as Long
                        val presetName = values[2] as String
                        selectedPreset = HistoryRange.entries.firstOrNull { range -> range.name == presetName }
                        selectedSensorIds = (values[3] as List<*>).filterIsInstance<String>().toSet()
                        showSensorPicker = values[4] as Boolean
                    }
                },
            )
    }
}

private const val MINUTE_MILLIS = 60_000L
