package io.github.antoniorb1913.controlpc.ui

import android.os.SystemClock
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.dashboard.DashboardFreshness
import io.github.antoniorb1913.controlpc.dashboard.DashboardHealth
import io.github.antoniorb1913.controlpc.dashboard.DashboardSummary
import io.github.antoniorb1913.controlpc.dashboard.dashboardFreshness
import io.github.antoniorb1913.controlpc.dashboard.dashboardHealth
import io.github.antoniorb1913.controlpc.dashboard.dashboardSummary
import io.github.antoniorb1913.controlpc.telemetry.TelemetryConnectionState
import kotlinx.coroutines.delay

@Composable
internal fun DashboardScreen(
    state: ControlPcUiState,
    onOpenMonitoring: () -> Unit,
    onOpenTransfers: () -> Unit,
    onOpenCleanup: () -> Unit,
    onOpenSettings: () -> Unit,
    onRequestLocalNetwork: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onDismissMessage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val live = isDashboardLive(state)
    val freshness = rememberDashboardFreshness(state)
    val summary =
        remember(state.dashboardGroups, state.dashboardVolumes) {
            dashboardSummary(state.dashboardGroups, state.dashboardVolumes)
        }
    val health = remember(live, freshness.isFresh, summary) { dashboardHealth(live, freshness.isFresh, summary) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        onDismissMessage()
    }

    Box(modifier = modifier.fillMaxSize()) {
        DashboardPanelBackdrop(Modifier.matchParentSize())
        BoxWithConstraints(
            modifier =
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical))
                    .padding(horizontal = DASHBOARD_HORIZONTAL_PADDING)
                    .padding(top = DASHBOARD_TOP_PADDING, bottom = DASHBOARD_BOTTOM_PADDING),
        ) {
            val wide = maxWidth >= WIDE_LAYOUT_MIN_WIDTH && maxWidth > maxHeight
            if (wide) {
                DashboardWideLayout(
                    state = state,
                    summary = summary,
                    health = health,
                    freshness = freshness,
                    live = live,
                    onOpenMonitoring = onOpenMonitoring,
                    onOpenTransfers = onOpenTransfers,
                    onOpenCleanup = onOpenCleanup,
                    onOpenSettings = onOpenSettings,
                    onRequestLocalNetwork = onRequestLocalNetwork,
                    onOpenAppSettings = onOpenAppSettings,
                )
            } else {
                DashboardStackedLayout(
                    state = state,
                    summary = summary,
                    health = health,
                    freshness = freshness,
                    live = live,
                    onOpenMonitoring = onOpenMonitoring,
                    onOpenTransfers = onOpenTransfers,
                    onOpenCleanup = onOpenCleanup,
                    onOpenSettings = onOpenSettings,
                    onRequestLocalNetwork = onRequestLocalNetwork,
                    onOpenAppSettings = onOpenAppSettings,
                )
            }
        }
        DashboardSnackbar(hostState = snackbarHostState)
    }
}

@Composable
private fun BoxScope.DashboardSnackbar(hostState: SnackbarHostState) {
    SnackbarHost(
        hostState = hostState,
        modifier =
            Modifier
                .align(Alignment.BottomCenter)
                .safeDrawingPadding()
                .padding(DASHBOARD_SNACKBAR_PADDING),
    )
}

@Composable
private fun DashboardWideLayout(
    state: ControlPcUiState,
    summary: DashboardSummary,
    health: DashboardHealth,
    freshness: DashboardFreshness,
    live: Boolean,
    onOpenMonitoring: () -> Unit,
    onOpenTransfers: () -> Unit,
    onOpenCleanup: () -> Unit,
    onOpenSettings: () -> Unit,
    onRequestLocalNetwork: () -> Unit,
    onOpenAppSettings: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        DashboardTopBar(
            state = state,
            live = live,
            isFresh = freshness.isFresh,
            onOpenSettings = onOpenSettings,
        )
        Spacer(modifier = Modifier.height(HEADER_SECTION_GAP))
        if (state.localNetworkPermissionGranted) {
            DashboardSummaryCard(
                summary = summary,
                health = health,
                freshness = freshness,
                live = live,
                wide = true,
            )
            Spacer(modifier = Modifier.height(CARDS_SECTION_GAP))
            DashboardCards(
                wide = true,
                onOpenMonitoring = onOpenMonitoring,
                onOpenTransfers = onOpenTransfers,
                onOpenCleanup = onOpenCleanup,
                modifier = Modifier.fillMaxWidth().weight(1f).padding(bottom = CARDS_BOTTOM_MARGIN),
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
}

@Composable
private fun DashboardStackedLayout(
    state: ControlPcUiState,
    summary: DashboardSummary,
    health: DashboardHealth,
    freshness: DashboardFreshness,
    live: Boolean,
    onOpenMonitoring: () -> Unit,
    onOpenTransfers: () -> Unit,
    onOpenCleanup: () -> Unit,
    onOpenSettings: () -> Unit,
    onRequestLocalNetwork: () -> Unit,
    onOpenAppSettings: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
    ) {
        DashboardTopBar(
            state = state,
            live = live,
            isFresh = freshness.isFresh,
            onOpenSettings = onOpenSettings,
        )
        Spacer(modifier = Modifier.height(HEADER_SECTION_GAP))
        if (state.localNetworkPermissionGranted) {
            DashboardSummaryCard(
                summary = summary,
                health = health,
                freshness = freshness,
                live = live,
                wide = false,
            )
            Spacer(modifier = Modifier.height(CARDS_SECTION_GAP))
            DashboardCards(
                wide = false,
                onOpenMonitoring = onOpenMonitoring,
                onOpenTransfers = onOpenTransfers,
                onOpenCleanup = onOpenCleanup,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            DashboardPermissionPanel(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                        .padding(top = PERMISSION_PANEL_TOP_PADDING),
                onRequestLocalNetwork = onRequestLocalNetwork,
                onOpenAppSettings = onOpenAppSettings,
            )
        }
    }
}

@Composable
private fun DashboardPermissionPanel(
    modifier: Modifier = Modifier,
    onRequestLocalNetwork: () -> Unit,
    onOpenAppSettings: () -> Unit,
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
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

private fun isDashboardLive(state: ControlPcUiState): Boolean =
    state.connection is TelemetryConnectionState.Connected &&
        state.sensorCount != null &&
        state.telemetryStatus?.availability == TelemetryServiceAvailabilityUi.Available

@Composable
private fun rememberDashboardFreshness(state: ControlPcUiState): DashboardFreshness {
    val freshnessEnabled = state.lastTelemetryReceivedAtElapsedMillis != null
    val nowElapsed by
        produceState(
            initialValue = SystemClock.elapsedRealtime(),
            key1 = freshnessEnabled,
        ) {
            if (!freshnessEnabled) {
                return@produceState
            }
            while (true) {
                value = SystemClock.elapsedRealtime()
                delay(FRESHNESS_TICK_MILLIS)
            }
        }
    return remember(state.lastTelemetryReceivedAtElapsedMillis, nowElapsed) {
        dashboardFreshness(state.lastTelemetryReceivedAtElapsedMillis, nowElapsed)
    }
}

private val DASHBOARD_HORIZONTAL_PADDING = 16.dp
private val DASHBOARD_TOP_PADDING = 16.dp
private val DASHBOARD_BOTTOM_PADDING = 0.dp
private val HEADER_SECTION_GAP = 16.67.dp
private val CARDS_SECTION_GAP = 16.dp
private val CARDS_BOTTOM_MARGIN = 8.dp
private val DASHBOARD_SNACKBAR_PADDING = 16.dp
private val PERMISSION_PANEL_TOP_PADDING = 24.dp
private val WIDE_LAYOUT_MIN_WIDTH = 600.dp
private const val FRESHNESS_TICK_MILLIS = 1_000L
