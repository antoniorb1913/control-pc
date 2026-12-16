package io.github.antoniorb1913.controlpc.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke

internal fun DrawScope.drawDashboardGauge(
    progress: Float?,
    trackColor: Color,
    progressBrush: Brush,
) {
    val strokeWidth = size.minDimension * GAUGE_STROKE_FRACTION
    val inset = strokeWidth / 2f
    val topLeft = Offset(inset, inset)
    val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)

    drawArc(
        color = trackColor,
        startAngle = GAUGE_START_ANGLE,
        sweepAngle = GAUGE_SWEEP_ANGLE,
        useCenter = false,
        topLeft = topLeft,
        size = arcSize,
        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
    )
    if (progress != null) {
        drawArc(
            brush = progressBrush,
            startAngle = GAUGE_START_ANGLE,
            sweepAngle = GAUGE_SWEEP_ANGLE * progress.coerceIn(0f, 1f),
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
        )
    }
}

private const val GAUGE_STROKE_FRACTION = 0.10f
private const val GAUGE_START_ANGLE = 135f
private const val GAUGE_SWEEP_ANGLE = 270f
