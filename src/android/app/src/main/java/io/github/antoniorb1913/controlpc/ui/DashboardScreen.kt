package io.github.antoniorb1913.controlpc.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.cleanup.CleanupUiState
import io.github.antoniorb1913.controlpc.dashboard.DashboardTemperaturePreview
import io.github.antoniorb1913.controlpc.dashboard.dashboardTemperaturePreview
import io.github.antoniorb1913.controlpc.files.FilesUiState
import io.github.antoniorb1913.controlpc.telemetry.TelemetryConnectionState
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcColors

@Composable
internal fun DashboardScreen(
    state: ControlPcUiState,
    filesState: FilesUiState,
    cleanupState: CleanupUiState,
    onOpenMonitoring: () -> Unit,
    onOpenTransfers: () -> Unit,
    onOpenCleanup: () -> Unit,
    onOpenSettings: () -> Unit,
    onRequestLocalNetwork: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onDismissMessage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val preview = remember(state.dashboardGroups) { dashboardTemperaturePreview(state.dashboardGroups) }
    val live = isDashboardLive(state)
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        onDismissMessage()
    }

    Box(modifier = modifier.fillMaxSize()) {
        DashboardBackdrop(Modifier.matchParentSize())
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical))
                    .padding(horizontal = DASHBOARD_HORIZONTAL_PADDING, vertical = DASHBOARD_VERTICAL_PADDING),
            verticalArrangement = Arrangement.spacedBy(DASHBOARD_SECTION_GAP),
        ) {
            DashboardTopBar(
                state = state,
                live = live,
                onOpenSettings = onOpenSettings,
            )
            if (state.localNetworkPermissionGranted) {
                DashboardSections(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    preview = preview,
                    live = live,
                    filesState = filesState,
                    cleanupState = cleanupState,
                    onOpenMonitoring = onOpenMonitoring,
                    onOpenTransfers = onOpenTransfers,
                    onOpenCleanup = onOpenCleanup,
                )
            } else {
                DashboardPermissionPanel(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
                    onRequestLocalNetwork = onRequestLocalNetwork,
                    onOpenAppSettings = onOpenAppSettings,
                )
            }
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .safeDrawingPadding()
                    .padding(DASHBOARD_SNACKBAR_PADDING),
        )
    }
}

@Composable
private fun DashboardTopBar(
    state: ControlPcUiState,
    live: Boolean,
    onOpenSettings: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineSmall,
            color = ControlPcColors.TextPrimary,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.weight(1f))
        DashboardStatusChip(state = state, live = live)
        Spacer(modifier = Modifier.width(10.dp))
        DashboardSettingsButton(onClick = onOpenSettings)
    }
}

@Composable
private fun DashboardSettingsButton(onClick: () -> Unit) {
    val description = stringResource(R.string.settings_title)

    Box(
        modifier =
            Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.08f))
                .clickable(
                    onClickLabel = description,
                    role = Role.Button,
                    onClick = onClick,
                ).semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        SettingsGlyph(
            modifier = Modifier.size(22.dp),
            color = ControlPcColors.TextPrimary,
        )
    }
}

@Composable
private fun DashboardStatusChip(
    state: ControlPcUiState,
    live: Boolean,
) {
    val status = dashboardConnectionChip(state, live)

    Row(
        modifier =
            Modifier
                .clip(RoundedCornerShape(STATUS_CHIP_CORNER_PERCENT))
                .background(Color.White.copy(alpha = 0.07f))
                .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier
                    .size(7.dp)
                    .background(status.dotColor, CircleShape),
        )
        Text(
            text = status.label,
            style = MaterialTheme.typography.labelSmall,
            color = ControlPcColors.TextPrimary,
            maxLines = 1,
        )
    }
}

@Composable
private fun dashboardConnectionChip(
    state: ControlPcUiState,
    live: Boolean,
): DashboardConnectionChip {
    val label: String
    val dotColor: Color
    when {
        live -> {
            label = stringResource(R.string.dashboard_status_live)
            dotColor = ControlPcColors.Teal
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

@Composable
private fun DashboardPermissionPanel(
    modifier: Modifier = Modifier,
    onRequestLocalNetwork: () -> Unit,
    onOpenAppSettings: () -> Unit,
) {
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        PermissionCard(
            title = stringResource(R.string.local_network_title),
            message = stringResource(R.string.local_network_explanation),
            primaryLabel = stringResource(R.string.local_network_allow),
            onPrimary = onRequestLocalNetwork,
            onOpenSettings = onOpenAppSettings,
        )
    }
}

@Composable
private fun DashboardSections(
    modifier: Modifier = Modifier,
    preview: DashboardTemperaturePreview,
    live: Boolean,
    filesState: FilesUiState,
    cleanupState: CleanupUiState,
    onOpenMonitoring: () -> Unit,
    onOpenTransfers: () -> Unit,
    onOpenCleanup: () -> Unit,
) {
    BoxWithConstraints(modifier = modifier) {
        val useHorizontalLayout = maxWidth >= WIDE_LAYOUT_MIN_WIDTH && maxWidth > maxHeight
        if (useHorizontalLayout) {
            val cardWidth =
                (maxWidth - DASHBOARD_CARD_GAP * (HORIZONTAL_CARD_COUNT - 1)) / HORIZONTAL_CARD_COUNT
            val cardHeight =
                (cardWidth / HORIZONTAL_CARD_ASPECT_RATIO).coerceAtMost(maxHeight)

            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().height(cardHeight),
                    horizontalArrangement = Arrangement.spacedBy(DASHBOARD_CARD_GAP),
                ) {
                    MonitoringSectionCard(
                        preview = preview,
                        live = live,
                        onClick = onOpenMonitoring,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                    TransfersSectionCard(
                        filesState = filesState,
                        onClick = onOpenTransfers,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                    CleanupSectionCard(
                        cleanupState = cleanupState,
                        onClick = onOpenCleanup,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(DASHBOARD_CARD_GAP),
            ) {
                MonitoringSectionCard(
                    preview = preview,
                    live = live,
                    onClick = onOpenMonitoring,
                    modifier = Modifier.fillMaxWidth().height(STACKED_CARD_HEIGHT),
                )
                TransfersSectionCard(
                    filesState = filesState,
                    onClick = onOpenTransfers,
                    modifier = Modifier.fillMaxWidth().height(STACKED_CARD_HEIGHT),
                )
                CleanupSectionCard(
                    cleanupState = cleanupState,
                    onClick = onOpenCleanup,
                    modifier = Modifier.fillMaxWidth().height(STACKED_CARD_HEIGHT),
                )
            }
        }
    }
}

private fun isDashboardLive(state: ControlPcUiState): Boolean =
    state.connection is TelemetryConnectionState.Connected &&
        state.sensorCount != null &&
        state.telemetryStatus?.availability == TelemetryServiceAvailabilityUi.Available

private data class DashboardConnectionChip(
    val label: String,
    val dotColor: Color,
)

private val DASHBOARD_HORIZONTAL_PADDING = 16.dp
private val DASHBOARD_VERTICAL_PADDING = 14.dp
private val DASHBOARD_SECTION_GAP = 16.dp
private val DASHBOARD_CARD_GAP = 12.dp
private val DASHBOARD_SNACKBAR_PADDING = 16.dp
private val WIDE_LAYOUT_MIN_WIDTH = 600.dp
private val STACKED_CARD_HEIGHT = 260.dp
private const val STATUS_CHIP_CORNER_PERCENT = 50
private const val HORIZONTAL_CARD_COUNT = 3
private const val HORIZONTAL_CARD_ASPECT_RATIO = 1.0f
