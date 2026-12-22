@file:Suppress("MagicNumber")

package io.github.antoniorb1913.controlpc.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.monitoring.MonitoringChartType
import io.github.antoniorb1913.controlpc.protocol.v1.SensorDescriptor
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcColors

@Composable
internal fun MonitoringChartSensorHeader(
    sensor: SensorDescriptor?,
    unitLabel: String,
    onChangeSensor: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val unitText = stringResource(R.string.monitoring_chart_unit, unitLabel)
    val metadata =
        listOfNotNull(
            sensor?.hardwareName?.trim()?.takeIf { it.isNotEmpty() },
            unitText,
        ).joinToString(" · ")
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .interiorGlassPanel(
                    accent = ControlPcColors.MonitorAccent,
                    cornerRadius = SENSOR_CARD_CORNER_RADIUS,
                    elevated = false,
                ).padding(SENSOR_CARD_PADDING),
        verticalArrangement = Arrangement.spacedBy(SENSOR_INFO_GAP),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SENSOR_CARD_GAP),
        ) {
            Text(
                text = sensor?.name.orEmpty().ifBlank { stringResource(R.string.monitoring_sensor_unavailable) },
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (onChangeSensor != null) {
                InteriorTextButton(
                    text = stringResource(R.string.monitoring_change_sensor),
                    onClick = onChangeSensor,
                    accent = ControlPcColors.MonitorAccent,
                    compact = true,
                    modifier = Modifier.testTag("monitoring-change-sensor"),
                )
            }
        }
        Text(
            text = metadata,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun MonitoringChartAppearanceSection(
    form: MonitoringChartForm,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(SECTION_GAP),
    ) {
        OutlinedTextField(
            value = form.titleText,
            onValueChange = form::onTitleTextChange,
            modifier = Modifier.fillMaxWidth().testTag("monitoring-chart-title"),
            label = { Text(stringResource(R.string.monitoring_chart_title)) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = interiorTextFieldColors(ControlPcColors.MonitorAccent),
        )
        ChartTypeSelector(form = form)
    }
}

@Composable
internal fun MonitoringChartRangeSection(
    form: MonitoringChartForm,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(SECTION_GAP),
    ) {
        AutoRangeRow(form = form)
        RangeFields(form = form, enabled = !form.useAutoRange)
        if (!form.useAutoRange && form.rangeInvalid) {
            Text(
                text = stringResource(R.string.monitoring_chart_range_invalid),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun ChartTypeSelector(form: MonitoringChartForm) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(CHIP_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.monitoring_chart_type),
            style = MaterialTheme.typography.labelLarge,
        )
        MonitoringChartType.entries.forEach { entry ->
            FilterChip(
                selected = form.type == entry,
                onClick = { form.type = entry },
                modifier = Modifier.testTag("monitoring-chart-type-${entry.name}"),
                label = { Text(monitoringChartTypeLabel(entry)) },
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
}

@Composable
internal fun ChartColorSelector(form: MonitoringChartForm) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier
                    .weight(1f)
                    .height(COLOR_PREVIEW_HEIGHT)
                    .clip(RoundedCornerShape(COLOR_PREVIEW_CORNER_RADIUS))
                    .background(Brush.horizontalGradient(monitoringGradient(form.colorArgb)))
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant,
                        shape = RoundedCornerShape(COLOR_PREVIEW_CORNER_RADIUS),
                    ),
        )
        Spacer(modifier = Modifier.width(SPACER_GAP))
        InteriorTextButton(
            text = stringResource(R.string.monitoring_chart_choose_color),
            onClick = { form.showColorPicker = true },
            accent = ControlPcColors.MonitorAccent,
            compact = true,
        )
    }
}

@Composable
private fun AutoRangeRow(form: MonitoringChartForm) {
    val autoRangeLabel = stringResource(R.string.monitoring_chart_auto_range)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = autoRangeLabel,
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = form.useAutoRange,
            onCheckedChange = form::onAutoRangeChange,
            colors =
                SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = ControlPcColors.MonitorAccent.copy(alpha = 0.78f),
                    uncheckedThumbColor = ControlPcColors.TextSecondary,
                    uncheckedTrackColor = ControlPcColors.SurfaceHigh,
                    uncheckedBorderColor = ControlPcColors.Border,
                ),
            modifier =
                Modifier.semantics {
                    contentDescription = autoRangeLabel
                },
        )
    }
}

@Composable
private fun RangeFields(
    form: MonitoringChartForm,
    enabled: Boolean,
) {
    val minText = if (form.useAutoRange) form.autoMinText else form.minText
    val maxText = if (form.useAutoRange) form.autoMaxText else form.maxText
    Row(horizontalArrangement = Arrangement.spacedBy(FIELD_GAP)) {
        RangeField(
            value = minText,
            label = stringResource(R.string.monitoring_chart_min),
            onValueChange = form::onMinTextChange,
            enabled = enabled,
            modifier = Modifier.weight(1f).testTag("monitoring-chart-min"),
        )
        RangeField(
            value = maxText,
            label = stringResource(R.string.monitoring_chart_max),
            onValueChange = form::onMaxTextChange,
            enabled = enabled,
            modifier = Modifier.weight(1f).testTag("monitoring-chart-max"),
        )
    }
}

@Composable
private fun RangeField(
    value: String,
    label: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        label = { Text(label) },
        singleLine = true,
        enabled = enabled,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        shape = RoundedCornerShape(14.dp),
        colors = interiorTextFieldColors(ControlPcColors.MonitorAccent),
    )
}

@Composable
internal fun monitoringChartTypeLabel(type: MonitoringChartType): String =
    when (type) {
        MonitoringChartType.Circular -> stringResource(R.string.monitoring_chart_type_circular)
        MonitoringChartType.Bars -> stringResource(R.string.monitoring_chart_type_bars)
        MonitoringChartType.Line -> stringResource(R.string.monitoring_chart_type_line)
    }

private val SECTION_GAP = 8.dp
private val SENSOR_INFO_GAP = 2.dp
private val SENSOR_CARD_CORNER_RADIUS = 14.dp
private val SENSOR_CARD_PADDING = 8.dp
private val SENSOR_CARD_GAP = 8.dp
private val CHIP_GAP = 8.dp
private val FIELD_GAP = 8.dp
private val SPACER_GAP = 8.dp
private val COLOR_PREVIEW_HEIGHT = 28.dp
private val COLOR_PREVIEW_CORNER_RADIUS = 8.dp
