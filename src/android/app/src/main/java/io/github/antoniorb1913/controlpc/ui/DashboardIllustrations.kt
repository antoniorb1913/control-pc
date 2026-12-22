// Las fracciones de dibujo van inline para poder leer la geometría de cada pieza.
@file:Suppress("MagicNumber")

package io.github.antoniorb1913.controlpc.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcColors

@Composable
internal fun MonitoringIllustration(modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.illustration_monitoring_empty),
        contentDescription = null,
        modifier = modifier,
        contentScale = ContentScale.Fit,
    )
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
internal fun CleanupIllustration(modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.illustration_cleanup_trash),
        contentDescription = null,
        modifier = modifier,
        contentScale = ContentScale.Fit,
    )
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

private const val DOCUMENT_CORNER_FRACTION = 0.10f
private const val DOCUMENT_STROKE_FRACTION = 0.06f
private const val DOCUMENT_LINE_FRACTION = 0.035f
private const val DOCUMENT_LINE_COUNT = 3
private const val ARROW_STROKE_FRACTION = 0.06f
private const val ARROW_HEAD_FRACTION = 0.13f
private const val ARROW_HEAD_SPREAD = 0.55f
