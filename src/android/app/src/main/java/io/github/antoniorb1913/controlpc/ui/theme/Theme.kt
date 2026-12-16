package io.github.antoniorb1913.controlpc.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private val ControlPcColorScheme =
    darkColorScheme(
        primary = ControlPcColors.Cyan,
        onPrimary = Color(0xFF042633),
        primaryContainer = Color(0xFF0E3D52),
        onPrimaryContainer = Color(0xFFD6F4FF),
        secondary = ControlPcColors.Teal,
        onSecondary = Color(0xFF04241F),
        secondaryContainer = Color(0xFF0D3D36),
        onSecondaryContainer = Color(0xFFD3FFF4),
        tertiary = ControlPcColors.Violet,
        onTertiary = Color(0xFF1E1238),
        tertiaryContainer = Color(0xFF3A2B61),
        onTertiaryContainer = Color(0xFFEDE4FF),
        background = ControlPcColors.BackgroundTop,
        onBackground = ControlPcColors.TextPrimary,
        surface = ControlPcColors.Surface,
        onSurface = ControlPcColors.TextPrimary,
        surfaceVariant = ControlPcColors.SurfaceHigh,
        onSurfaceVariant = ControlPcColors.TextSecondary,
        outline = Color(0xFF6B7F9C),
        outlineVariant = Color(0xFF253750),
        error = ControlPcColors.Error,
        onError = Color(0xFF3E0912),
        errorContainer = Color(0xFF4A1D26),
        onErrorContainer = Color(0xFFFFDADF),
        inverseSurface = Color(0xFFE7EEFA),
        inverseOnSurface = Color(0xFF142033),
        inversePrimary = Color(0xFF1E6F8A),
        scrim = Color(0xFF000000),
    )

private val ControlPcTypography =
    Typography().let { base ->
        base.copy(
            headlineLarge = base.headlineLarge.copy(fontWeight = FontWeight.SemiBold),
            headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
            headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
            titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold),
            titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            titleSmall = base.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        )
    }

private val ControlPcShapes =
    Shapes(
        extraSmall = RoundedCornerShape(10.dp),
        small = RoundedCornerShape(14.dp),
        medium = RoundedCornerShape(20.dp),
        large = RoundedCornerShape(28.dp),
        extraLarge = RoundedCornerShape(34.dp),
    )

@Composable
fun ControlPcTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ControlPcColorScheme,
        typography = ControlPcTypography,
        shapes = ControlPcShapes,
        content = content,
    )
}
