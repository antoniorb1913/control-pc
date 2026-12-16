// Las fracciones de dibujo van inline para poder leer la geometría de cada ilustración.
@file:Suppress("MagicNumber")

package io.github.antoniorb1913.controlpc.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcColors

@Composable
internal fun MonitoringIllustration(
    modifier: Modifier = Modifier,
    withHalo: Boolean = true,
) {
    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        val stroke = minOf(width, height) * 0.07f

        if (withHalo) drawIllustrationHalo(ControlPcColors.Cyan)
        drawArc(
            color = Color.White.copy(alpha = 0.14f),
            startAngle = ILLUSTRATION_START_ANGLE,
            sweepAngle = ILLUSTRATION_SWEEP_ANGLE,
            useCenter = false,
            topLeft = Offset(width * 0.18f, height * 0.18f),
            size = Size(width * 0.64f, height * 0.64f),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
        drawArc(
            brush =
                Brush.sweepGradient(
                    colors = listOf(ControlPcColors.Cyan, ControlPcColors.Teal),
                    center = center,
                ),
            startAngle = ILLUSTRATION_START_ANGLE,
            sweepAngle = ILLUSTRATION_SWEEP_ANGLE * 0.62f,
            useCenter = false,
            topLeft = Offset(width * 0.18f, height * 0.18f),
            size = Size(width * 0.64f, height * 0.64f),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )

        val pulse =
            Path().apply {
                moveTo(width * 0.25f, height * 0.53f)
                lineTo(width * 0.40f, height * 0.53f)
                lineTo(width * 0.46f, height * 0.39f)
                lineTo(width * 0.53f, height * 0.64f)
                lineTo(width * 0.60f, height * 0.53f)
                lineTo(width * 0.75f, height * 0.53f)
            }
        drawPath(
            path = pulse,
            color = Color.White.copy(alpha = 0.55f),
            style =
                Stroke(
                    width = height * 0.035f,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
        )
    }
}

@Composable
internal fun TransferIllustration(
    modifier: Modifier = Modifier,
    accent: Color = ControlPcColors.Teal,
    withHalo: Boolean = true,
) {
    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        if (withHalo) drawIllustrationHalo(accent)

        val pageSize = Size(width * 0.27f, height * 0.44f)
        drawDocument(
            topLeft = Offset(width * 0.17f, height * 0.35f),
            pageSize = pageSize,
            accent = accent.copy(alpha = 0.55f),
        )
        drawDocument(
            topLeft = Offset(width * 0.28f, height * 0.25f),
            pageSize = pageSize,
            accent = accent,
        )
        drawTransferArrow(
            start = Offset(width * 0.58f, height * 0.38f),
            end = Offset(width * 0.86f, height * 0.38f),
            color = accent,
        )
        drawTransferArrow(
            start = Offset(width * 0.86f, height * 0.63f),
            end = Offset(width * 0.58f, height * 0.63f),
            color = accent.copy(alpha = 0.75f),
        )
    }
}

@Composable
internal fun CleanupIllustration(
    modifier: Modifier = Modifier,
    accent: Color = ControlPcColors.Violet,
    withHalo: Boolean = true,
) {
    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        val line = Color.White.copy(alpha = 0.55f)
        if (withHalo) drawIllustrationHalo(accent)

        drawRoundRect(
            color = line,
            topLeft = Offset(width * 0.43f, height * 0.18f),
            size = Size(width * 0.14f, height * 0.07f),
            cornerRadius = CornerRadius(width * 0.04f),
            style = Stroke(width = height * 0.025f),
        )
        drawRoundRect(
            color = accent.copy(alpha = 0.80f),
            topLeft = Offset(width * 0.27f, height * 0.27f),
            size = Size(width * 0.46f, height * 0.075f),
            cornerRadius = CornerRadius(width * 0.04f),
            style = Stroke(width = height * 0.028f),
        )

        val bodyTopLeft = Offset(width * 0.33f, height * 0.38f)
        val bodySize = Size(width * 0.34f, height * 0.42f)
        val bodyCorner = CornerRadius(width * 0.07f)
        drawRoundRect(
            color = accent.copy(alpha = 0.12f),
            topLeft = bodyTopLeft,
            size = bodySize,
            cornerRadius = bodyCorner,
        )
        drawRoundRect(
            color = line,
            topLeft = bodyTopLeft,
            size = bodySize,
            cornerRadius = bodyCorner,
            style = Stroke(width = height * 0.025f),
        )
        TRASH_SLAT_FRACTIONS.forEach { xFraction ->
            val x = width * xFraction
            drawLine(
                color = accent.copy(alpha = 0.55f),
                start = Offset(x, height * 0.46f),
                end = Offset(x, height * 0.72f),
                strokeWidth = height * 0.022f,
                cap = StrokeCap.Round,
            )
        }

        drawSparkle(
            center = Offset(width * 0.76f, height * 0.25f),
            color = accent,
        )
        drawSparkle(
            center = Offset(width * 0.81f, height * 0.37f),
            color = accent.copy(alpha = 0.70f),
        )
    }
}

private fun DrawScope.drawDocument(
    topLeft: Offset,
    pageSize: Size,
    accent: Color,
) {
    val corner = CornerRadius(pageSize.width * DOCUMENT_CORNER_FRACTION)
    drawRoundRect(
        color = accent.copy(alpha = 0.12f),
        topLeft = topLeft,
        size = pageSize,
        cornerRadius = corner,
    )
    drawRoundRect(
        color = accent.copy(alpha = 0.72f),
        topLeft = topLeft,
        size = pageSize,
        cornerRadius = corner,
        style = Stroke(width = pageSize.width * DOCUMENT_STROKE_FRACTION),
    )
    repeat(DOCUMENT_LINE_COUNT) { index ->
        val y = topLeft.y + pageSize.height * (0.36f + index * 0.16f)
        drawLine(
            color = Color.White.copy(alpha = 0.50f),
            start = Offset(topLeft.x + pageSize.width * 0.22f, y),
            end = Offset(topLeft.x + pageSize.width * 0.78f, y),
            strokeWidth = pageSize.height * DOCUMENT_LINE_FRACTION,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawIllustrationHalo(color: Color) {
    drawCircle(
        color = color.copy(alpha = 0.10f),
        radius = minOf(size.width, size.height) * 0.47f,
        center = center,
    )
}

private fun DrawScope.drawTransferArrow(
    start: Offset,
    end: Offset,
    color: Color,
) {
    val stroke = size.minDimension * ARROW_STROKE_FRACTION
    val head = size.minDimension * ARROW_HEAD_FRACTION
    val direction = if (end.x >= start.x) 1f else -1f

    drawLine(
        color = color,
        start = start,
        end = end,
        strokeWidth = stroke,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = color,
        start = end,
        end = Offset(end.x - direction * head, end.y - head * ARROW_HEAD_SPREAD),
        strokeWidth = stroke,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = color,
        start = end,
        end = Offset(end.x - direction * head, end.y + head * ARROW_HEAD_SPREAD),
        strokeWidth = stroke,
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawSparkle(
    center: Offset,
    color: Color,
) {
    val arm = size.minDimension * SPARKLE_ARM_FRACTION
    val stroke = size.minDimension * SPARKLE_STROKE_FRACTION
    drawLine(
        color = color,
        start = Offset(center.x - arm, center.y),
        end = Offset(center.x + arm, center.y),
        strokeWidth = stroke,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = color,
        start = Offset(center.x, center.y - arm),
        end = Offset(center.x, center.y + arm),
        strokeWidth = stroke,
        cap = StrokeCap.Round,
    )
}

private const val ILLUSTRATION_START_ANGLE = 140f
private const val ILLUSTRATION_SWEEP_ANGLE = 260f
private const val DOCUMENT_CORNER_FRACTION = 0.10f
private const val DOCUMENT_STROKE_FRACTION = 0.06f
private const val DOCUMENT_LINE_FRACTION = 0.035f
private const val DOCUMENT_LINE_COUNT = 3
private const val ARROW_STROKE_FRACTION = 0.06f
private const val ARROW_HEAD_FRACTION = 0.13f
private const val ARROW_HEAD_SPREAD = 0.55f
private const val SPARKLE_ARM_FRACTION = 0.035f
private const val SPARKLE_STROKE_FRACTION = 0.016f
private val TRASH_SLAT_FRACTIONS = listOf(0.42f, 0.50f, 0.58f)
