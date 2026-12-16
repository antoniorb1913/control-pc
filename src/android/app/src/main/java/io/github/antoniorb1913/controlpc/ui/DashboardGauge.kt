package io.github.antoniorb1913.controlpc.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.dashboard.DashboardMetric
import io.github.antoniorb1913.controlpc.dashboard.DashboardMetricState
import io.github.antoniorb1913.controlpc.dashboard.dashboardGaugeProgress
import io.github.antoniorb1913.controlpc.dashboard.formatDashboardNumber
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcColors

@Composable
internal fun DashboardTemperatureGauge(
    label: String,
    metric: DashboardMetric?,
    live: Boolean,
    colors: List<Color>,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val active = live && metric?.state == DashboardMetricState.Ok && metric.value != null
    val valueColor = if (active) ControlPcColors.TextPrimary else ControlPcColors.TextSecondary
    val labelColor = if (active) colors.first() else ControlPcColors.TextSecondary
    val valueText =
        metric?.value?.let { formatDashboardNumber(it) }
            ?: stringResource(R.string.dashboard_no_value)
    val unitText = metric?.unit?.takeIf { it.isNotBlank() } ?: CELSIUS_UNIT
    val stateLabel = dashboardMetricStateLabel(metric, live)

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier.size(size),
            contentAlignment = Alignment.Center,
        ) {
            DashboardGaugeRing(
                progress = if (active) dashboardGaugeProgress(metric.value) else null,
                colors = colors,
            )
            DashboardGaugeReadout(
                label = label,
                valueText = valueText,
                unitText = unitText,
                labelColor = labelColor,
                valueColor = valueColor,
            )
        }
        if (stateLabel != null) {
            DashboardGaugeStateLabel(stateLabel)
        }
    }
}

@Composable
private fun DashboardGaugeRing(
    progress: Float?,
    colors: List<Color>,
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        drawDashboardGauge(
            progress = progress,
            trackColor = ControlPcColors.Track,
            progressBrush =
                Brush.sweepGradient(
                    colors = colors,
                    center = center,
                ),
        )
    }
}

@Composable
private fun DashboardGaugeReadout(
    label: String,
    valueText: String,
    unitText: String,
    labelColor: Color,
    valueColor: Color,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = labelColor,
            maxLines = 1,
        )
        Row {
            Text(
                text = valueText,
                modifier = Modifier.alignByBaseline(),
                style = MaterialTheme.typography.titleLarge,
                color = valueColor,
                maxLines = 1,
            )
            Spacer(modifier = Modifier.width(2.dp))
            Text(
                text = unitText,
                modifier = Modifier.alignByBaseline(),
                style = MaterialTheme.typography.titleLarge,
                color = ControlPcColors.TextSecondary,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun DashboardGaugeStateLabel(stateLabel: String) {
    Text(
        text = stateLabel,
        modifier = Modifier.fillMaxWidth(),
        style = MaterialTheme.typography.labelSmall,
        color = ControlPcColors.TextSecondary,
        textAlign = TextAlign.Center,
        maxLines = 2,
    )
}

@Composable
internal fun dashboardMetricStateLabel(
    metric: DashboardMetric?,
    live: Boolean,
): String? =
    when {
        metric == null -> stringResource(R.string.dashboard_state_no_data)
        metric.state == DashboardMetricState.Ok && live && metric.value != null -> null
        metric.state == DashboardMetricState.Ok && live -> {
            stringResource(R.string.dashboard_state_no_data)
        }

        metric.state == DashboardMetricState.Ok -> stringResource(R.string.dashboard_state_not_live)
        metric.state == DashboardMetricState.NoDisponible -> {
            stringResource(R.string.dashboard_state_no_disponible)
        }

        metric.state == DashboardMetricState.Obsoleto -> stringResource(R.string.dashboard_state_obsoleto)
        metric.state == DashboardMetricState.Error -> stringResource(R.string.dashboard_state_error)
        else -> stringResource(R.string.dashboard_state_no_data)
    }

private const val CELSIUS_UNIT = "°C"
