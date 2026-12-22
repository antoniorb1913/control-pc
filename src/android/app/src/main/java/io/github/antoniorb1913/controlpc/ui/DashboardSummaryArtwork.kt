// Las fracciones de dibujo van inline para poder leer la geometría de cada icono.
@file:Suppress("MagicNumber", "LongMethod")

package io.github.antoniorb1913.controlpc.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke

@Composable
internal fun CpuSummaryIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val side = size.minDimension
        drawSummaryIconGlow(color, SUM_ICON_GLOW_RADIUS)

        val pinWidth = side * CPU_PIN_WIDTH
        val pinLength = side * CPU_PIN_LENGTH
        val pinInset = side * CPU_PIN_INSET
        val pinCorner = CornerRadius(pinWidth * 0.5f)
        val pinCenters = CPU_PIN_POSITIONS.map { fraction -> side * fraction }

        pinCenters.forEach { center ->
            drawRoundRect(
                color = color.copy(alpha = 0.94f),
                topLeft = Offset(center - pinWidth * 0.5f, pinInset),
                size = Size(pinWidth, pinLength),
                cornerRadius = pinCorner,
            )
            drawRoundRect(
                color = color.copy(alpha = 0.94f),
                topLeft = Offset(center - pinWidth * 0.5f, side - pinInset - pinLength),
                size = Size(pinWidth, pinLength),
                cornerRadius = pinCorner,
            )
            drawRoundRect(
                color = color.copy(alpha = 0.94f),
                topLeft = Offset(pinInset, center - pinWidth * 0.5f),
                size = Size(pinLength, pinWidth),
                cornerRadius = pinCorner,
            )
            drawRoundRect(
                color = color.copy(alpha = 0.94f),
                topLeft = Offset(side - pinInset - pinLength, center - pinWidth * 0.5f),
                size = Size(pinLength, pinWidth),
                cornerRadius = pinCorner,
            )
        }

        val bodyInset = side * CPU_BODY_INSET
        val bodySize = side * CPU_BODY_SIZE
        val bodyBrush =
            Brush.verticalGradient(
                colors =
                    listOf(
                        color.copy(alpha = 0.98f),
                        color,
                        color.copy(alpha = 0.86f),
                    ),
                startY = bodyInset,
                endY = bodyInset + bodySize,
            )
        drawRoundRect(
            brush = bodyBrush,
            topLeft = Offset(bodyInset, bodyInset),
            size = Size(bodySize, bodySize),
            cornerRadius = CornerRadius(side * CPU_BODY_CORNER),
            style = Stroke(width = side * CPU_BODY_STROKE),
        )
        val innerSize = side * CPU_INNER_SIZE
        val innerInset = (side - innerSize) * 0.5f
        drawRoundRect(
            brush =
                Brush.verticalGradient(
                    colors = listOf(color, color.copy(alpha = 0.88f)),
                    startY = innerInset,
                    endY = innerInset + innerSize,
                ),
            topLeft = Offset(innerInset, innerInset),
            size = Size(innerSize, innerSize),
            cornerRadius = CornerRadius(side * CPU_INNER_CORNER),
        )
    }
}

@Composable
internal fun RamSummaryIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val side = size.minDimension
        drawSummaryIconGlow(color, SUM_ICON_GLOW_RADIUS)
        val fill =
            Brush.verticalGradient(
                colors =
                    listOf(
                        color.copy(alpha = 0.98f),
                        color.copy(alpha = 0.90f),
                        color.copy(alpha = 0.80f),
                    ),
                startY = side * RAM_TOP,
                endY = side * RAM_BOTTOM,
            )

        val pinWidth = side * RAM_PIN_WIDTH
        val pinCorner = CornerRadius(pinWidth * 0.5f)
        RAM_PIN_POSITIONS.forEach { fraction ->
            drawRoundRect(
                brush = fill,
                topLeft = Offset(side * fraction - pinWidth * 0.5f, side * RAM_PIN_TOP),
                size = Size(pinWidth, side * RAM_PIN_HEIGHT),
                cornerRadius = pinCorner,
            )
        }
        drawPath(path = memoryMiddlePath(side), brush = fill)
        drawPath(
            path =
                memoryBarPath(
                    side = side,
                    top = RAM_TOP_BAR_TOP,
                    bottom = RAM_TOP_BAR_BOTTOM,
                    slotTop = RAM_TOP_SLOT_TOP,
                    slotBottom = RAM_TOP_SLOT_BOTTOM,
                ),
            brush = fill,
        )
        drawPath(
            path =
                memoryBarPath(
                    side = side,
                    top = RAM_BOTTOM_BAR_TOP,
                    bottom = RAM_BOTTOM_BAR_BOTTOM,
                    slotTop = RAM_BOTTOM_SLOT_TOP,
                    slotBottom = RAM_BOTTOM_SLOT_BOTTOM,
                ),
            brush = fill,
        )
    }
}

@Composable
internal fun StorageSummaryIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val side = size.minDimension
        drawSummaryIconGlow(color, SUM_ICON_GLOW_RADIUS)
        val centerX = side * 0.5f
        val radiusX = side * STORAGE_RADIUS_X
        val radiusY = side * STORAGE_RADIUS_Y
        val topY = side * STORAGE_TOP_Y
        val bottomY = side * STORAGE_BOTTOM_Y
        val topEllipse = Rect(centerX - radiusX, topY - radiusY, centerX + radiusX, topY + radiusY)
        val bottomEllipse =
            Rect(centerX - radiusX, bottomY - radiusY, centerX + radiusX, bottomY + radiusY)
        val sidePath =
            Path().apply {
                moveTo(centerX - radiusX, topY)
                lineTo(centerX - radiusX, bottomY)
                arcTo(bottomEllipse, startAngleDegrees = 180f, sweepAngleDegrees = -180f, forceMoveTo = false)
                lineTo(centerX + radiusX, topY)
                arcTo(topEllipse, startAngleDegrees = 0f, sweepAngleDegrees = -180f, forceMoveTo = false)
                close()
            }
        drawPath(
            path = sidePath,
            brush =
                Brush.verticalGradient(
                    colors = listOf(color.copy(alpha = 0.88f), color.copy(alpha = 0.58f)),
                    startY = topY - radiusY,
                    endY = bottomY + radiusY,
                ),
        )
        drawOval(
            brush =
                Brush.verticalGradient(
                    colors = listOf(color.copy(alpha = 0.98f), color.copy(alpha = 0.78f)),
                    startY = topY - radiusY,
                    endY = topY + radiusY,
                ),
            topLeft = Offset(centerX - radiusX, topY - radiusY),
            size = Size(radiusX * 2f, radiusY * 2f),
        )
        STORAGE_SEAM_POSITIONS.forEach { fraction ->
            drawArc(
                color = STORAGE_SEAM_COLOR,
                startAngle = 0f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(centerX - radiusX, side * fraction - radiusY),
                size = Size(radiusX * 2f, radiusY * 2f),
                style = Stroke(width = side * STORAGE_SEAM_WIDTH, cap = StrokeCap.Round),
            )
        }
    }
}

private fun memoryMiddlePath(side: Float): Path =
    Path().apply {
        fillType = PathFillType.EvenOdd
        addRoundRect(
            RoundRect(
                rect =
                    Rect(
                        side * RAM_MIDDLE_LEFT,
                        side * RAM_MIDDLE_TOP,
                        side * RAM_MIDDLE_RIGHT,
                        side * RAM_MIDDLE_BOTTOM,
                    ),
                cornerRadius = CornerRadius.Zero,
            ),
        )
        addRoundRect(
            RoundRect(
                rect =
                    Rect(
                        side * RAM_WINDOW_LEFT_EDGE,
                        side * RAM_WINDOW_TOP,
                        side * RAM_LEFT_WINDOW_RIGHT,
                        side * RAM_WINDOW_BOTTOM,
                    ),
                cornerRadius = CornerRadius(side * RAM_WINDOW_CORNER),
            ),
        )
        addRoundRect(
            RoundRect(
                rect =
                    Rect(
                        side * RAM_RIGHT_WINDOW_LEFT,
                        side * RAM_WINDOW_TOP,
                        side * RAM_WINDOW_RIGHT_EDGE,
                        side * RAM_WINDOW_BOTTOM,
                    ),
                cornerRadius = CornerRadius(side * RAM_WINDOW_CORNER),
            ),
        )
    }

private fun memoryBarPath(
    side: Float,
    top: Float,
    bottom: Float,
    slotTop: Float,
    slotBottom: Float,
): Path =
    Path().apply {
        fillType = PathFillType.EvenOdd
        addRoundRect(
            RoundRect(
                rect =
                    Rect(
                        side * RAM_BAR_LEFT,
                        side * top,
                        side * RAM_BAR_RIGHT,
                        side * bottom,
                    ),
                cornerRadius = CornerRadius(side * RAM_BAR_CORNER),
            ),
        )
        addRoundRect(
            RoundRect(
                rect =
                    Rect(
                        side * RAM_SLOT_LEFT,
                        side * slotTop,
                        side * RAM_SLOT_RIGHT,
                        side * slotBottom,
                    ),
                cornerRadius = CornerRadius(side * RAM_SLOT_CORNER),
            ),
        )
    }

private fun DrawScope.drawSummaryIconGlow(
    color: Color,
    radiusFraction: Float,
) {
    val radius = size.minDimension * radiusFraction
    drawCircle(
        brush =
            Brush.radialGradient(
                colors =
                    listOf(
                        color.copy(alpha = 0.24f),
                        color.copy(alpha = 0.07f),
                        Color.Transparent,
                    ),
                center = center,
                radius = radius,
            ),
        radius = radius,
        center = center,
    )
}

private const val SUM_ICON_GLOW_RADIUS = 0.56f
private const val CPU_PIN_WIDTH = 0.072f
private const val CPU_PIN_LENGTH = 0.16f
private const val CPU_PIN_INSET = 0.035f
private const val CPU_BODY_INSET = 0.20f
private const val CPU_BODY_SIZE = 0.60f
private const val CPU_BODY_CORNER = 0.15f
private const val CPU_BODY_STROKE = 0.115f
private const val CPU_INNER_SIZE = 0.32f
private const val CPU_INNER_CORNER = 0.055f
private val CPU_PIN_POSITIONS = listOf(0.305f, 0.435f, 0.565f, 0.695f)

private const val RAM_TOP = 0.138f
private const val RAM_BOTTOM = 0.863f
private const val RAM_PIN_WIDTH = 0.10f
private const val RAM_PIN_TOP = 0.781f
private const val RAM_PIN_HEIGHT = 0.082f
private val RAM_PIN_POSITIONS = listOf(0.195f, 0.398f, 0.602f, 0.805f)

private const val RAM_BAR_LEFT = 0.03f
private const val RAM_BAR_RIGHT = 0.97f
private const val RAM_BAR_CORNER = 0.12f
private const val RAM_TOP_BAR_TOP = 0.138f
private const val RAM_TOP_BAR_BOTTOM = 0.400f
private const val RAM_BOTTOM_BAR_TOP = 0.539f
private const val RAM_BOTTOM_BAR_BOTTOM = 0.801f
private const val RAM_SLOT_LEFT = 0.130f
private const val RAM_SLOT_RIGHT = 0.870f
private const val RAM_TOP_SLOT_TOP = 0.231f
private const val RAM_TOP_SLOT_BOTTOM = 0.323f
private const val RAM_BOTTOM_SLOT_TOP = 0.616f
private const val RAM_BOTTOM_SLOT_BOTTOM = 0.709f
private const val RAM_SLOT_CORNER = 0.046f
private const val RAM_MIDDLE_LEFT = 0.1225f
private const val RAM_MIDDLE_RIGHT = 0.8775f
private const val RAM_MIDDLE_TOP = 0.34f
private const val RAM_MIDDLE_BOTTOM = 0.60f
private const val RAM_WINDOW_TOP = 0.400f
private const val RAM_WINDOW_BOTTOM = 0.539f
private const val RAM_WINDOW_LEFT_EDGE = 0.2225f
private const val RAM_LEFT_WINDOW_RIGHT = 0.438f
private const val RAM_RIGHT_WINDOW_LEFT = 0.562f
private const val RAM_WINDOW_RIGHT_EDGE = 0.7775f
private const val RAM_WINDOW_CORNER = 0.018f

private const val STORAGE_RADIUS_X = 0.31f
private const val STORAGE_RADIUS_Y = 0.10f
private const val STORAGE_TOP_Y = 0.21f
private const val STORAGE_BOTTOM_Y = 0.78f
private const val STORAGE_SEAM_WIDTH = 0.045f
private val STORAGE_SEAM_POSITIONS = listOf(0.47f, 0.64f)
private val STORAGE_SEAM_COLOR = Color(0xFF031B18)
