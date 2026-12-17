package io.github.antoniorb1913.controlpc.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import android.graphics.Color as AndroidColor

internal fun monitoringColorToHsv(argb: Long): MonitoringHsv {
    val hsv = FloatArray(3)
    AndroidColor.colorToHSV(argb.toInt(), hsv)
    return MonitoringHsv(hue = hsv[0], saturation = hsv[1], value = hsv[2])
}

internal fun monitoringHsvToArgb(hsv: MonitoringHsv): Long =
    AndroidColor
        .HSVToColor(
            floatArrayOf(
                hsv.hue.coerceIn(0f, MAX_HUE),
                hsv.saturation.coerceIn(0f, 1f),
                hsv.value.coerceIn(0f, 1f),
            ),
        ).toLong() and MAX_ARGB

internal fun monitoringGradient(colorArgb: Long): List<Color> {
    val base = Color(colorArgb)
    return listOf(
        lerp(base, Color.White, GRADIENT_LIGHT_FRACTION),
        base,
        lerp(base, Color.Black, GRADIENT_DARK_FRACTION),
    )
}

private const val MAX_HUE = 360f
private const val MAX_ARGB = 0xFFFFFFFFL
private const val GRADIENT_LIGHT_FRACTION = 0.30f
private const val GRADIENT_DARK_FRACTION = 0.30f
