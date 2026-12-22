@file:Suppress("LongMethod", "MagicNumber")

package io.github.antoniorb1913.controlpc.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.history.HistoryRange
import io.github.antoniorb1913.controlpc.history.HistoryReportRequest
import io.github.antoniorb1913.controlpc.history.HistoryReportSensorInfo
import io.github.antoniorb1913.controlpc.history.HistoryReportUiState
import io.github.antoniorb1913.controlpc.history.HistoryReportValidationError
import io.github.antoniorb1913.controlpc.protocol.v1.SensorDescriptor
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcColors
import java.time.ZoneId

@Composable
internal fun HistoryReportContent(
    form: HistoryReportFormState,
    sensors: List<SensorDescriptor>,
    reportState: HistoryReportUiState,
    selectedDescriptors: List<SensorDescriptor>,
    selectedSensors: List<HistoryReportSensorInfo>,
    validation: HistoryReportValidationError?,
    generating: Boolean,
    canGenerate: Boolean,
    zoneId: ZoneId,
    onBack: () -> Unit,
    onGenerate: (HistoryReportRequest) -> Unit,
    onResetReport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .fillMaxSize()
                .testTag("report-screen"),
    ) {
        InteriorBackdrop(
            accent = ControlPcColors.MonitorAccent,
            modifier = Modifier.matchParentSize(),
        )
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .padding(horizontal = REPORT_SCREEN_HORIZONTAL_PADDING, vertical = REPORT_SCREEN_VERTICAL_PADDING),
        ) {
            HistoryReportTopBar(onBack = onBack)
            PortraitHeaderSpacing()
            HistoryReportFormContent(
                form = form,
                reportState = reportState,
                selectedDescriptors = selectedDescriptors,
                selectedSensors = selectedSensors,
                validation = validation,
                generating = generating,
                canGenerate = canGenerate,
                zoneId = zoneId,
                onGenerate = onGenerate,
                onResetReport = onResetReport,
                modifier = Modifier.fillMaxWidth().weight(1f),
            )
        }
    }

    if (form.showSensorPicker) {
        HistoryReportSensorPickerDialog(
            sensors = sensors,
            selectedIds = form.selectedSensorIds,
            onToggleSensor = { sensorId ->
                form.toggleSensor(sensorId)
                onResetReport()
            },
            onDone = { form.showSensorPicker = false },
        )
    }
}

@Composable
private fun HistoryReportFormContent(
    form: HistoryReportFormState,
    reportState: HistoryReportUiState,
    selectedDescriptors: List<SensorDescriptor>,
    selectedSensors: List<HistoryReportSensorInfo>,
    validation: HistoryReportValidationError?,
    generating: Boolean,
    canGenerate: Boolean,
    zoneId: ZoneId,
    onGenerate: (HistoryReportRequest) -> Unit,
    onResetReport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val useTwoColumns = maxWidth >= REPORT_WIDE_LAYOUT_MIN_WIDTH
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
        ) {
            Spacer(modifier = Modifier.height(REPORT_FORM_TOP_GAP))
            if (useTwoColumns) {
                HistoryReportWideColumns(
                    form = form,
                    reportState = reportState,
                    selectedDescriptors = selectedDescriptors,
                    selectedSensors = selectedSensors,
                    validation = validation,
                    generating = generating,
                    canGenerate = canGenerate,
                    zoneId = zoneId,
                    onGenerate = onGenerate,
                    onResetReport = onResetReport,
                )
            } else {
                HistoryReportNarrowColumns(
                    form = form,
                    reportState = reportState,
                    selectedDescriptors = selectedDescriptors,
                    selectedSensors = selectedSensors,
                    validation = validation,
                    generating = generating,
                    canGenerate = canGenerate,
                    zoneId = zoneId,
                    onGenerate = onGenerate,
                    onResetReport = onResetReport,
                )
            }
        }
    }
}

@Composable
private fun HistoryReportWideColumns(
    form: HistoryReportFormState,
    reportState: HistoryReportUiState,
    selectedDescriptors: List<SensorDescriptor>,
    selectedSensors: List<HistoryReportSensorInfo>,
    validation: HistoryReportValidationError?,
    generating: Boolean,
    canGenerate: Boolean,
    zoneId: ZoneId,
    onGenerate: (HistoryReportRequest) -> Unit,
    onResetReport: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(REPORT_WIDE_COLUMN_GAP),
    ) {
        Column(modifier = Modifier.weight(REPORT_SENSOR_COLUMN_WEIGHT)) {
            HistoryReportSensorsSection(
                selectedDescriptors = selectedDescriptors,
                generating = generating,
                onChooseSensors = { form.showSensorPicker = true },
            )
            HistoryReportActions(
                form = form,
                selectedSensors = selectedSensors,
                validation = validation,
                canGenerate = canGenerate,
                reportState = reportState,
                onGenerate = onGenerate,
            )
        }
        Column(modifier = Modifier.weight(REPORT_PERIOD_COLUMN_WEIGHT)) {
            HistoryReportPeriodSection(
                form = form,
                generating = generating,
                onResetReport = onResetReport,
                zoneId = zoneId,
            )
        }
    }
}

@Composable
private fun HistoryReportNarrowColumns(
    form: HistoryReportFormState,
    reportState: HistoryReportUiState,
    selectedDescriptors: List<SensorDescriptor>,
    selectedSensors: List<HistoryReportSensorInfo>,
    validation: HistoryReportValidationError?,
    generating: Boolean,
    canGenerate: Boolean,
    zoneId: ZoneId,
    onGenerate: (HistoryReportRequest) -> Unit,
    onResetReport: () -> Unit,
) {
    HistoryReportSensorsSection(
        selectedDescriptors = selectedDescriptors,
        generating = generating,
        onChooseSensors = { form.showSensorPicker = true },
    )
    Spacer(modifier = Modifier.height(REPORT_SECTION_GAP))
    HistoryReportPeriodSection(
        form = form,
        generating = generating,
        onResetReport = onResetReport,
        zoneId = zoneId,
    )
    HistoryReportActions(
        form = form,
        selectedSensors = selectedSensors,
        validation = validation,
        canGenerate = canGenerate,
        reportState = reportState,
        onGenerate = onGenerate,
    )
}

@Composable
private fun HistoryReportActions(
    form: HistoryReportFormState,
    selectedSensors: List<HistoryReportSensorInfo>,
    validation: HistoryReportValidationError?,
    canGenerate: Boolean,
    reportState: HistoryReportUiState,
    onGenerate: (HistoryReportRequest) -> Unit,
) {
    validation?.let { error ->
        Text(
            text = historyReportValidationMessage(error),
            modifier = Modifier.fillMaxWidth().testTag("report-validation"),
            style = MaterialTheme.typography.bodyLarge,
            color = ControlPcColors.Error,
        )
        Spacer(modifier = Modifier.height(REPORT_FIELD_GAP))
    }
    Spacer(modifier = Modifier.height(REPORT_SECTION_GAP))
    InteriorPrimaryButton(
        text = stringResource(R.string.report_generate),
        onClick = {
            onGenerate(
                HistoryReportRequest(
                    sensors = selectedSensors,
                    fromUtcMillis = form.fromUtcMillis,
                    toUtcMillis = form.toUtcMillis,
                ),
            )
        },
        enabled = canGenerate,
        modifier =
            Modifier
                .fillMaxWidth()
                .height(REPORT_PRIMARY_BUTTON_HEIGHT)
                .testTag("report-generate"),
        accent = ControlPcColors.MonitorAccent,
    )
    HistoryReportStatusMessage(reportState = reportState)
    Spacer(modifier = Modifier.height(REPORT_SECTION_GAP))
}

@Composable
private fun HistoryReportTopBar(onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        InteriorTextButton(
            text = stringResource(R.string.back),
            onClick = onBack,
            accent = ControlPcColors.MonitorAccent,
            compact = true,
            modifier = Modifier.testTag("report-back"),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = stringResource(R.string.report_title),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.headlineMedium,
            color = ControlPcColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun HistoryReportSensorsSection(
    selectedDescriptors: List<SensorDescriptor>,
    generating: Boolean,
    onChooseSensors: () -> Unit,
) {
    Text(
        text = stringResource(R.string.report_sensors_section),
        style = MaterialTheme.typography.titleLarge,
        color = ControlPcColors.TextPrimary,
    )
    Spacer(modifier = Modifier.height(REPORT_INNER_GAP))
    Text(
        text = historyReportSensorsPreview(selectedDescriptors),
        modifier = Modifier.fillMaxWidth().testTag("report-sensors-summary"),
        style = MaterialTheme.typography.bodyMedium,
        color = ControlPcColors.TextSecondary,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
    )
    InteriorTextButton(
        text =
            if (selectedDescriptors.isEmpty()) {
                stringResource(R.string.report_sensors_choose)
            } else {
                stringResource(R.string.report_sensors_choose_count, selectedDescriptors.size)
            },
        onClick = onChooseSensors,
        accent = ControlPcColors.MonitorAccent,
        enabled = !generating,
        compact = true,
        modifier = Modifier.testTag("report-choose-sensors"),
    )
}

@Composable
private fun historyReportSensorsPreview(selectedDescriptors: List<SensorDescriptor>): String {
    if (selectedDescriptors.isEmpty()) {
        return stringResource(R.string.report_sensors_none)
    }
    val visibleNames =
        selectedDescriptors
            .take(PREVIEW_SENSOR_COUNT)
            .joinToString(separator = ", ") { sensor -> sensor.name.trim().ifEmpty { sensor.id } }
    val remaining = selectedDescriptors.size - PREVIEW_SENSOR_COUNT
    return if (remaining > 0) {
        "$visibleNames ${stringResource(R.string.report_sensors_more, remaining)}"
    } else {
        visibleNames
    }
}

@Composable
private fun HistoryReportPeriodSection(
    form: HistoryReportFormState,
    generating: Boolean,
    onResetReport: () -> Unit,
    zoneId: ZoneId,
) {
    val context = LocalContext.current
    Text(
        text = stringResource(R.string.report_period_section),
        style = MaterialTheme.typography.titleLarge,
        color = ControlPcColors.TextPrimary,
    )
    Spacer(modifier = Modifier.height(REPORT_INNER_GAP))
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(REPORT_RANGE_CHIP_GAP),
    ) {
        HistoryRange.entries.forEach { range ->
            FilterChip(
                selected = form.selectedPreset == range,
                onClick = {
                    form.applyPreset(range, System.currentTimeMillis())
                    onResetReport()
                },
                enabled = !generating,
                modifier = Modifier.testTag("report-period-${range.cacheKey}"),
                label = { Text(historyReportRangeLabel(range), style = MaterialTheme.typography.titleMedium) },
                colors =
                    FilterChipDefaults.filterChipColors(
                        containerColor = Color(0x330A1628),
                        labelColor = ControlPcColors.TextSecondary,
                        selectedContainerColor = ControlPcColors.MonitorAccent.copy(alpha = 0.2f),
                        selectedLabelColor = ControlPcColors.MonitorAccent,
                    ),
            )
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(REPORT_DATE_FIELD_GAP),
    ) {
        HistoryReportDateTimeField(
            label = stringResource(R.string.report_period_from),
            value = formatHistoryReportDateTime(form.fromUtcMillis, zoneId),
            enabled = !generating,
            testTag = "report-from",
            onClick = {
                pickHistoryReportDateTime(context, form.fromUtcMillis) { timestamp ->
                    form.setFrom(timestamp)
                    onResetReport()
                }
            },
            modifier = Modifier.weight(1f),
        )
        HistoryReportDateTimeField(
            label = stringResource(R.string.report_period_to),
            value = formatHistoryReportDateTime(form.toUtcMillis, zoneId),
            enabled = !generating,
            testTag = "report-to",
            onClick = {
                pickHistoryReportDateTime(context, form.toUtcMillis) { timestamp ->
                    form.setTo(timestamp)
                    onResetReport()
                }
            },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun historyReportRangeLabel(range: HistoryRange): String =
    stringResource(
        when (range) {
            HistoryRange.OneHour -> R.string.history_range_hour
            HistoryRange.SixHours -> R.string.history_range_six_hours
            HistoryRange.TwentyFourHours -> R.string.history_range_day
            HistoryRange.SevenDays -> R.string.history_range_week
        },
    )

@Composable
private fun HistoryReportDateTimeField(
    label: String,
    value: String,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = ControlPcColors.TextSecondary,
        )
        OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .testTag(testTag)
                    .interiorGlassPanel(
                        accent = ControlPcColors.MonitorAccent,
                        cornerRadius = 14.dp,
                        elevated = false,
                    ),
            shape = RoundedCornerShape(14.dp),
            border = null,
            colors =
                ButtonDefaults.outlinedButtonColors(
                    contentColor = ControlPcColors.TextPrimary,
                    disabledContentColor = ControlPcColors.TextSecondary.copy(alpha = 0.5f),
                ),
            contentPadding =
                PaddingValues(
                    horizontal = REPORT_DATE_FIELD_HORIZONTAL_PADDING,
                    vertical = 0.dp,
                ),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private const val PREVIEW_SENSOR_COUNT = 3
private val REPORT_SCREEN_HORIZONTAL_PADDING = 20.dp
private val REPORT_SCREEN_VERTICAL_PADDING = 14.dp
private val REPORT_FORM_TOP_GAP = 16.dp
private val REPORT_SECTION_GAP = 20.dp
private val REPORT_INNER_GAP = 8.dp
private val REPORT_FIELD_GAP = 12.dp
private val REPORT_RANGE_CHIP_GAP = 12.dp
private val REPORT_DATE_FIELD_GAP = 12.dp
private val REPORT_DATE_FIELD_HORIZONTAL_PADDING = 10.dp
private val REPORT_WIDE_LAYOUT_MIN_WIDTH = 600.dp
private val REPORT_WIDE_COLUMN_GAP = 32.dp
private const val REPORT_SENSOR_COLUMN_WEIGHT = 0.4f
private const val REPORT_PERIOD_COLUMN_WEIGHT = 0.6f
private val REPORT_PRIMARY_BUTTON_HEIGHT = 56.dp
