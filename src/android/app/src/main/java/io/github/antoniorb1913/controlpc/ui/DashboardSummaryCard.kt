@file:Suppress("MagicNumber", "LongMethod")

package io.github.antoniorb1913.controlpc.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.dashboard.DashboardFreshness
import io.github.antoniorb1913.controlpc.dashboard.DashboardHealth
import io.github.antoniorb1913.controlpc.dashboard.DashboardSummary
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcColors

@Composable
internal fun DashboardSummaryCard(
    summary: DashboardSummary,
    health: DashboardHealth,
    freshness: DashboardFreshness,
    live: Boolean,
    wide: Boolean,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(SUMMARY_CORNER_RADIUS)
    val border =
        Brush.linearGradient(
            colors =
                listOf(
                    Color.White.copy(alpha = 0.58f),
                    ControlPcColors.MonitorAccent.copy(alpha = 0.30f),
                    Color.White.copy(alpha = 0.08f),
                    ControlPcColors.DashboardBlue.copy(alpha = 0.14f),
                    Color.White.copy(alpha = 0.04f),
                    ControlPcColors.CleanupAccent.copy(alpha = 0.24f),
                    Color.White.copy(alpha = 0.50f),
                ),
        )

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .testTag("dashboard-summary")
                .shadow(
                    elevation = 5.dp,
                    shape = shape,
                    clip = false,
                    ambientColor = ControlPcColors.MonitorAccent.copy(alpha = 0.24f),
                    spotColor = ControlPcColors.CleanupAccent.copy(alpha = 0.24f),
                ).clip(shape)
                .background(
                    Brush.verticalGradient(
                        colors =
                            listOf(
                                ControlPcColors.DashboardPanelTop.copy(alpha = 0.96f),
                                ControlPcColors.DashboardPanelBottom.copy(alpha = 0.96f),
                            ),
                    ),
                ).border(0.85.dp, border, shape),
    ) {
        SummaryPanelGlow(Modifier.matchParentSize())
        if (wide) {
            SummaryWideContent(
                summary = summary,
                health = health,
                freshness = freshness,
                live = live,
            )
        } else {
            SummaryStackedContent(
                summary = summary,
                health = health,
                freshness = freshness,
                live = live,
            )
        }
    }
}

@Composable
private fun SummaryWideContent(
    summary: DashboardSummary,
    health: DashboardHealth,
    freshness: DashboardFreshness,
    live: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 27.dp, end = 11.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        HealthBlock(
            health = health,
            freshness = freshness,
            wide = true,
            ringSize = 66.dp,
            modifier = Modifier.weight(HEALTH_BLOCK_WEIGHT),
        )
        SummaryDivider()
        SummaryMetricFor(
            kind = SummaryMetricKind.Cpu,
            percent = live.percent(summary.cpuPercent),
            wide = true,
            modifier = Modifier.weight(1f).padding(top = SUMMARY_METRIC_TOP_PADDING),
        )
        SummaryDivider()
        SummaryMetricFor(
            kind = SummaryMetricKind.Memory,
            percent = live.percent(summary.memoryPercent),
            wide = true,
            modifier = Modifier.weight(1f).padding(top = SUMMARY_METRIC_TOP_PADDING),
        )
        SummaryDivider()
        SummaryMetricFor(
            kind = SummaryMetricKind.Storage,
            percent = live.percent(summary.storagePercent),
            wide = true,
            modifier = Modifier.weight(1f).padding(top = SUMMARY_METRIC_TOP_PADDING),
        )
    }
}

@Composable
private fun SummaryStackedContent(
    summary: DashboardSummary,
    health: DashboardHealth,
    freshness: DashboardFreshness,
    live: Boolean,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        HealthBlock(
            health = health,
            freshness = freshness,
            wide = false,
            ringSize = 52.dp,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SummaryMetricFor(
                kind = SummaryMetricKind.Cpu,
                percent = live.percent(summary.cpuPercent),
                wide = false,
                modifier = Modifier.weight(SUMMARY_COMPACT_CPU_WEIGHT),
            )
            SummaryMetricFor(
                kind = SummaryMetricKind.Memory,
                percent = live.percent(summary.memoryPercent),
                wide = false,
                modifier = Modifier.weight(SUMMARY_COMPACT_MEMORY_WEIGHT),
            )
            SummaryMetricFor(
                kind = SummaryMetricKind.Storage,
                percent = live.percent(summary.storagePercent),
                wide = false,
                modifier = Modifier.weight(SUMMARY_COMPACT_STORAGE_WEIGHT),
            )
        }
    }
}

@Composable
private fun SummaryMetricFor(
    kind: SummaryMetricKind,
    percent: Int?,
    wide: Boolean,
    modifier: Modifier = Modifier,
) {
    when (kind) {
        SummaryMetricKind.Cpu ->
            SummaryMetric(
                label = stringResource(R.string.dashboard_group_cpu),
                percent = percent,
                icon = { iconModifier -> CpuSummaryIcon(ControlPcColors.DashboardBlue, iconModifier) },
                accent = ControlPcColors.DashboardBlue,
                accentEnd = ControlPcColors.MonitorDeep,
                wide = wide,
                modifier = modifier,
            )

        SummaryMetricKind.Memory ->
            SummaryMetric(
                label = stringResource(R.string.dashboard_summary_ram),
                percent = percent,
                icon = { iconModifier -> RamSummaryIcon(ControlPcColors.DashboardMemory, iconModifier) },
                accent = ControlPcColors.DashboardMemory,
                accentEnd = ControlPcColors.TransferAccent,
                wide = wide,
                modifier = modifier,
            )

        SummaryMetricKind.Storage ->
            SummaryMetric(
                label = stringResource(R.string.dashboard_summary_storage),
                percent = percent,
                icon = { iconModifier -> StorageSummaryIcon(ControlPcColors.DashboardStorage, iconModifier) },
                accent = ControlPcColors.DashboardStorage,
                accentEnd = ControlPcColors.CleanupDeep,
                wide = wide,
                modifier = modifier,
            )
    }
}

@Composable
private fun SummaryDivider() {
    Box(
        modifier =
            Modifier
                .height(66.dp)
                .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier =
                Modifier
                    .width(1.dp)
                    .height(45.dp)
                    .background(Color.White.copy(alpha = 0.13f)),
        )
    }
}

@Suppress("LongMethod")
@Composable
private fun SummaryMetric(
    label: String,
    percent: Int?,
    icon: @Composable (Modifier) -> Unit,
    accent: Color,
    accentEnd: Color,
    wide: Boolean,
    modifier: Modifier = Modifier,
) {
    val value =
        if (percent != null) {
            stringResource(R.string.dashboard_percent, percent)
        } else {
            stringResource(R.string.dashboard_no_value)
        }
    val fraction = (percent ?: 0).coerceIn(0, 100) / 100f
    val iconSize = if (wide) 30.dp else 22.dp
    val iconSpacing = if (wide) 9.dp else 8.dp
    val iconOffset = if (wide) (-2.5).dp else 0.dp
    val barSpacing = if (wide) 4.5.dp else 6.dp
    val barHeight = if (wide) 7.5.dp else 4.dp

    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            icon(Modifier.size(iconSize).offset(y = iconOffset))
            Spacer(modifier = Modifier.width(iconSpacing))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    color = ControlPcColors.DashboardLabel,
                    fontSize = 10.sp,
                    letterSpacing = (-0.15).sp,
                    lineHeight = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (wide) {
                    Spacer(modifier = Modifier.height(3.2.dp))
                }
                Text(
                    text = value,
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 19.sp,
                    maxLines = 1,
                )
            }
        }
        Spacer(modifier = Modifier.height(barSpacing))
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(barHeight)
                    .clip(RoundedCornerShape(PERCENT_CORNER))
                    .background(Color.White.copy(alpha = 0.10f)),
        ) {
            if (fraction > 0f) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth(fraction)
                            .fillMaxHeight()
                            .background(Brush.horizontalGradient(listOf(accent, accentEnd))),
                )
            }
        }
    }
}

private fun Boolean.percent(value: Int?): Int? = if (this) value else null

@Composable
private fun SummaryPanelGlow(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        drawRect(
            brush =
                Brush.radialGradient(
                    colors =
                        listOf(
                            Color(0x66005CE8),
                            Color(0x2A003293),
                            Color.Transparent,
                        ),
                    center = Offset(0f, size.height * 0.10f),
                    radius = size.width * 0.40f,
                ),
        )
        drawRect(
            brush =
                Brush.radialGradient(
                    colors = listOf(Color(0x440A4BC4), Color.Transparent),
                    center = Offset(size.width, 0f),
                    radius = size.width * 0.28f,
                ),
        )
        drawRect(
            brush =
                Brush.radialGradient(
                    colors = listOf(Color(0x3800B888), Color.Transparent),
                    center = Offset(size.width, size.height),
                    radius = size.width * 0.23f,
                ),
        )
        drawRect(
            brush =
                Brush.verticalGradient(
                    colors = listOf(Color(0x12005CE8), Color.Transparent),
                    startY = 0f,
                    endY = size.height * 0.35f,
                ),
        )
        drawRect(
            brush =
                Brush.verticalGradient(
                    colors = listOf(Color.White.copy(alpha = 0.10f), Color.Transparent),
                    startY = 0f,
                    endY = size.height * 0.28f,
                ),
        )
        val glassInset = 1.1.dp.toPx()
        drawRoundRect(
            brush =
                Brush.linearGradient(
                    colors =
                        listOf(
                            Color.White.copy(alpha = 0.44f),
                            ControlPcColors.MonitorAccent.copy(alpha = 0.18f),
                            Color.White.copy(alpha = 0.03f),
                            Color.Transparent,
                            ControlPcColors.DashboardBlue.copy(alpha = 0.14f),
                            Color.White.copy(alpha = 0.38f),
                        ),
                    start = Offset(0f, 0f),
                    end = Offset(size.width, size.height),
                ),
            topLeft = Offset(glassInset, glassInset),
            size = Size(size.width - glassInset * 2f, size.height - glassInset * 2f),
            cornerRadius = CornerRadius(SUMMARY_CORNER_RADIUS.toPx()),
            style = Stroke(width = 0.75.dp.toPx()),
        )
        val refractionInset = 2.1.dp.toPx()
        drawRoundRect(
            brush =
                Brush.linearGradient(
                    colors =
                        listOf(
                            ControlPcColors.MonitorAccent.copy(alpha = 0.14f),
                            Color.Transparent,
                            Color.White.copy(alpha = 0.05f),
                            Color.White.copy(alpha = 0.02f),
                            ControlPcColors.CleanupAccent.copy(alpha = 0.12f),
                        ),
                    start = Offset(0f, 0f),
                    end = Offset(size.width, size.height),
                ),
            topLeft = Offset(refractionInset, refractionInset),
            size = Size(size.width - refractionInset * 2f, size.height - refractionInset * 2f),
            cornerRadius = CornerRadius(SUMMARY_CORNER_RADIUS.toPx()),
            style = Stroke(width = 0.5.dp.toPx()),
        )
    }
}

private val SUMMARY_CORNER_RADIUS = 20.dp
private const val HEALTH_BLOCK_WEIGHT = 3.01f
private const val PERCENT_CORNER = 50
private val SUMMARY_METRIC_TOP_PADDING = 9.dp
private const val SUMMARY_COMPACT_CPU_WEIGHT = 0.9f
private const val SUMMARY_COMPACT_MEMORY_WEIGHT = 0.9f
private const val SUMMARY_COMPACT_STORAGE_WEIGHT = 1.2f

private enum class SummaryMetricKind {
    Cpu,
    Memory,
    Storage,
}
