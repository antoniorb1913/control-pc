@file:Suppress("MagicNumber")

package io.github.antoniorb1913.controlpc.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.telemetry.TelemetryConnectionState
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcColors

@Composable
internal fun DashboardTopBar(
    state: ControlPcUiState,
    live: Boolean,
    isFresh: Boolean,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val chip = dashboardConnectionChip(state, live, isFresh)

    BoxWithConstraints(
        modifier =
            modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
    ) {
        if (maxWidth >= HEADER_WIDE_MIN_WIDTH) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Brand(Modifier.weight(1f).padding(start = HEADER_LEFT_INSET))
                DashboardStatusPill(
                    chip = chip,
                )
                Spacer(modifier = Modifier.width(10.dp))
                DashboardSettingsButton(onClick = onOpenSettings)
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement =
                    androidx.compose.foundation.layout.Arrangement
                        .spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Brand(Modifier.weight(1f).padding(start = HEADER_LEFT_INSET))
                    DashboardSettingsButton(onClick = onOpenSettings)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.End,
                ) {
                    DashboardStatusPill(
                        chip = chip,
                    )
                }
            }
        }
    }
}

@Composable
private fun Brand(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MonitorProLogo(modifier = Modifier.width(68.dp).height(37.dp).offset(y = 3.dp))
        Spacer(modifier = Modifier.width(19.dp))
        Box(
            modifier =
                Modifier
                    .width(1.dp)
                    .height(37.dp)
                    .background(Color.White.copy(alpha = 0.35f)),
        )
        Spacer(modifier = Modifier.width(22.5.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = brandTitle(),
                color = ControlPcColors.TextPrimary,
                fontSize = 25.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.4).sp,
                lineHeight = 26.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = stringResource(R.string.dashboard_brand_subtitle),
                color = ControlPcColors.DashboardHeaderSecondary,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun brandTitle() =
    buildAnnotatedString {
        append(stringResource(R.string.dashboard_brand_prefix))
        withStyle(SpanStyle(color = ControlPcColors.DashboardLogoBlue)) {
            append(stringResource(R.string.dashboard_brand_suffix))
        }
    }

@Composable
private fun DashboardStatusPill(chip: DashboardConnectionChip) {
    val shape = RoundedCornerShape(STATUS_PILL_CORNER)
    val border =
        Brush.linearGradient(
            colors =
                listOf(
                    Color.White.copy(alpha = 0.55f),
                    Color.White.copy(alpha = 0.12f),
                    Color(0xFF62B8FF).copy(alpha = 0.30f),
                ),
        )

    Box(
        modifier =
            Modifier
                .height(30.dp)
                .shadow(
                    elevation = 5.dp,
                    shape = shape,
                    clip = false,
                    ambientColor = Color(0xFF147BFF).copy(alpha = 0.20f),
                    spotColor = Color(0xFF147BFF).copy(alpha = 0.20f),
                ).clip(shape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xD91A355F), Color(0xCC06162F)),
                    ),
                ).border(1.2.dp, border, shape),
    ) {
        Row(
            modifier = Modifier.fillMaxHeight().padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier =
                    Modifier
                        .size(8.dp)
                        .shadow(
                            elevation = 3.dp,
                            shape = CircleShape,
                            clip = false,
                            ambientColor = chip.dotColor,
                            spotColor = chip.dotColor,
                        ).background(chip.dotColor, CircleShape),
            )
            Spacer(modifier = Modifier.width(7.dp))
            Text(
                text = chip.label,
                color = ControlPcColors.TextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun DashboardSettingsButton(onClick: () -> Unit) {
    val description = stringResource(R.string.settings_title)

    Box(
        modifier =
            Modifier
                .size(SETTINGS_TOUCH_TARGET)
                .clickable(
                    onClickLabel = description,
                    role = Role.Button,
                    onClick = onClick,
                ).semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier =
                Modifier
                    .size(SETTINGS_VISUAL_SIZE)
                    .interiorGlassPill(accent = ControlPcColors.DashboardBlue),
            contentAlignment = Alignment.Center,
        ) {
            SettingsGlyph(
                modifier = Modifier.size(17.dp),
                color = Color.White,
            )
        }
    }
}

@Composable
private fun dashboardConnectionChip(
    state: ControlPcUiState,
    live: Boolean,
    isFresh: Boolean,
): DashboardConnectionChip {
    val label: String
    val dotColor: Color
    when {
        live && isFresh -> {
            label = stringResource(R.string.dashboard_status_live)
            dotColor = ControlPcColors.CleanupAccent
        }

        live -> {
            label = stringResource(R.string.dashboard_status_no_data)
            dotColor = ControlPcColors.Warning
        }

        state.connection is TelemetryConnectionState.Connected -> {
            label =
                if (state.telemetryStatus?.availability == TelemetryServiceAvailabilityUi.Unavailable) {
                    stringResource(R.string.dashboard_status_no_data)
                } else {
                    stringResource(R.string.dashboard_status_connecting)
                }
            dotColor = ControlPcColors.Warning
        }

        state.connection is TelemetryConnectionState.Reconnecting -> {
            label = stringResource(R.string.dashboard_status_reconnecting)
            dotColor = ControlPcColors.Warning
        }

        state.connection is TelemetryConnectionState.Connecting -> {
            label = stringResource(R.string.dashboard_status_connecting)
            dotColor = ControlPcColors.Warning
        }

        state.connection is TelemetryConnectionState.Stopped -> {
            label = stringResource(R.string.dashboard_status_offline)
            dotColor = ControlPcColors.Offline
        }

        else -> {
            label = stringResource(R.string.dashboard_status_offline)
            dotColor = ControlPcColors.Error
        }
    }

    return DashboardConnectionChip(label = label, dotColor = dotColor)
}

internal data class DashboardConnectionChip(
    val label: String,
    val dotColor: Color,
)

private val HEADER_WIDE_MIN_WIDTH = 600.dp
private val HEADER_LEFT_INSET = 19.dp
private val STATUS_PILL_CORNER = 50.dp
private val SETTINGS_TOUCH_TARGET = 48.dp
private val SETTINGS_VISUAL_SIZE = 30.dp
