// Las fracciones de dibujo van inline para poder leer la geometría de cada pieza.
@file:Suppress("MagicNumber")

package io.github.antoniorb1913.controlpc.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcColors

@Composable
internal fun DashboardBackdrop(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        drawRect(
            brush =
                Brush.verticalGradient(
                    listOf(ControlPcColors.BackgroundTop, ControlPcColors.BackgroundBottom),
                ),
        )
    }
}

@Composable
internal fun SettingsGlyph(
    modifier: Modifier = Modifier,
    color: Color = Color.White,
) {
    Canvas(modifier = modifier) {
        val lineStart = size.width * 0.14f
        val lineEnd = size.width * 0.86f
        val lineWidth = size.minDimension * 0.11f
        val knobRadius = size.minDimension * 0.13f

        SETTINGS_ROWS.forEach { (vertical, horizontal) ->
            val y = size.height * vertical
            drawLine(
                color = color.copy(alpha = 0.55f),
                start = Offset(lineStart, y),
                end = Offset(lineEnd, y),
                strokeWidth = lineWidth,
                cap = StrokeCap.Round,
            )
            drawCircle(
                color = color,
                radius = knobRadius,
                center = Offset(size.width * horizontal, y),
            )
        }
    }
}

private val SETTINGS_ROWS = listOf(0.26f to 0.64f, 0.50f to 0.36f, 0.74f to 0.58f)
