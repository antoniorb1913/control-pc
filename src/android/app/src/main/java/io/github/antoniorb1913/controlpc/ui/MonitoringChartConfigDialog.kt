package io.github.antoniorb1913.controlpc.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.monitoring.MONITORING_MAX_CHART_TITLE_LENGTH
import io.github.antoniorb1913.controlpc.monitoring.MonitoringChart
import io.github.antoniorb1913.controlpc.monitoring.SensorHistorySample
import io.github.antoniorb1913.controlpc.monitoring.isValidMonitoringChart
import io.github.antoniorb1913.controlpc.monitoring.resolveMonitoringRange
import io.github.antoniorb1913.controlpc.protocol.v1.SensorDescriptor
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcColors
import java.util.Locale

@Composable
internal fun MonitoringChartConfigDialog(
    chart: MonitoringChart,
    sensor: SensorDescriptor?,
    currentValue: Double?,
    history: List<SensorHistorySample>,
    onSave: (MonitoringChart) -> Unit,
    onDismiss: () -> Unit,
    onChangeSensor: ((MonitoringChart) -> Unit)? = null,
) {
    val unit = sensor?.unit?.trim().orEmpty()
    val unitLabel = unit.ifBlank { DASH }
    val form = remember(chart.id) { MonitoringChartForm(chart, history, currentValue, unit) }
    val requestSensorChange: (() -> Unit)? =
        onChangeSensor?.let { callback ->
            { form.buildUpdatedChart()?.let(callback) }
        }

    MonitoringDialog(
        title = stringResource(R.string.monitoring_chart_settings_title),
        onDismiss = onDismiss,
        heightFraction = CHART_CONFIG_DIALOG_HEIGHT_FRACTION,
        actions = {
            MonitoringChartActions(
                form = form,
                onDismiss = onDismiss,
                onSave = onSave,
            )
        },
    ) {
        MonitoringChartConfigContent(
            form = form,
            sensor = sensor,
            unitLabel = unitLabel,
            onChangeSensor = requestSensorChange,
        )
    }

    if (form.showColorPicker) {
        MonitoringColorPickerDialog(
            initialColorArgb = form.colorArgb,
            onAccept = form::onColorAccepted,
            onDismiss = form::onColorPickerDismissed,
        )
    }
}

@Composable
private fun MonitoringChartActions(
    form: MonitoringChartForm,
    onDismiss: () -> Unit,
    onSave: (MonitoringChart) -> Unit,
) {
    InteriorTextButton(
        text = stringResource(R.string.cancel),
        onClick = onDismiss,
        accent = ControlPcColors.TextSecondary,
        compact = true,
    )
    InteriorTextButton(
        text = stringResource(R.string.monitoring_chart_save),
        onClick = { form.buildUpdatedChart()?.let(onSave) },
        accent = ControlPcColors.MonitorAccent,
        compact = true,
    )
}

@Composable
private fun MonitoringChartConfigContent(
    form: MonitoringChartForm,
    sensor: SensorDescriptor?,
    unitLabel: String,
    onChangeSensor: (() -> Unit)?,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        if (maxWidth >= CHART_CONFIG_TWO_COLUMNS_MIN_WIDTH) {
            Row(horizontalArrangement = Arrangement.spacedBy(CHART_CONFIG_COLUMN_GAP)) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(CHART_CONFIG_SECTION_GAP),
                ) {
                    MonitoringChartSensorHeader(
                        sensor = sensor,
                        unitLabel = unitLabel,
                        onChangeSensor = onChangeSensor,
                    )
                    MonitoringChartAppearanceSection(
                        form = form,
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(CHART_CONFIG_SECTION_GAP),
                ) {
                    ChartColorSelector(form = form)
                    MonitoringChartRangeSection(form = form)
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(CHART_CONFIG_SENSOR_GAP)) {
                MonitoringChartSensorHeader(
                    sensor = sensor,
                    unitLabel = unitLabel,
                    onChangeSensor = onChangeSensor,
                )
                Column(verticalArrangement = Arrangement.spacedBy(CHART_CONFIG_SECTION_GAP)) {
                    MonitoringChartAppearanceSection(form = form)
                    ChartColorSelector(form = form)
                    MonitoringChartRangeSection(form = form)
                }
            }
        }
    }
}

internal class MonitoringChartForm(
    private val chart: MonitoringChart,
    history: List<SensorHistorySample>,
    currentValue: Double?,
    unit: String,
) {
    private val autoRange =
        resolveMonitoringRange(
            chart = chart.copy(rangeMin = null, rangeMax = null),
            history = history,
            currentValue = currentValue,
            unit = unit,
        )

    var type by mutableStateOf(chart.type)
    var titleText by mutableStateOf(chart.title.orEmpty())
    var colorArgb by mutableLongStateOf(chart.colorArgb)
    var useAutoRange by mutableStateOf(chart.rangeMin == null && chart.rangeMax == null)
    var minText by mutableStateOf(chart.rangeMin?.let(::formatRangeInput).orEmpty())
    var maxText by mutableStateOf(chart.rangeMax?.let(::formatRangeInput).orEmpty())
    val autoMinText: String
        get() = formatRangeInput(autoRange.min)
    val autoMaxText: String
        get() = formatRangeInput(autoRange.max)
    var rangeInvalid by mutableStateOf(false)
    var showColorPicker by mutableStateOf(false)

    fun onAutoRangeChange(checked: Boolean) {
        useAutoRange = checked
        if (!checked) {
            if (minText.isBlank()) {
                minText = formatRangeInput(autoRange.min)
            }
            if (maxText.isBlank()) {
                maxText = formatRangeInput(autoRange.max)
            }
        }
        rangeInvalid = false
    }

    fun onMinTextChange(value: String) {
        minText = value
        rangeInvalid = false
    }

    fun onTitleTextChange(value: String) {
        titleText = value.take(MONITORING_MAX_CHART_TITLE_LENGTH)
    }

    fun onMaxTextChange(value: String) {
        maxText = value
        rangeInvalid = false
    }

    fun onColorAccepted(selectedArgb: Long) {
        colorArgb = selectedArgb
        showColorPicker = false
    }

    fun onColorPickerDismissed() {
        showColorPicker = false
    }

    fun buildUpdatedChart(): MonitoringChart? {
        val range = buildRange()
        val updated =
            range?.let {
                chart.copy(
                    type = type,
                    title = titleText.trim().ifEmpty { null },
                    colorArgb = colorArgb,
                    rangeMin = it.first,
                    rangeMax = it.second,
                )
            }
        return if (updated != null && isValidMonitoringChart(updated)) {
            updated
        } else {
            rangeInvalid = true
            null
        }
    }

    private fun buildRange(): Pair<Double?, Double?>? {
        if (useAutoRange) {
            return null to null
        }
        val min = parseRangeInput(minText)
        val max = parseRangeInput(maxText)
        return if (min == null || max == null || max <= min) null else min to max
    }
}

private fun parseRangeInput(value: String): Double? =
    value
        .trim()
        .replace(',', '.')
        .toDoubleOrNull()
        ?.takeIf { it.isFinite() }

private fun formatRangeInput(value: Double): String =
    (
        if (value.isFinite()) {
            if (value % 1.0 == 0.0) {
                value.toLong().toString()
            } else {
                String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
            }
        } else {
            ""
        }
    ).replace('.', ',')

private val CHART_CONFIG_TWO_COLUMNS_MIN_WIDTH = 520.dp
private val CHART_CONFIG_COLUMN_GAP = 20.dp
private val CHART_CONFIG_SECTION_GAP = 8.dp
private val CHART_CONFIG_SENSOR_GAP = 12.dp
private const val CHART_CONFIG_DIALOG_HEIGHT_FRACTION = 0.94f
private const val DASH = "—"
