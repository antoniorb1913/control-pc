package io.github.antoniorb1913.controlpc.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke

internal fun DrawScope.drawDashboardGauge(
    progress: Float?,
    trackColor: Color,
    progressColor: Color,
) {
    val strokeWidth = size.minDimension * GAUGE_STROKE_FRACTION
    val radius = (size.minDimension - strokeWidth) / 2f
    drawCircle(
        color = trackColor,
        radius = radius,
        style = Stroke(width = strokeWidth),
    )
    if (progress != null) {
        drawArc(
            color = progressColor,
            startAngle = START_ANGLE_DEGREES,
            sweepAngle = FULL_CIRCLE_DEGREES * progress,
            useCenter = false,
            topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f),
            size = Size(size.width - strokeWidth, size.height - strokeWidth),
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
        )
    }
}

private const val GAUGE_STROKE_FRACTION = 0.11f
private const val START_ANGLE_DEGREES = -90f
private const val FULL_CIRCLE_DEGREES = 360f
