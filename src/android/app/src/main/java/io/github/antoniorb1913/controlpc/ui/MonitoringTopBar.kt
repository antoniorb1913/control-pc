package io.github.antoniorb1913.controlpc.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcColors

@Composable
internal fun MonitoringTopBar(
    compact: Boolean,
    showAddChart: Boolean,
    canAddChart: Boolean,
    showHistory: Boolean,
    onBack: () -> Unit,
    onAddChart: () -> Unit,
    onOpenHistory: () -> Unit,
) {
    if (compact) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onBack) {
                    Text(stringResource(R.string.back))
                }
                MonitoringTitle(Modifier.weight(1f))
            }
            if (showHistory || showAddChart) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    MonitoringHeaderActions(
                        compact = true,
                        showHistory = showHistory,
                        showAddChart = showAddChart,
                        canAddChart = canAddChart,
                        onAddChart = onAddChart,
                        onOpenHistory = onOpenHistory,
                    )
                }
            }
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onBack) {
                Text(stringResource(R.string.back))
            }
            MonitoringTitle(Modifier.weight(1f))
            if (showHistory || showAddChart) {
                MonitoringHeaderActions(
                    compact = false,
                    showHistory = showHistory,
                    showAddChart = showAddChart,
                    canAddChart = canAddChart,
                    onAddChart = onAddChart,
                    onOpenHistory = onOpenHistory,
                )
            }
        }
    }
}

@Composable
private fun MonitoringTitle(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.dashboard_section_monitoring),
        modifier = modifier,
        style = MaterialTheme.typography.headlineSmall,
        color = ControlPcColors.TextPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun MonitoringHeaderActions(
    compact: Boolean,
    showHistory: Boolean,
    showAddChart: Boolean,
    canAddChart: Boolean,
    onAddChart: () -> Unit,
    onOpenHistory: () -> Unit,
) {
    if (showHistory) {
        TextButton(
            onClick = onOpenHistory,
            modifier = Modifier.testTag("monitoring-history"),
        ) {
            Text(stringResource(R.string.history_title))
        }
    }
    if (showAddChart) {
        TextButton(
            onClick = onAddChart,
            enabled = canAddChart,
            modifier = Modifier.testTag("monitoring-add-chart"),
        ) {
            Text(
                stringResource(
                    if (compact) R.string.monitoring_add_chart_short else R.string.monitoring_add_chart,
                ),
            )
        }
    }
}
