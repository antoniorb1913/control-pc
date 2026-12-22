package io.github.antoniorb1913.controlpc.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
    showHistory: Boolean,
    onBack: () -> Unit,
    onOpenHistory: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        InteriorTextButton(
            text = stringResource(R.string.back),
            onClick = onBack,
            accent = ControlPcColors.MonitorAccent,
            compact = true,
        )
        Spacer(modifier = Modifier.width(6.dp))
        MonitoringTitle(Modifier.weight(1f))
        if (!compact && showHistory) {
            InteriorTextButton(
                text = stringResource(R.string.history_title),
                onClick = onOpenHistory,
                accent = ControlPcColors.MonitorAccent,
                compact = true,
                modifier = Modifier.testTag("monitoring-history"),
            )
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
