@file:Suppress("MagicNumber")

package io.github.antoniorb1913.controlpc.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.monitoring.MonitoringChart
import io.github.antoniorb1913.controlpc.protocol.v1.SensorDescriptor
import io.github.antoniorb1913.controlpc.protocol.v1.SensorReading
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcColors

@Composable
internal fun MonitoringProfileChartRow(
    chart: MonitoringChart,
    sensor: SensorDescriptor?,
    reading: SensorReading?,
    onRemoveChart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val chartColor = Color(chart.colorArgb)
    val shape = RoundedCornerShape(PROFILE_CHART_ROW_CORNER_RADIUS)
    val currentValue = reading.monitoringCurrentValue()
    val valueText = formatMonitoringValue(currentValue, sensor?.unit?.trim().orEmpty())

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .testTag("monitoring-profile-chart-${chart.id}")
                .clip(shape)
                .background(Color.White.copy(alpha = PROFILE_CHART_ROW_BACKGROUND_ALPHA))
                .border(1.dp, chartColor.copy(alpha = PROFILE_CHART_ROW_BORDER_ALPHA), shape)
                .padding(
                    horizontal = PROFILE_CHART_ROW_HORIZONTAL_PADDING,
                    vertical = PROFILE_CHART_ROW_VERTICAL_PADDING,
                ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier
                    .size(PROFILE_CHART_ROW_ACCENT_SIZE)
                    .clip(CircleShape)
                    .background(chartColor),
        )
        Spacer(modifier = Modifier.width(PROFILE_CHART_ROW_ACCENT_GAP))
        ProfileChartRowInfo(chart = chart, sensor = sensor, modifier = Modifier.weight(1f))
        Spacer(modifier = Modifier.width(PROFILE_CHART_ROW_VALUE_GAP))
        Text(
            text = valueText,
            style = MaterialTheme.typography.titleMedium,
            color = if (currentValue == null) ControlPcColors.TextSecondary else ControlPcColors.TextPrimary,
            maxLines = 1,
        )
        TextButton(
            onClick = onRemoveChart,
            modifier = Modifier.testTag("monitoring-remove-chart-${chart.id}"),
        ) {
            Text(
                text = stringResource(R.string.monitoring_chart_remove),
                color = ControlPcColors.Error,
            )
        }
    }
}

@Composable
private fun ProfileChartRowInfo(
    chart: MonitoringChart,
    sensor: SensorDescriptor?,
    modifier: Modifier = Modifier,
) {
    val sensorName = sensor?.name?.trim().orEmpty()
    val customTitle = chart.title?.trim().orEmpty()
    val typeLabel = monitoringChartTypeLabel(chart.type)
    val subtitle =
        if (customTitle.isNotEmpty() && sensorName.isNotEmpty() && customTitle != sensorName) {
            "$typeLabel · $sensorName"
        } else {
            typeLabel
        }
    Column(modifier = modifier) {
        Text(
            text = monitoringChartTitle(chart, sensor),
            style = MaterialTheme.typography.titleMedium,
            color = ControlPcColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = ControlPcColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private val PROFILE_CHART_ROW_CORNER_RADIUS = 14.dp
private val PROFILE_CHART_ROW_HORIZONTAL_PADDING = 14.dp
private val PROFILE_CHART_ROW_VERTICAL_PADDING = 10.dp
private val PROFILE_CHART_ROW_ACCENT_SIZE = 10.dp
private val PROFILE_CHART_ROW_ACCENT_GAP = 10.dp
private val PROFILE_CHART_ROW_VALUE_GAP = 10.dp
private const val PROFILE_CHART_ROW_BACKGROUND_ALPHA = 0.045f
private const val PROFILE_CHART_ROW_BORDER_ALPHA = 0.4f
