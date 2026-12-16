package io.github.antoniorb1913.controlpc.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.dashboard.DashboardTemperaturePreview
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcColors

@Composable
internal fun MonitoringSectionCard(
    preview: DashboardTemperaturePreview,
    live: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    DashboardSectionCard(
        title = stringResource(R.string.dashboard_section_monitoring),
        accent = ControlPcColors.Cyan,
        colors = listOf(ControlPcColors.MonitorTop, ControlPcColors.MonitorBottom),
        onClick = onClick,
        modifier = modifier,
        titleIcon = { iconModifier -> MonitoringIllustration(iconModifier, withHalo = false) },
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            val gaugeSize = dashboardGaugeSize(maxWidth, maxHeight)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(CARD_GAUGE_GAP),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DashboardTemperatureGauge(
                    label = stringResource(R.string.dashboard_group_cpu),
                    metric = preview.cpu,
                    live = live,
                    colors = CPU_GAUGE_COLORS,
                    size = gaugeSize,
                    modifier = Modifier.weight(1f),
                )
                DashboardTemperatureGauge(
                    label = stringResource(R.string.dashboard_group_gpu),
                    metric = preview.gpu,
                    live = live,
                    colors = GPU_GAUGE_COLORS,
                    size = gaugeSize,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
internal fun TransfersSectionCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    DashboardSectionCard(
        title = stringResource(R.string.dashboard_transfers_title),
        accent = ControlPcColors.Teal,
        colors = listOf(ControlPcColors.TransfersTop, ControlPcColors.TransfersBottom),
        onClick = onClick,
        modifier = modifier,
        titleIcon = { iconModifier ->
            TransferIllustration(iconModifier, ControlPcColors.Teal, withHalo = false)
        },
    ) {
        DashboardCardPlaceholder(
            accent = ControlPcColors.Teal,
            description = stringResource(R.string.dashboard_transfers_preview),
            illustration = { artModifier ->
                TransferIllustration(artModifier, ControlPcColors.Teal)
            },
            modifier = Modifier.fillMaxWidth().weight(1f),
        )
    }
}

@Composable
internal fun CleanupSectionCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    DashboardSectionCard(
        title = stringResource(R.string.dashboard_section_cleanup),
        accent = ControlPcColors.Violet,
        colors = listOf(ControlPcColors.CleanupTop, ControlPcColors.CleanupBottom),
        onClick = onClick,
        modifier = modifier,
        titleIcon = { iconModifier ->
            CleanupIllustration(iconModifier, ControlPcColors.Violet, withHalo = false)
        },
    ) {
        DashboardCardPlaceholder(
            accent = ControlPcColors.Violet,
            description = stringResource(R.string.dashboard_cleanup_preview),
            illustration = { artModifier ->
                CleanupIllustration(artModifier, ControlPcColors.Violet)
            },
            modifier = Modifier.fillMaxWidth().weight(1f),
        )
    }
}

@Composable
private fun DashboardSectionCard(
    title: String,
    accent: Color,
    colors: List<Color>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    titleIcon: @Composable (Modifier) -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val detailsLabel = stringResource(R.string.dashboard_details)
    val shape = RoundedCornerShape(CARD_CORNER_RADIUS)

    Box(
        modifier =
            modifier
                .clip(shape)
                .background(Brush.linearGradient(colors))
                .border(CARD_BORDER_WIDTH, ControlPcColors.Border, shape)
                .clickable(
                    onClickLabel = detailsLabel,
                    role = Role.Button,
                    onClick = onClick,
                ),
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(CARD_PADDING),
            verticalArrangement = Arrangement.spacedBy(CARD_CONTENT_GAP),
        ) {
            DashboardSectionHeader(
                title = title,
                titleIcon = titleIcon,
            )
            HorizontalDivider(
                color = accent.copy(alpha = CARD_DIVIDER_ALPHA),
                thickness = CARD_DIVIDER_WIDTH,
            )
            content()
        }
    }
}

@Composable
private fun DashboardSectionHeader(
    title: String,
    titleIcon: @Composable (Modifier) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        titleIcon(Modifier.size(CARD_TITLE_ICON_SIZE))
        Spacer(modifier = Modifier.width(CARD_TITLE_ICON_GAP))
        Text(
            text = title.uppercase(),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
            color = ControlPcColors.TextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DashboardCardPlaceholder(
    accent: Color,
    description: String,
    illustration: @Composable (Modifier) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        val illustrationSize =
            minOf(CARD_ILLUSTRATION_SIZE, maxHeight * CARD_ILLUSTRATION_HEIGHT_FRACTION)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            illustration(Modifier.size(illustrationSize))
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.dashboard_coming_soon),
                style = MaterialTheme.typography.labelLarge,
                color = accent,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = description,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                style = MaterialTheme.typography.bodySmall,
                color = ControlPcColors.TextSecondary,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun dashboardGaugeSize(
    maxWidth: Dp,
    maxHeight: Dp,
): Dp {
    val byWidth = (maxWidth - CARD_GAUGE_GAP) / 2
    val byHeight = maxHeight - GAUGE_STATE_RESERVE

    return minOf(byWidth, byHeight, MAX_GAUGE_SIZE).coerceAtLeast(MIN_GAUGE_SIZE)
}

private val CPU_GAUGE_COLORS = listOf(ControlPcColors.Cyan, Color(0xFF7C9EFF))
private val GPU_GAUGE_COLORS = listOf(ControlPcColors.Teal, Color(0xFF4CD7B2))
private val CARD_CORNER_RADIUS = 28.dp
private val CARD_BORDER_WIDTH = 1.dp
private val CARD_PADDING = 16.dp
private val CARD_CONTENT_GAP = 10.dp
private val CARD_TITLE_ICON_GAP = 8.dp
private val CARD_TITLE_ICON_SIZE = 30.dp
private val CARD_DIVIDER_WIDTH = 1.dp
private const val CARD_DIVIDER_ALPHA = 0.28f
private val CARD_GAUGE_GAP = 10.dp
private val CARD_ILLUSTRATION_SIZE = 84.dp
private const val CARD_ILLUSTRATION_HEIGHT_FRACTION = 0.42f
private val MAX_GAUGE_SIZE = 104.dp
private val MIN_GAUGE_SIZE = 56.dp
private val GAUGE_STATE_RESERVE = 24.dp
