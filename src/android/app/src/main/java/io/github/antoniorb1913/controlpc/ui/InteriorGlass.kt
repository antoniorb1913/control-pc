@file:Suppress("LongMethod", "MagicNumber")

package io.github.antoniorb1913.controlpc.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcColors

@Composable
internal fun InteriorBackdrop(
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        drawRect(
            brush =
                Brush.verticalGradient(
                    colors =
                        listOf(
                            ControlPcColors.DashboardBackgroundTop,
                            Color(0xFF010610),
                            ControlPcColors.DashboardBackgroundBottom,
                        ),
                ),
        )
        drawRect(
            brush =
                Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = 0.14f), Color.Transparent),
                    center = Offset(width * 0.10f, -height * 0.04f),
                    radius = width * 0.48f,
                ),
        )
        drawRect(
            brush =
                Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = 0.09f), Color.Transparent),
                    center = Offset(width * 0.95f, height * 1.02f),
                    radius = width * 0.46f,
                ),
        )
        drawRect(
            brush =
                Brush.radialGradient(
                    colors = listOf(Color(0x141E6BFF), Color.Transparent),
                    center = Offset(width * 0.55f, height * 0.48f),
                    radius = width * 0.55f,
                ),
        )
    }
}

internal fun Modifier.interiorGlassPanel(
    accent: Color,
    cornerRadius: Dp = 22.dp,
    elevated: Boolean = true,
): Modifier {
    val shape = RoundedCornerShape(cornerRadius)
    val shadowed =
        if (elevated) {
            shadow(
                elevation = 10.dp,
                shape = shape,
                clip = false,
                ambientColor = accent.copy(alpha = 0.34f),
                spotColor = accent.copy(alpha = 0.42f),
            )
        } else {
            this
        }
    return shadowed
        .clip(shape)
        .drawBehind {
            drawRect(
                brush =
                    Brush.linearGradient(
                        colors =
                            listOf(
                                Color(0xE80D1D37),
                                Color(0xED071122),
                                Color(0xF2030814),
                            ),
                        start = Offset.Zero,
                        end = Offset(size.width, size.height),
                    ),
            )
            drawRect(
                brush =
                    Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.16f), Color.Transparent),
                        center = Offset(size.width * 0.94f, -size.height * 0.06f),
                        radius = size.maxDimension * 0.78f,
                    ),
            )
            drawRect(
                brush =
                    Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.06f), Color.Transparent),
                        center = Offset(size.width * 0.05f, size.height * 1.02f),
                        radius = size.maxDimension * 0.66f,
                    ),
            )
            drawRect(
                brush =
                    Brush.verticalGradient(
                        colors = listOf(Color.White.copy(alpha = 0.08f), Color.Transparent),
                        startY = 0f,
                        endY = size.height * 0.30f,
                    ),
            )
            val stroke = 0.9.dp.toPx()
            drawRoundRect(
                brush =
                    Brush.linearGradient(
                        colors =
                            listOf(
                                Color.White.copy(alpha = 0.44f),
                                accent.copy(alpha = 0.24f),
                                Color.White.copy(alpha = 0.05f),
                                Color.White.copy(alpha = 0.20f),
                            ),
                        start = Offset.Zero,
                        end = Offset(size.width, size.height),
                    ),
                topLeft = Offset(stroke / 2f, stroke / 2f),
                size = Size(size.width - stroke, size.height - stroke),
                cornerRadius = CornerRadius(cornerRadius.toPx()),
                style = Stroke(width = stroke),
            )
        }
}

internal fun Modifier.interiorGlassPill(
    accent: Color,
    emphasized: Boolean = false,
    horizontalInset: Dp = 0.dp,
    verticalInset: Dp = 0.dp,
): Modifier {
    val shape = RoundedCornerShape(percent = 50)
    return clip(shape).drawBehind {
        val left = horizontalInset.toPx()
        val top = verticalInset.toPx()
        val pillWidth = (size.width - left * 2f).coerceAtLeast(0f)
        val pillHeight = (size.height - top * 2f).coerceAtLeast(0f)
        if (pillWidth <= 0f || pillHeight <= 0f) {
            return@drawBehind
        }
        val pillTopLeft = Offset(left, top)
        val pillSize = Size(pillWidth, pillHeight)
        val pillCorner = CornerRadius(pillHeight / 2f)
        if (emphasized) {
            drawRoundRect(
                brush =
                    Brush.horizontalGradient(
                        colors =
                            listOf(
                                accent.copy(alpha = 0.94f),
                                accent.copy(alpha = 0.70f),
                            ),
                    ),
                topLeft = pillTopLeft,
                size = pillSize,
                cornerRadius = pillCorner,
            )
        } else {
            drawRoundRect(
                brush =
                    Brush.linearGradient(
                        colors =
                            listOf(
                                Color(0xD90F2140),
                                Color(0xD9060D1A),
                            ),
                        start = Offset.Zero,
                        end = Offset(size.width, size.height),
                    ),
                topLeft = pillTopLeft,
                size = pillSize,
                cornerRadius = pillCorner,
            )
            drawRoundRect(
                brush =
                    Brush.verticalGradient(
                        colors = listOf(Color.White.copy(alpha = 0.10f), Color.Transparent),
                        startY = top,
                        endY = top + pillHeight * 0.55f,
                    ),
                topLeft = pillTopLeft,
                size = pillSize,
                cornerRadius = pillCorner,
            )
        }
        val stroke = 0.8.dp.toPx()
        drawRoundRect(
            brush =
                Brush.horizontalGradient(
                    colors =
                        listOf(
                            Color.White.copy(alpha = 0.34f),
                            accent.copy(alpha = if (emphasized) 0.70f else 0.30f),
                            Color.White.copy(alpha = 0.12f),
                        ),
                ),
            topLeft = Offset(left + stroke / 2f, top + stroke / 2f),
            size = Size(pillWidth - stroke, pillHeight - stroke),
            cornerRadius = CornerRadius((pillHeight - stroke) / 2f),
            style = Stroke(width = stroke),
        )
    }
}

internal fun Modifier.interiorGlassChip(
    accent: Color,
    selected: Boolean,
    cornerRadius: Dp = 14.dp,
): Modifier {
    val shape = RoundedCornerShape(cornerRadius)
    return clip(shape).drawBehind {
        drawRect(
            brush =
                if (selected) {
                    Brush.horizontalGradient(
                        colors =
                            listOf(
                                accent.copy(alpha = 0.30f),
                                accent.copy(alpha = 0.10f),
                                Color(0x1AFFFFFF),
                            ),
                    )
                } else {
                    Brush.verticalGradient(
                        colors =
                            listOf(
                                Color(0x18FFFFFF),
                                Color(0x0AFFFFFF),
                            ),
                    )
                },
        )
        val stroke = 0.9.dp.toPx()
        drawRoundRect(
            brush =
                Brush.linearGradient(
                    colors =
                        if (selected) {
                            listOf(
                                accent.copy(alpha = 0.65f),
                                Color.White.copy(alpha = 0.25f),
                                accent.copy(alpha = 0.40f),
                            )
                        } else {
                            listOf(
                                Color.White.copy(alpha = 0.16f),
                                Color.White.copy(alpha = 0.05f),
                            )
                        },
                    start = Offset.Zero,
                    end = Offset(size.width, size.height),
                ),
            topLeft = Offset(stroke / 2f, stroke / 2f),
            size = Size(size.width - stroke, size.height - stroke),
            cornerRadius = CornerRadius(cornerRadius.toPx()),
            style = Stroke(width = stroke),
        )
    }
}

@Composable
internal fun InteriorTextButton(
    text: String,
    onClick: () -> Unit,
    accent: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    compact: Boolean = false,
) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier =
            modifier.interiorGlassPill(
                accent = if (enabled) accent else ControlPcColors.TextSecondary,
                horizontalInset = if (compact) 4.dp else 0.dp,
                verticalInset = if (compact) 8.dp else 0.dp,
            ),
        shape = RoundedCornerShape(percent = 50),
        contentPadding =
            if (compact) {
                PaddingValues(horizontal = 8.dp, vertical = 0.dp)
            } else {
                ButtonDefaults.TextButtonContentPadding
            },
        colors =
            ButtonDefaults.textButtonColors(
                contentColor = accent,
                disabledContentColor = ControlPcColors.TextSecondary.copy(alpha = 0.45f),
            ),
    ) {
        Text(
            text = text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun InteriorPrimaryButton(
    text: String,
    onClick: () -> Unit,
    accent: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier =
            modifier.interiorGlassPill(
                accent = if (enabled) accent else ControlPcColors.TextSecondary,
            ),
        shape = RoundedCornerShape(percent = 50),
        colors =
            ButtonDefaults.buttonColors(
                containerColor = Color.Transparent,
                contentColor = accent,
                disabledContainerColor = Color.Transparent,
                disabledContentColor = ControlPcColors.TextSecondary.copy(alpha = 0.5f),
            ),
    ) {
        Text(
            text = text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun InteriorAlertDialog(
    onDismissRequest: () -> Unit,
    accent: Color,
    modifier: Modifier = Modifier,
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
) {
    MaterialTheme(
        colorScheme =
            MaterialTheme.colorScheme.copy(
                primary = accent,
                onPrimary = Color(0xFF04131F),
            ),
    ) {
        AlertDialog(
            onDismissRequest = onDismissRequest,
            modifier =
                modifier.interiorGlassPanel(
                    accent = accent,
                    cornerRadius = 24.dp,
                ),
            confirmButton = confirmButton,
            dismissButton = dismissButton,
            title = title,
            text = text,
            shape = RoundedCornerShape(24.dp),
            containerColor = Color.Transparent,
            titleContentColor = ControlPcColors.TextPrimary,
            textContentColor = ControlPcColors.TextSecondary,
            tonalElevation = 0.dp,
        )
    }
}

@Composable
internal fun interiorTextFieldColors(accent: Color): TextFieldColors =
    OutlinedTextFieldDefaults.colors(
        focusedTextColor = ControlPcColors.TextPrimary,
        unfocusedTextColor = ControlPcColors.TextPrimary,
        disabledTextColor = ControlPcColors.TextSecondary,
        errorTextColor = ControlPcColors.TextPrimary,
        focusedContainerColor = Color(0x660A1628),
        unfocusedContainerColor = Color(0x440A1628),
        disabledContainerColor = Color(0x220A1628),
        errorContainerColor = Color(0x552B1118),
        cursorColor = accent,
        errorCursorColor = ControlPcColors.Error,
        focusedBorderColor = accent,
        unfocusedBorderColor = Color.White.copy(alpha = 0.22f),
        disabledBorderColor = Color.White.copy(alpha = 0.10f),
        errorBorderColor = ControlPcColors.Error,
        focusedLabelColor = accent,
        unfocusedLabelColor = ControlPcColors.TextSecondary,
        disabledLabelColor = ControlPcColors.TextSecondary.copy(alpha = 0.5f),
        errorLabelColor = ControlPcColors.Error,
        focusedPlaceholderColor = ControlPcColors.TextSecondary,
        unfocusedPlaceholderColor = ControlPcColors.TextSecondary,
        focusedSupportingTextColor = ControlPcColors.TextSecondary,
        unfocusedSupportingTextColor = ControlPcColors.TextSecondary,
    )
