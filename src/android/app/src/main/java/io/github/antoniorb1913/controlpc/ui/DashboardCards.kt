@file:Suppress("MagicNumber", "LongMethod")

package io.github.antoniorb1913.controlpc.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcColors

@Composable
internal fun DashboardCards(
    wide: Boolean,
    onOpenMonitoring: () -> Unit,
    onOpenTransfers: () -> Unit,
    onOpenCleanup: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (wide) {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(CARD_GAP),
        ) {
            MonitoringCard(
                onClick = onOpenMonitoring,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
            TransfersCard(
                onClick = onOpenTransfers,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
            CleanupCard(
                onClick = onOpenCleanup,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
        }
    } else {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(CARD_GAP),
        ) {
            MonitoringCard(
                onClick = onOpenMonitoring,
                modifier = Modifier.fillMaxWidth().height(STACKED_CARD_HEIGHT),
            )
            TransfersCard(
                onClick = onOpenTransfers,
                modifier = Modifier.fillMaxWidth().height(STACKED_CARD_HEIGHT),
            )
            CleanupCard(
                onClick = onOpenCleanup,
                modifier = Modifier.fillMaxWidth().height(STACKED_CARD_HEIGHT),
            )
        }
    }
}

@Composable
private fun MonitoringCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    DashboardNavigationCard(
        title = stringResource(R.string.dashboard_section_monitoring),
        subtitle = stringResource(R.string.dashboard_monitoring_subtitle),
        accent = ControlPcColors.MonitorAccent,
        glowColor = ControlPcColors.MonitorGlow,
        glowSpots = MONITOR_GLOW_SPOTS,
        cardColors =
            listOf(
                ControlPcColors.MonitorCardTop,
                ControlPcColors.MonitorCardMiddle,
                ControlPcColors.MonitorCardBottom,
            ),
        onClick = onClick,
        testTag = "dashboard-monitoring-card",
        artwork = R.drawable.dashboard_icon_monitoring,
        artworkWidthFraction = MONITOR_ARTWORK_WIDTH_FRACTION,
        artworkScaleX = 1.014f,
        artworkScaleY = 1.023f,
        artworkOffsetX = (-0.65).dp,
        artworkOffsetY = 2.51.dp,
        textStartFraction = MONITOR_TEXT_START_FRACTION,
        modifier = modifier,
    )
}

@Composable
private fun TransfersCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    DashboardNavigationCard(
        title = stringResource(R.string.dashboard_transfers_title),
        subtitle = stringResource(R.string.dashboard_transfers_subtitle),
        accent = ControlPcColors.TransferAccent,
        glowColor = ControlPcColors.TransferGlow,
        glowSpots = TRANSFER_GLOW_SPOTS,
        cardColors =
            listOf(
                ControlPcColors.TransferCardTop,
                ControlPcColors.TransferCardMiddle,
                ControlPcColors.TransferCardBottom,
            ),
        onClick = onClick,
        testTag = "dashboard-transfers-card",
        artwork = R.drawable.dashboard_icon_transfer,
        artworkWidthFraction = TRANSFER_ARTWORK_WIDTH_FRACTION,
        artworkScaleX = 1.299f,
        artworkScaleY = 1.045f,
        artworkOffsetX = (-3.0).dp,
        artworkOffsetY = 8.49.dp,
        textStartFraction = TRANSFER_TEXT_START_FRACTION,
        modifier = modifier,
    )
}

@Composable
private fun CleanupCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    DashboardNavigationCard(
        title = stringResource(R.string.dashboard_section_cleanup),
        subtitle = stringResource(R.string.dashboard_cleanup_subtitle),
        accent = ControlPcColors.CleanupAccent,
        glowColor = ControlPcColors.CleanupGlow,
        glowSpots = CLEANUP_GLOW_SPOTS,
        cardColors =
            listOf(
                ControlPcColors.CleanupCardTop,
                ControlPcColors.CleanupCardMiddle,
                ControlPcColors.CleanupCardBottom,
            ),
        onClick = onClick,
        testTag = "dashboard-cleanup-card",
        artwork = R.drawable.dashboard_icon_cleanup,
        artworkWidthFraction = CLEANUP_ARTWORK_WIDTH_FRACTION,
        artworkScaleX = 1.124f,
        artworkScaleY = 1.067f,
        artworkOffsetX = (-13.0).dp,
        artworkOffsetY = 4.0.dp,
        textStartFraction = CLEANUP_TEXT_START_FRACTION,
        modifier = modifier,
    )
}

@Composable
private fun DashboardNavigationCard(
    title: String,
    subtitle: String,
    accent: Color,
    glowColor: Color,
    glowSpots: List<DashboardCardGlow>,
    cardColors: List<Color>,
    onClick: () -> Unit,
    testTag: String,
    @DrawableRes artwork: Int,
    artworkWidthFraction: Float,
    artworkScaleX: Float,
    artworkScaleY: Float,
    artworkOffsetX: Dp,
    artworkOffsetY: Dp,
    textStartFraction: Float,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(CARD_CORNER_RADIUS)
    val detailsLabel = stringResource(R.string.dashboard_details)
    val border =
        Brush.linearGradient(
            colors =
                listOf(
                    Color.White.copy(alpha = 0.58f),
                    accent.copy(alpha = 0.30f),
                    Color.White.copy(alpha = 0.08f),
                    Color.White.copy(alpha = 0.04f),
                    accent.copy(alpha = 0.24f),
                    Color.White.copy(alpha = 0.50f),
                ),
        )

    Box(
        modifier =
            modifier
                .testTag(testTag)
                .shadow(
                    elevation = 5.dp,
                    shape = shape,
                    clip = false,
                    ambientColor = accent.copy(alpha = 0.24f),
                    spotColor = accent.copy(alpha = 0.24f),
                ).clip(shape)
                .background(Brush.verticalGradient(cardColors))
                .clickable(
                    onClickLabel = detailsLabel,
                    role = Role.Button,
                    onClick = onClick,
                ).border(0.85.dp, border, shape),
    ) {
        NavigationCardBackground(accent = accent, glowColor = glowColor, glowSpots = glowSpots)
        NavigationCardForeground(
            title = title,
            subtitle = subtitle,
            accent = accent,
            artwork = artwork,
            artworkWidthFraction = artworkWidthFraction,
            artworkScaleX = artworkScaleX,
            artworkScaleY = artworkScaleY,
            artworkOffsetX = artworkOffsetX,
            artworkOffsetY = artworkOffsetY,
            textStartFraction = textStartFraction,
            modifier = Modifier.matchParentSize().padding(top = 8.dp, bottom = 17.dp),
        )
    }
}

@Composable
private fun NavigationCardForeground(
    title: String,
    subtitle: String,
    accent: Color,
    @DrawableRes artwork: Int,
    artworkWidthFraction: Float,
    artworkScaleX: Float,
    artworkScaleY: Float,
    artworkOffsetX: Dp,
    artworkOffsetY: Dp,
    textStartFraction: Float,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier) {
        val cardWidth = maxWidth
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                ) {
                    Image(
                        painter = painterResource(artwork),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier =
                            Modifier
                                .align(Alignment.CenterStart)
                                .fillMaxWidth(artworkWidthFraction)
                                .fillMaxHeight()
                                .graphicsLayer {
                                    scaleX = artworkScaleX
                                    scaleY = artworkScaleY
                                    translationX = artworkOffsetX.toPx()
                                    translationY = artworkOffsetY.toPx()
                                },
                    )
                }
                Column(
                    modifier = Modifier.fillMaxWidth().padding(start = cardWidth * textStartFraction),
                    horizontalAlignment = Alignment.Start,
                ) {
                    Text(
                        text = title,
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 19.sp,
                        textAlign = TextAlign.Start,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(2.67.dp))
                    Text(
                        text = subtitle,
                        color = Color.White.copy(alpha = 0.86f),
                        fontSize = 9.sp,
                        lineHeight = 12.sp,
                        textAlign = TextAlign.Start,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.height(12.67.dp))
                Box(
                    modifier =
                        Modifier
                            .width(41.dp)
                            .height(2.dp)
                            .background(accent.copy(alpha = 0.85f), RoundedCornerShape(50)),
                )
            }
            NavigationCardArrow(
                accent = accent,
                modifier = Modifier.align(Alignment.TopEnd).padding(top = 16.5.dp, end = 17.5.dp),
            )
        }
    }
}

@Composable
private fun NavigationCardArrow(
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val border =
        Brush.linearGradient(
            colors =
                listOf(
                    Color.White.copy(alpha = 0.62f),
                    accent.copy(alpha = 0.30f),
                    accent.copy(alpha = 0.84f),
                ),
        )
    Box(
        modifier =
            modifier
                .size(30.dp)
                .shadow(
                    elevation = 5.dp,
                    shape = CircleShape,
                    clip = false,
                    ambientColor = accent.copy(alpha = 0.45f),
                    spotColor = accent.copy(alpha = 0.45f),
                ).clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        colors =
                            listOf(
                                Color.White.copy(alpha = 0.14f),
                                accent.copy(alpha = 0.22f),
                                Color(0xFF03152E).copy(alpha = 0.86f),
                            ),
                    ),
                ).border(1.2.dp, border, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        DashboardChevron(
            modifier = Modifier.size(13.dp),
            color = Color.White,
        )
    }
}

@Composable
private fun NavigationCardBackground(
    accent: Color,
    glowColor: Color,
    glowSpots: List<DashboardCardGlow>,
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val width = size.width
        val height = size.height

        for (spot in glowSpots) {
            drawRect(
                brush =
                    Brush.radialGradient(
                        colors = spot.colors,
                        center = Offset(width * spot.centerX, height * spot.centerY),
                        radius = width * spot.radiusFraction,
                    ),
            )
        }

        val lowerBandEdge =
            Path().apply {
                moveTo(-width * 0.06f, height * 0.94f)
                cubicTo(
                    width * 0.18f,
                    height * 0.84f,
                    width * 0.29f,
                    height,
                    width * 0.47f,
                    height * 0.92f,
                )
                cubicTo(
                    width * 0.64f,
                    height * 0.84f,
                    width * 0.79f,
                    height * 0.98f,
                    width * 1.06f,
                    height * 0.86f,
                )
            }
        val lowerBand =
            Path().apply {
                addPath(lowerBandEdge)
                lineTo(width * 1.06f, height * 1.02f)
                lineTo(-width * 0.06f, height * 1.02f)
                close()
            }
        drawPath(
            path = lowerBand,
            brush =
                Brush.verticalGradient(
                    colors =
                        listOf(
                            glowColor.copy(alpha = 0.16f),
                            glowColor.copy(alpha = 0.22f),
                            glowColor.copy(alpha = 0.1f),
                        ),
                    startY = height * 0.84f,
                    endY = height,
                ),
        )
        drawPath(
            path = lowerBandEdge,
            brush =
                Brush.horizontalGradient(
                    colors =
                        listOf(
                            accent.copy(alpha = 0.12f),
                            accent.copy(alpha = 0.18f),
                            accent.copy(alpha = 0.08f),
                        ),
                ),
            style = Stroke(width = height * 0.006f, cap = StrokeCap.Round),
        )

        val leftUpperEdge =
            Path().apply {
                moveTo(-width * 0.06f, height * 0.56f)
                cubicTo(
                    width * 0.08f,
                    height * 0.55f,
                    width * 0.15f,
                    height * 0.71f,
                    width * 0.24f,
                    height * 0.83f,
                )
                cubicTo(
                    width * 0.32f,
                    height * 0.93f,
                    width * 0.4f,
                    height * 0.98f,
                    width * 0.52f,
                    height * 1.03f,
                )
            }
        val leftUpper =
            Path().apply {
                addPath(leftUpperEdge)
                lineTo(-width * 0.06f, height * 1.03f)
                close()
            }
        drawPath(
            path = leftUpper,
            brush =
                Brush.linearGradient(
                    colors =
                        listOf(
                            glowColor.copy(alpha = 0.44f),
                            glowColor.copy(alpha = 0.28f),
                            glowColor.copy(alpha = 0.08f),
                            Color.Transparent,
                        ),
                    start = Offset(0f, height * 0.55f),
                    end = Offset(width * 0.52f, height),
                ),
        )
        drawPath(
            path = leftUpperEdge,
            brush =
                Brush.horizontalGradient(
                    colors =
                        listOf(
                            accent.copy(alpha = 0.5f),
                            accent.copy(alpha = 0.42f),
                            accent.copy(alpha = 0.16f),
                            Color.Transparent,
                        ),
                ),
            style = Stroke(width = height * 0.009f, cap = StrokeCap.Round),
        )

        val leftInnerEdge =
            Path().apply {
                moveTo(-width * 0.06f, height * 0.68f)
                cubicTo(
                    width * 0.08f,
                    height * 0.68f,
                    width * 0.13f,
                    height * 0.79f,
                    width * 0.22f,
                    height * 0.88f,
                )
                cubicTo(
                    width * 0.3f,
                    height * 0.97f,
                    width * 0.39f,
                    height * 1.0f,
                    width * 0.54f,
                    height * 1.03f,
                )
            }
        val leftInner =
            Path().apply {
                addPath(leftInnerEdge)
                lineTo(-width * 0.06f, height * 1.03f)
                close()
            }
        drawPath(
            path = leftInner,
            brush =
                Brush.linearGradient(
                    colors =
                        listOf(
                            accent.copy(alpha = 0.2f),
                            glowColor.copy(alpha = 0.12f),
                            Color.Transparent,
                        ),
                    start = Offset(0f, height * 0.68f),
                    end = Offset(width * 0.54f, height),
                ),
        )
        drawPath(
            path = leftInnerEdge,
            brush =
                Brush.horizontalGradient(
                    colors =
                        listOf(
                            accent.copy(alpha = 0.3f),
                            accent.copy(alpha = 0.24f),
                            accent.copy(alpha = 0.06f),
                        ),
                ),
            style = Stroke(width = height * 0.006f, cap = StrokeCap.Round),
        )

        val rightUpperEdge =
            Path().apply {
                moveTo(width * 1.06f, height * 0.64f)
                cubicTo(
                    width * 0.92f,
                    height * 0.64f,
                    width * 0.83f,
                    height * 0.78f,
                    width * 0.74f,
                    height * 0.86f,
                )
                cubicTo(
                    width * 0.67f,
                    height * 0.93f,
                    width * 0.61f,
                    height * 0.97f,
                    width * 0.54f,
                    height * 1.03f,
                )
            }
        val rightUpper =
            Path().apply {
                addPath(rightUpperEdge)
                lineTo(width * 1.06f, height * 1.03f)
                close()
            }
        drawPath(
            path = rightUpper,
            brush =
                Brush.linearGradient(
                    colors =
                        listOf(
                            glowColor.copy(alpha = 0.42f),
                            glowColor.copy(alpha = 0.26f),
                            glowColor.copy(alpha = 0.07f),
                            Color.Transparent,
                        ),
                    start = Offset(width, height * 0.64f),
                    end = Offset(width * 0.54f, height),
                ),
        )
        drawPath(
            path = rightUpperEdge,
            brush =
                Brush.horizontalGradient(
                    colors =
                        listOf(
                            Color.Transparent,
                            accent.copy(alpha = 0.16f),
                            accent.copy(alpha = 0.42f),
                            accent.copy(alpha = 0.48f),
                        ),
                ),
            style = Stroke(width = height * 0.009f, cap = StrokeCap.Round),
        )

        val rightInnerEdge =
            Path().apply {
                moveTo(width * 1.06f, height * 0.77f)
                cubicTo(
                    width * 0.95f,
                    height * 0.77f,
                    width * 0.88f,
                    height * 0.87f,
                    width * 0.8f,
                    height * 0.92f,
                )
                cubicTo(
                    width * 0.73f,
                    height * 0.97f,
                    width * 0.67f,
                    height * 0.99f,
                    width * 0.58f,
                    height * 1.03f,
                )
            }
        val rightInner =
            Path().apply {
                addPath(rightInnerEdge)
                lineTo(width * 1.06f, height * 1.03f)
                close()
            }
        drawPath(
            path = rightInner,
            brush =
                Brush.linearGradient(
                    colors =
                        listOf(
                            accent.copy(alpha = 0.18f),
                            glowColor.copy(alpha = 0.11f),
                            Color.Transparent,
                        ),
                    start = Offset(width, height * 0.77f),
                    end = Offset(width * 0.58f, height),
                ),
        )
        drawPath(
            path = rightInnerEdge,
            brush =
                Brush.horizontalGradient(
                    colors =
                        listOf(
                            Color.Transparent,
                            accent.copy(alpha = 0.05f),
                            accent.copy(alpha = 0.22f),
                            accent.copy(alpha = 0.28f),
                        ),
                ),
            style = Stroke(width = height * 0.006f, cap = StrokeCap.Round),
        )
        drawRect(
            brush =
                Brush.radialGradient(
                    colors =
                        listOf(
                            Color(0x7A000108),
                            Color(0x52000107),
                            Color.Transparent,
                        ),
                    center = Offset(width * 0.62f, height * 0.66f),
                    radius = width * 0.40f,
                ),
        )
        drawRect(
            brush =
                Brush.verticalGradient(
                    colors = listOf(Color.White.copy(alpha = 0.10f), Color.Transparent),
                    startY = 0f,
                    endY = height * 0.26f,
                ),
        )

        val glassInset = 1.1.dp.toPx()
        drawRoundRect(
            brush =
                Brush.linearGradient(
                    colors =
                        listOf(
                            Color.White.copy(alpha = 0.44f),
                            accent.copy(alpha = 0.18f),
                            Color.White.copy(alpha = 0.03f),
                            Color.Transparent,
                            accent.copy(alpha = 0.14f),
                            Color.White.copy(alpha = 0.38f),
                        ),
                    start = Offset(0f, 0f),
                    end = Offset(width, height),
                ),
            topLeft = Offset(glassInset, glassInset),
            size = Size(width - glassInset * 2f, height - glassInset * 2f),
            cornerRadius = CornerRadius(CARD_CORNER_RADIUS.toPx()),
            style = Stroke(width = 0.75.dp.toPx()),
        )
        val refractionInset = 2.1.dp.toPx()
        drawRoundRect(
            brush =
                Brush.linearGradient(
                    colors =
                        listOf(
                            accent.copy(alpha = 0.14f),
                            Color.Transparent,
                            Color.White.copy(alpha = 0.05f),
                            Color.White.copy(alpha = 0.02f),
                            accent.copy(alpha = 0.12f),
                        ),
                    start = Offset(0f, 0f),
                    end = Offset(width, height),
                ),
            topLeft = Offset(refractionInset, refractionInset),
            size = Size(width - refractionInset * 2f, height - refractionInset * 2f),
            cornerRadius = CornerRadius(CARD_CORNER_RADIUS.toPx()),
            style = Stroke(width = 0.5.dp.toPx()),
        )
    }
}

@Composable
private fun DashboardChevron(
    modifier: Modifier = Modifier,
    color: Color,
) {
    Canvas(modifier = modifier) {
        val path =
            Path().apply {
                moveTo(size.width * 0.32f, size.height * 0.16f)
                lineTo(size.width * 0.72f, size.height * 0.50f)
                lineTo(size.width * 0.32f, size.height * 0.84f)
            }
        drawPath(
            path = path,
            color = color,
            style =
                androidx.compose.ui.graphics.drawscope.Stroke(
                    width = size.minDimension * 0.18f,
                    cap = StrokeCap.Round,
                    join = androidx.compose.ui.graphics.StrokeJoin.Round,
                ),
        )
    }
}

private val CARD_CORNER_RADIUS = 20.dp
private val CARD_GAP = 10.dp
private val STACKED_CARD_HEIGHT = 238.dp

private data class DashboardCardGlow(
    val centerX: Float,
    val centerY: Float,
    val radiusFraction: Float,
    val colors: List<Color>,
)

private val MONITOR_GLOW_SPOTS =
    listOf(
        DashboardCardGlow(
            centerX = 0.02f,
            centerY = 0.04f,
            radiusFraction = 0.42f,
            colors =
                listOf(
                    Color(0x990052E0),
                    Color(0x33003AB0),
                    Color.Transparent,
                ),
        ),
        DashboardCardGlow(
            centerX = 1f,
            centerY = -0.02f,
            radiusFraction = 0.08f,
            colors = listOf(Color(0x11005BFF), Color.Transparent),
        ),
        DashboardCardGlow(
            centerX = 0.02f,
            centerY = 1f,
            radiusFraction = 0.34f,
            colors =
                listOf(
                    Color(0xCC005BFF),
                    Color(0x55004CCF),
                    Color.Transparent,
                ),
        ),
        DashboardCardGlow(
            centerX = 1f,
            centerY = 1f,
            radiusFraction = 0.22f,
            colors = listOf(Color(0x99005BFF), Color.Transparent),
        ),
        DashboardCardGlow(
            centerX = 0.01f,
            centerY = -0.02f,
            radiusFraction = 0.20f,
            colors = listOf(Color(0xE600D2FF), Color.Transparent),
        ),
    )

private val TRANSFER_GLOW_SPOTS =
    listOf(
        DashboardCardGlow(
            centerX = 0.02f,
            centerY = -0.02f,
            radiusFraction = 0.36f,
            colors =
                listOf(
                    Color(0xCCB13CFF),
                    Color(0x555A18B8),
                    Color.Transparent,
                ),
        ),
        DashboardCardGlow(
            centerX = 1f,
            centerY = -0.02f,
            radiusFraction = 0.08f,
            colors = listOf(Color(0x11B13CFF), Color.Transparent),
        ),
        DashboardCardGlow(
            centerX = 0.02f,
            centerY = 1f,
            radiusFraction = 0.20f,
            colors = listOf(Color(0x779A2EFF), Color.Transparent),
        ),
        DashboardCardGlow(
            centerX = 1f,
            centerY = 1f,
            radiusFraction = 0.24f,
            colors = listOf(Color(0x889A2EFF), Color.Transparent),
        ),
        DashboardCardGlow(
            centerX = -0.02f,
            centerY = 0.55f,
            radiusFraction = 0.18f,
            colors = listOf(Color(0x883F00B0), Color.Transparent),
        ),
        DashboardCardGlow(
            centerX = 1.02f,
            centerY = 0.55f,
            radiusFraction = 0.15f,
            colors = listOf(Color(0x663300A8), Color.Transparent),
        ),
    )

private val CLEANUP_GLOW_SPOTS =
    listOf(
        DashboardCardGlow(
            centerX = 0.02f,
            centerY = -0.02f,
            radiusFraction = 0.36f,
            colors =
                listOf(
                    Color(0xCC0BD9A2),
                    Color(0x44008A6A),
                    Color.Transparent,
                ),
        ),
        DashboardCardGlow(
            centerX = 1f,
            centerY = -0.02f,
            radiusFraction = 0.11f,
            colors = listOf(Color(0x2200C48F), Color.Transparent),
        ),
        DashboardCardGlow(
            centerX = 0.02f,
            centerY = 1f,
            radiusFraction = 0.14f,
            colors = listOf(Color(0x3300B982), Color.Transparent),
        ),
        DashboardCardGlow(
            centerX = 1f,
            centerY = 1f,
            radiusFraction = 0.26f,
            colors =
                listOf(
                    Color(0xF000EF9F),
                    Color(0x9900C48F),
                    Color.Transparent,
                ),
        ),
        DashboardCardGlow(
            centerX = 0f,
            centerY = 0.55f,
            radiusFraction = 0.16f,
            colors = listOf(Color(0x6600A87A), Color.Transparent),
        ),
        DashboardCardGlow(
            centerX = 1f,
            centerY = 0.55f,
            radiusFraction = 0.13f,
            colors = listOf(Color(0x5500A87A), Color.Transparent),
        ),
    )
private const val MONITOR_ARTWORK_WIDTH_FRACTION = 0.66f
private const val MONITOR_TEXT_START_FRACTION = 0.357f
private const val TRANSFER_ARTWORK_WIDTH_FRACTION = 0.70f
private const val TRANSFER_TEXT_START_FRACTION = 0.385f
private const val CLEANUP_ARTWORK_WIDTH_FRACTION = 0.72f
private const val CLEANUP_TEXT_START_FRACTION = 0.422f
