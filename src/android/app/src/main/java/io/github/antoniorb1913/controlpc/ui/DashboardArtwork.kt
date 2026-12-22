// Las fracciones de dibujo van inline para poder leer la geometría de cada pieza.
@file:Suppress("MagicNumber", "LongMethod")

package io.github.antoniorb1913.controlpc.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import io.github.antoniorb1913.controlpc.R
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
internal fun DashboardPanelBackdrop(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height

        drawRect(
            brush =
                Brush.verticalGradient(
                    colors =
                        listOf(
                            ControlPcColors.DashboardBackgroundTop,
                            Color(0xFF00030F),
                            ControlPcColors.DashboardBackgroundBottom,
                        ),
                ),
        )

        val leftTopWave =
            Path().apply {
                moveTo(width * 0.019f, 0f)
                lineTo(width * 0.131f, 0f)
                cubicTo(
                    width * 0.118f,
                    height * 0.045f,
                    width * 0.060f,
                    height * 0.085f,
                    0f,
                    height * 0.130f,
                )
                cubicTo(
                    width * 0.008f,
                    height * 0.070f,
                    width * 0.014f,
                    height * 0.030f,
                    width * 0.019f,
                    0f,
                )
                close()
            }
        drawPath(
            path = leftTopWave,
            brush =
                Brush.linearGradient(
                    colors =
                        listOf(
                            Color(0xFF001A58),
                            Color(0xFF00123F),
                            Color(0xFF000A2A),
                            Color(0xFF000416),
                            Color(0xFF00020E),
                        ),
                    start = Offset(width * 0.131f, 0f),
                    end = Offset(0f, height * 0.130f),
                ),
        )
        val leftBottomWave =
            Path().apply {
                moveTo(0f, height * 0.150f)
                cubicTo(
                    width * 0.050f,
                    height * 0.160f,
                    width * 0.110f,
                    height * 0.190f,
                    width * 0.180f,
                    height * 0.215f,
                )
                lineTo(width * 0.180f, height * 0.250f)
                lineTo(0f, height * 0.250f)
                close()
            }
        drawPath(
            path = leftBottomWave,
            brush =
                Brush.linearGradient(
                    colors = listOf(Color(0x0000040E), Color(0xFF00071C), Color(0xFF00030C)),
                    start = Offset(0f, height * 0.150f),
                    end = Offset(width * 0.180f, height * 0.250f),
                ),
        )

        val swash =
            Path().apply {
                moveTo(width * 0.377f, 0f)
                lineTo(width * 0.659f, 0f)
                cubicTo(
                    width * 0.655f,
                    height * 0.060f,
                    width * 0.630f,
                    height * 0.110f,
                    width * 0.583f,
                    height * 0.145f,
                )
                cubicTo(
                    width * 0.540f,
                    height * 0.160f,
                    width * 0.475f,
                    height * 0.180f,
                    width * 0.430f,
                    height * 0.190f,
                )
                cubicTo(
                    width * 0.398f,
                    height * 0.175f,
                    width * 0.380f,
                    height * 0.100f,
                    width * 0.377f,
                    0f,
                )
                close()
            }
        drawPath(
            path = swash,
            brush =
                Brush.linearGradient(
                    colors =
                        listOf(
                            Color(0xFF0A63EE),
                            Color(0xFF0047B8),
                            Color(0xFF001747),
                            Color(0xFF000610),
                        ),
                    start = Offset(width * 0.655f, -height * 0.01f),
                    end = Offset(width * 0.39f, height * 0.19f),
                ),
        )
        drawRect(
            brush =
                Brush.radialGradient(
                    colors = listOf(Color(0x88001A55), Color.Transparent),
                    center = Offset(width, 0f),
                    radius = width * 0.06f,
                ),
        )
        drawRect(
            brush =
                Brush.radialGradient(
                    colors = listOf(Color(0x440044D0), Color.Transparent),
                    center = Offset(-width * 0.01f, height * 0.60f),
                    radius = width * 0.18f,
                ),
        )
        drawRect(
            brush =
                Brush.radialGradient(
                    colors = listOf(Color(0x10005CFF), Color.Transparent),
                    center = Offset(0f, height),
                    radius = width * 0.22f,
                ),
        )
        drawRect(
            brush =
                Brush.radialGradient(
                    colors = listOf(Color(0x0A00B77A), Color.Transparent),
                    center = Offset(width, height),
                    radius = width * 0.22f,
                ),
        )
    }
}

@Composable
internal fun MonitorProLogo(modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.dashboard_logo_monitorpro),
        contentDescription = null,
        modifier = modifier,
        contentScale = ContentScale.Fit,
    )
}

@Composable
internal fun SettingsGlyph(
    modifier: Modifier = Modifier,
    color: Color = Color.White,
) {
    Canvas(
        modifier =
            modifier.graphicsLayer {
                compositingStrategy = CompositingStrategy.Offscreen
            },
    ) {
        val center = center
        val minDimension = size.minDimension
        val stroke = minDimension * 0.17f
        val toothOuter = minDimension * 0.40f
        val toothInner = minDimension * 0.22f

        repeat(GEAR_TEETH) { index ->
            rotate(degrees = index * (360f / GEAR_TEETH), pivot = center) {
                drawLine(
                    color = color,
                    start = Offset(center.x, center.y - toothOuter),
                    end = Offset(center.x, center.y - toothInner),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
            }
        }
        drawCircle(
            color = color,
            radius = minDimension * 0.30f,
            center = center,
        )
        drawCircle(
            color = Color.Transparent,
            radius = minDimension * 0.11f,
            center = center,
            blendMode = BlendMode.Clear,
        )
    }
}

private const val GEAR_TEETH = 8
