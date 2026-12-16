package io.github.antoniorb1913.controlpc.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.dashboard.DashboardGroup
import io.github.antoniorb1913.controlpc.dashboard.DashboardMetric
import io.github.antoniorb1913.controlpc.dashboard.DashboardMetricKind
import io.github.antoniorb1913.controlpc.dashboard.DashboardMetricState
import io.github.antoniorb1913.controlpc.dashboard.DashboardVolume
import io.github.antoniorb1913.controlpc.dashboard.dashboardGaugeProgress
import io.github.antoniorb1913.controlpc.dashboard.dashboardVolumeDriveLetter
import io.github.antoniorb1913.controlpc.dashboard.formatDashboardBytes
import io.github.antoniorb1913.controlpc.dashboard.formatDashboardNumber

@Composable
internal fun DashboardGroupCard(
    group: DashboardGroup?,
    reference: String,
    wide: Boolean,
    live: Boolean,
    modifier: Modifier = Modifier,
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = dashboardGroupLabel(group?.id ?: reference),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            when {
                group == null -> {
                    DashboardCardMessage(stringResource(R.string.dashboard_group_missing))
                }

                group.metrics.isEmpty() -> {
                    DashboardCardMessage(stringResource(R.string.dashboard_no_metrics))
                }

                else -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        group.metrics.forEach { metric ->
                            DashboardMetricGauge(
                                metric = metric,
                                wide = wide,
                                live = live,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun DashboardVolumeCard(
    volume: DashboardVolume?,
    reference: String,
    wide: Boolean,
    live: Boolean,
    modifier: Modifier = Modifier,
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DashboardVolumeHeader(volume = volume, reference = reference)

            if (volume == null) {
                DashboardCardMessage(stringResource(R.string.dashboard_volume_missing))
            } else {
                DashboardVolumeBody(volume = volume, wide = wide, live = live)
            }
        }
    }
}

@Composable
private fun DashboardVolumeHeader(
    volume: DashboardVolume?,
    reference: String,
) {
    val driveLetter =
        volume?.driveLetter?.takeIf { it.isNotBlank() }
            ?: dashboardVolumeDriveLetter(reference)
            ?: stringResource(R.string.dashboard_volume_fallback)
    val description =
        listOfNotNull(
            volume?.label?.trim()?.takeIf { it.isNotEmpty() },
            volume?.fileSystem?.trim()?.takeIf { it.isNotEmpty() },
        ).joinToString(" · ")

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = driveLetter,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (description.isNotEmpty()) {
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DashboardVolumeBody(
    volume: DashboardVolume,
    wide: Boolean,
    live: Boolean,
) {
    val gaugeSize = if (wide) WIDE_GAUGE_SIZE else COMPACT_GAUGE_SIZE

    if (wide) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DashboardUsedGauge(volume = volume, live = live, gaugeSize = gaugeSize)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                DashboardVolumeDetails(volume)
            }
        }
    } else {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DashboardUsedGauge(volume = volume, live = live, gaugeSize = gaugeSize)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                DashboardVolumeDetails(volume)
            }
        }
    }
}

@Composable
private fun DashboardUsedGauge(
    volume: DashboardVolume,
    live: Boolean,
    gaugeSize: Dp,
) {
    DashboardGauge(
        label = stringResource(R.string.dashboard_volume_used),
        valueText = formatDashboardNumber(volume.usedPercent.toDouble()),
        unitText = PERCENT_UNIT,
        progress = dashboardGaugeProgress(volume.usedPercent.toDouble()),
        stateLabel = if (live) null else stringResource(R.string.dashboard_state_not_live),
        active = live,
        gaugeSize = gaugeSize,
    )
}

@Composable
private fun DashboardVolumeDetails(volume: DashboardVolume) {
    Text(
        text =
            stringResource(
                R.string.dashboard_volume_space_format,
                formatDashboardBytes(volume.freeBytes),
                formatDashboardBytes(volume.totalBytes),
            ),
        style = MaterialTheme.typography.bodySmall,
    )

    val temperature = volume.temperature
    if (temperature == null) {
        Text(
            text = stringResource(R.string.dashboard_volume_temperature_unavailable),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }

    val temperatureText =
        temperature.value?.let { value ->
            "${formatDashboardNumber(value)} ${temperature.unit.ifBlank { CELSIUS_UNIT }}"
        } ?: stringResource(R.string.dashboard_no_value)
    Text(
        text = stringResource(R.string.dashboard_volume_temperature_format, temperatureText),
        style = MaterialTheme.typography.bodySmall,
    )

    val temperatureState = metricStateLabel(temperature.state, live = true)
    if (temperatureState != null) {
        Text(
            text = temperatureState,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun DashboardMetricGauge(
    metric: DashboardMetric,
    wide: Boolean,
    live: Boolean,
    modifier: Modifier = Modifier,
) {
    val value = metric.value
    DashboardGauge(
        label = metricLabel(metric.kind),
        valueText = value?.let { formatDashboardNumber(it) } ?: stringResource(R.string.dashboard_no_value),
        unitText = if (value != null) metric.unit else "",
        progress = if (value != null) dashboardGaugeProgress(value) else null,
        stateLabel = metricStateLabel(metric.state, live),
        active = live && metric.state == DashboardMetricState.Ok,
        gaugeSize = if (wide) WIDE_GAUGE_SIZE else COMPACT_GAUGE_SIZE,
        modifier = modifier,
    )
}

@Composable
private fun DashboardGauge(
    label: String,
    valueText: String,
    unitText: String,
    progress: Float?,
    stateLabel: String?,
    active: Boolean,
    gaugeSize: Dp,
    modifier: Modifier = Modifier,
) {
    val trackColor = MaterialTheme.colorScheme.outlineVariant
    val progressColor = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    val valueColor = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
    val valueStyle =
        if (gaugeSize >= LARGE_GAUGE_THRESHOLD) {
            MaterialTheme.typography.titleLarge
        } else {
            MaterialTheme.typography.titleMedium
        }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier.size(gaugeSize),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawDashboardGauge(
                    progress = progress,
                    trackColor = trackColor,
                    progressColor = progressColor,
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = valueText,
                    style = valueStyle,
                    color = valueColor,
                    maxLines = 1,
                )
                if (unitText.isNotEmpty()) {
                    Text(
                        text = unitText,
                        style = MaterialTheme.typography.labelSmall,
                        color = valueColor,
                        maxLines = 1,
                    )
                }
            }
        }

        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (stateLabel != null) {
            Text(
                text = stateLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun DashboardCardMessage(message: String) {
    Text(
        text = message,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun metricLabel(kind: DashboardMetricKind): String =
    when (kind) {
        DashboardMetricKind.Usage -> stringResource(R.string.dashboard_metric_usage)
        DashboardMetricKind.Temperature -> stringResource(R.string.dashboard_metric_temperature)
    }

@Composable
private fun metricStateLabel(
    state: DashboardMetricState,
    live: Boolean,
): String? =
    when {
        state == DashboardMetricState.Ok && live -> null
        state == DashboardMetricState.Ok -> stringResource(R.string.dashboard_state_not_live)
        state == DashboardMetricState.NoDisponible -> stringResource(R.string.dashboard_state_no_disponible)
        state == DashboardMetricState.Obsoleto -> stringResource(R.string.dashboard_state_obsoleto)
        state == DashboardMetricState.Error -> stringResource(R.string.dashboard_state_error)
        else -> stringResource(R.string.dashboard_state_no_data)
    }

private val COMPACT_GAUGE_SIZE = 60.dp
private val WIDE_GAUGE_SIZE = 96.dp
private val LARGE_GAUGE_THRESHOLD = 80.dp
private const val PERCENT_UNIT = "%"
private const val CELSIUS_UNIT = "°C"
