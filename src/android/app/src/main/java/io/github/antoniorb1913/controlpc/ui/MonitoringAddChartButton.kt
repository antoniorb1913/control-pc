package io.github.antoniorb1913.controlpc.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcColors

@Composable
internal fun MonitoringAddChartButton(
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = PROFILE_CHART_ADD_MIN_HEIGHT)
                .testTag("monitoring-add-chart"),
        shape = RoundedCornerShape(PROFILE_CHART_ADD_CORNER_RADIUS),
        border =
            BorderStroke(
                PROFILE_CHART_ADD_BORDER_WIDTH,
                ControlPcColors.MonitorAccent.copy(alpha = if (enabled) 0.55f else 0.20f),
            ),
        colors =
            ButtonDefaults.outlinedButtonColors(
                containerColor = Color.Transparent,
                contentColor = ControlPcColors.MonitorAccent,
                disabledContentColor = ControlPcColors.TextSecondary.copy(alpha = 0.45f),
            ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(
            text = stringResource(R.string.monitoring_add_chart),
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private val PROFILE_CHART_ADD_MIN_HEIGHT = 52.dp
private val PROFILE_CHART_ADD_CORNER_RADIUS = 16.dp
private val PROFILE_CHART_ADD_BORDER_WIDTH = 1.dp
