package io.github.antoniorb1913.controlpc.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.dashboard.DashboardFreshness
import io.github.antoniorb1913.controlpc.dashboard.DashboardHealth
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcColors

@Composable
internal fun HealthBlock(
    health: DashboardHealth,
    freshness: DashboardFreshness,
    wide: Boolean,
    ringSize: Dp,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HealthRing(
            health = health,
            modifier = Modifier.size(ringSize),
        )
        Spacer(modifier = Modifier.width(if (wide) 34.dp else 11.dp))
        Column(modifier = Modifier.weight(1f).offset(y = if (wide) 3.dp else 0.dp)) {
            Text(
                text = healthTitle(health),
                color = healthTitleColor(health),
                fontSize = if (wide) 15.sp else 19.sp,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = if (wide) 18.sp else 22.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (wide) {
                Spacer(modifier = Modifier.height(4.dp))
            }
            Text(
                text = healthSubtitle(health),
                color = ControlPcColors.DashboardSecondary,
                fontSize = if (wide) 8f.sp else 12.sp,
                lineHeight = if (wide) 10.5f.sp else 15.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val freshnessText = freshnessLabel(freshness)
            if (freshnessText != null) {
                Spacer(modifier = Modifier.height(if (wide) 2.dp else 3.dp))
                Text(
                    text = freshnessText,
                    color = if (freshness.isFresh) ControlPcColors.DashboardSecondary else ControlPcColors.Warning,
                    fontSize = if (wide) 8.sp else 11.sp,
                    lineHeight = if (wide) 10.sp else 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun HealthRing(
    health: DashboardHealth,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val ringWidth = size.minDimension * 0.115f
        val ringBrush =
            when (health) {
                DashboardHealth.Healthy ->
                    Brush.sweepGradient(
                        *HEALTHY_RING_STOPS.toTypedArray(),
                        center = center,
                    )

                DashboardHealth.HighLoad,
                DashboardHealth.Stale,
                ->
                    Brush.sweepGradient(
                        colors =
                            listOf(
                                ControlPcColors.Warning,
                                Color(0xFFFF8A65),
                                ControlPcColors.Warning,
                            ),
                        center = center,
                    )

                DashboardHealth.Partial,
                DashboardHealth.NoData,
                ->
                    Brush.sweepGradient(
                        colors = listOf(ControlPcColors.Offline, ControlPcColors.Offline),
                        center = center,
                    )
            }

        val radius = (size.minDimension - ringWidth) / 2f
        drawCircle(
            brush = ringBrush,
            radius = radius,
            center = center,
            alpha = 0.24f,
            style = Stroke(width = ringWidth * 1.55f, cap = StrokeCap.Round),
        )
        drawCircle(
            brush = ringBrush,
            radius = radius,
            center = center,
            style = Stroke(width = ringWidth, cap = StrokeCap.Round),
        )
        val glyphColor =
            when (health) {
                DashboardHealth.Healthy -> Color.White
                DashboardHealth.HighLoad,
                DashboardHealth.Stale,
                -> ControlPcColors.Warning
                DashboardHealth.Partial,
                DashboardHealth.NoData,
                -> ControlPcColors.Offline
            }
        drawHealthGlyph(health, glyphColor)
    }
}

@Suppress("MagicNumber")
private fun DrawScope.drawHealthGlyph(
    health: DashboardHealth,
    color: Color,
) {
    val stroke = size.minDimension * 0.095f
    when (health) {
        DashboardHealth.Healthy -> {
            val check =
                Path().apply {
                    moveTo(size.width * 0.29f, size.height * 0.52f)
                    lineTo(size.width * 0.44f, size.height * 0.67f)
                    lineTo(size.width * 0.72f, size.height * 0.34f)
                }
            drawPath(
                path = check,
                color = color,
                style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }

        DashboardHealth.HighLoad -> {
            drawLine(
                color = color,
                start = Offset(size.width * 0.50f, size.height * 0.28f),
                end = Offset(size.width * 0.50f, size.height * 0.57f),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
            drawCircle(
                color = color,
                radius = stroke * 0.48f,
                center = Offset(size.width * 0.50f, size.height * 0.74f),
            )
        }

        DashboardHealth.Stale -> drawStaleGlyph(color, stroke)

        DashboardHealth.Partial,
        DashboardHealth.NoData,
        -> {
            drawLine(
                color = color,
                start = Offset(size.width * 0.33f, size.height * 0.52f),
                end = Offset(size.width * 0.67f, size.height * 0.52f),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Suppress("MagicNumber")
private fun DrawScope.drawStaleGlyph(
    color: Color,
    stroke: Float,
) {
    drawLine(
        color = color,
        start = Offset(size.width * 0.50f, size.height * 0.50f),
        end = Offset(size.width * 0.50f, size.height * 0.29f),
        strokeWidth = stroke,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = color,
        start = Offset(size.width * 0.50f, size.height * 0.50f),
        end = Offset(size.width * 0.69f, size.height * 0.50f),
        strokeWidth = stroke,
        cap = StrokeCap.Round,
    )
    drawCircle(
        color = color,
        radius = stroke * 0.35f,
        center = Offset(size.width * 0.50f, size.height * 0.50f),
    )
}

@Composable
private fun healthTitle(health: DashboardHealth): AnnotatedString {
    val title =
        stringResource(
            when (health) {
                DashboardHealth.Healthy -> R.string.dashboard_summary_healthy_title
                DashboardHealth.HighLoad -> R.string.dashboard_summary_high_load_title
                DashboardHealth.Partial -> R.string.dashboard_summary_partial_title
                DashboardHealth.Stale -> R.string.dashboard_summary_stale_title
                DashboardHealth.NoData -> R.string.dashboard_summary_no_data_title
            },
        )
    if (health != DashboardHealth.Healthy) {
        return buildAnnotatedString { append(title) }
    }

    val highlight = stringResource(R.string.dashboard_summary_healthy_highlight)
    val highlightStart = title.indexOf(highlight)
    return buildAnnotatedString {
        append(title)
        if (highlightStart >= 0) {
            addStyle(
                style = SpanStyle(color = ControlPcColors.DashboardLogoBlue),
                start = highlightStart,
                end = highlightStart + highlight.length,
            )
        }
    }
}

@Composable
private fun healthTitleColor(health: DashboardHealth): Color =
    when (health) {
        DashboardHealth.HighLoad -> ControlPcColors.Warning
        DashboardHealth.Partial -> ControlPcColors.TextSecondary
        DashboardHealth.Stale -> ControlPcColors.Warning
        DashboardHealth.NoData -> ControlPcColors.Offline
        DashboardHealth.Healthy -> Color.White
    }

@Composable
private fun healthSubtitle(health: DashboardHealth): String =
    when (health) {
        DashboardHealth.Healthy -> stringResource(R.string.dashboard_summary_healthy_subtitle)
        DashboardHealth.HighLoad -> stringResource(R.string.dashboard_summary_high_load_subtitle)
        DashboardHealth.Partial -> stringResource(R.string.dashboard_summary_partial_subtitle)
        DashboardHealth.Stale -> stringResource(R.string.dashboard_summary_stale_subtitle)
        DashboardHealth.NoData -> stringResource(R.string.dashboard_summary_no_data_subtitle)
    }

@Composable
private fun freshnessLabel(freshness: DashboardFreshness): String? {
    val ageMillis = freshness.ageMillis ?: return null
    val age = freshnessAgeLabel(ageMillis)
    return if (freshness.isFresh) {
        stringResource(R.string.dashboard_summary_freshness_fresh_format, age)
    } else {
        stringResource(R.string.dashboard_summary_freshness_stale_format, age)
    }
}

@Composable
private fun freshnessAgeLabel(ageMillis: Long): String {
    val seconds = (ageMillis / MILLIS_PER_SECOND).coerceAtLeast(1L)
    return when {
        seconds < SECONDS_PER_MINUTE -> stringResource(R.string.dashboard_freshness_seconds, seconds)
        seconds < SECONDS_PER_HOUR ->
            stringResource(R.string.dashboard_freshness_minutes, seconds / SECONDS_PER_MINUTE)

        seconds < SECONDS_PER_DAY ->
            stringResource(R.string.dashboard_freshness_hours, seconds / SECONDS_PER_HOUR)

        else -> {
            val days = seconds / SECONDS_PER_DAY
            pluralStringResource(R.plurals.dashboard_freshness_days, days.toInt(), days)
        }
    }
}

private val HEALTHY_RING_STOPS =
    listOf(
        0f to Color(0xFF515EF9),
        0.0833f to Color(0xFFDA22FF),
        0.1667f to Color(0xFF5510C2),
        0.25f to Color(0xFF0C75FD),
        0.3333f to Color(0xFF0184FF),
        0.4167f to Color(0xFF00A9FD),
        0.5f to Color(0xFF00BFFE),
        0.5833f to Color(0xFF00C4FF),
        0.6667f to Color(0xFF00CAFF),
        0.75f to Color(0xFF00D2FF),
        0.8333f to Color(0xFF06E8FF),
        0.9167f to Color(0xFF02BFFD),
        1f to Color(0xFF515EF9),
    )

private const val MILLIS_PER_SECOND = 1_000L
private const val SECONDS_PER_MINUTE = 60L
private const val SECONDS_PER_HOUR = 3_600L
private const val SECONDS_PER_DAY = 86_400L
