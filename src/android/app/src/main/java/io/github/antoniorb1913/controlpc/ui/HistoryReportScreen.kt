package io.github.antoniorb1913.controlpc.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import io.github.antoniorb1913.controlpc.history.HistoryReportRequest
import io.github.antoniorb1913.controlpc.history.HistoryReportUiState
import io.github.antoniorb1913.controlpc.history.validateHistoryReportRequest
import io.github.antoniorb1913.controlpc.protocol.v1.SensorDescriptor
import java.time.ZoneId

@Composable
internal fun HistoryReportScreen(
    sensors: List<SensorDescriptor>,
    reportState: HistoryReportUiState,
    onBack: () -> Unit,
    onGenerate: (HistoryReportRequest) -> Unit,
    onResetReport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val form =
        rememberSaveable(saver = HistoryReportFormState.saver) {
            HistoryReportFormState(System.currentTimeMillis())
        }
    val zoneId = remember { ZoneId.systemDefault() }
    val selectedSensors =
        remember(sensors, form.selectedSensorIds) {
            selectedHistoryReportSensors(sensors, form.selectedSensorIds)
        }
    val selectedDescriptors =
        remember(sensors, form.selectedSensorIds) {
            selectedHistoryReportDescriptors(sensors, form.selectedSensorIds)
        }

    LaunchedEffect(Unit) {
        onResetReport()
    }
    LaunchedEffect(sensors) {
        if (sensors.isNotEmpty()) {
            val availableIds = sensors.map { sensor -> sensor.id }.toSet()
            val retainedIds =
                form.selectedSensorIds.filter { sensorId -> sensorId in availableIds }.toSet()
            if (retainedIds != form.selectedSensorIds) {
                form.selectedSensorIds = retainedIds
            }
        }
    }

    val validation =
        validateHistoryReportRequest(
            sensorCount = selectedSensors.size,
            fromUtcMillis = form.fromUtcMillis,
            toUtcMillis = form.toUtcMillis,
            nowMillis = System.currentTimeMillis(),
        )
    val generating = reportState.generating
    val canGenerate = validation == null && !generating

    HistoryReportContent(
        form = form,
        sensors = sensors,
        reportState = reportState,
        selectedDescriptors = selectedDescriptors,
        selectedSensors = selectedSensors,
        validation = validation,
        generating = generating,
        canGenerate = canGenerate,
        zoneId = zoneId,
        onBack = onBack,
        onGenerate = onGenerate,
        onResetReport = onResetReport,
        modifier = modifier,
    )
}
