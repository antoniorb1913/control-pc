package io.github.antoniorb1913.controlpc.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.dashboard.DashboardCard
import io.github.antoniorb1913.controlpc.dashboard.DashboardCardType
import io.github.antoniorb1913.controlpc.dashboard.DashboardGroup
import io.github.antoniorb1913.controlpc.dashboard.DashboardVolume
import io.github.antoniorb1913.controlpc.telemetry.TelemetryConnectionState

@Composable
internal fun DashboardScreen(
    state: ControlPcUiState,
    onOpenConnection: () -> Unit,
    onOpenCustomize: () -> Unit,
    onRequestLocalNetwork: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismissMessage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val live = isDashboardLive(state)
    val volumesLive = live && state.telemetryStatus?.volumesAvailable != false
    val groupsById = remember(state.dashboardGroups) { state.dashboardGroups.associateBy { it.id } }
    val volumesById = remember(state.dashboardVolumes) { state.dashboardVolumes.associateBy { it.id } }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(GRID_COLUMNS),
            modifier =
                Modifier
                    .fillMaxSize()
                    .safeDrawingPadding(),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            dashboardHeaderItems(
                state = state,
                onOpenConnection = onOpenConnection,
                onOpenCustomize = onOpenCustomize,
                onRequestLocalNetwork = onRequestLocalNetwork,
                onOpenSettings = onOpenSettings,
                onDismissMessage = onDismissMessage,
            )

            if (!state.dashboardLayoutLoaded) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    LoadingCard()
                }
            } else {
                dashboardBodyItems(
                    state = state,
                    live = live,
                    volumesLive = volumesLive,
                    groupsById = groupsById,
                    volumesById = volumesById,
                    onOpenCustomize = onOpenCustomize,
                )
            }
        }
    }
}

private fun LazyGridScope.dashboardHeaderItems(
    state: ControlPcUiState,
    onOpenConnection: () -> Unit,
    onOpenCustomize: () -> Unit,
    onRequestLocalNetwork: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismissMessage: () -> Unit,
) {
    item(span = { GridItemSpan(maxLineSpan) }) {
        DashboardHeader(
            customizeEnabled = state.dashboardLayoutLoaded,
            onCustomize = onOpenCustomize,
            onOpenConnection = onOpenConnection,
        )
    }

    if (!state.localNetworkPermissionGranted) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            PermissionCard(
                title = stringResource(R.string.local_network_title),
                message = stringResource(R.string.local_network_explanation),
                primaryLabel = stringResource(R.string.local_network_allow),
                onPrimary = onRequestLocalNetwork,
                onOpenSettings = onOpenSettings,
            )
        }
    }

    state.message?.let { message ->
        item(span = { GridItemSpan(maxLineSpan) }) {
            NoticeCard(message = message, onDismiss = onDismissMessage)
        }
    }
}

private fun LazyGridScope.dashboardBodyItems(
    state: ControlPcUiState,
    live: Boolean,
    volumesLive: Boolean,
    groupsById: Map<String, DashboardGroup>,
    volumesById: Map<String, DashboardVolume>,
    onOpenCustomize: () -> Unit,
) {
    item(span = { GridItemSpan(maxLineSpan) }) {
        DashboardStatusBanner(state)
    }

    val telemetryStatus = state.telemetryStatus
    if (live && telemetryStatus != null && !telemetryStatus.volumesAvailable) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            DashboardVolumesUnavailable(
                message =
                    telemetryStatus.volumesMessage.ifBlank {
                        stringResource(R.string.dashboard_volumes_unavailable)
                    },
            )
        }
    }

    if (state.dashboardLayout.cards.isEmpty()) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            DashboardEmptyState(
                waitingForData = state.sensorCount == null,
                onCustomize = onOpenCustomize,
            )
        }
    } else {
        items(
            items = state.dashboardLayout.cards,
            key = { it.stableKey },
            span = { card -> GridItemSpan(if (card.wide) maxLineSpan else 1) },
        ) { card ->
            DashboardGridCard(
                card = card,
                groupsById = groupsById,
                volumesById = volumesById,
                live = live,
                volumesLive = volumesLive,
            )
        }
    }
}

@Composable
private fun DashboardGridCard(
    card: DashboardCard,
    groupsById: Map<String, DashboardGroup>,
    volumesById: Map<String, DashboardVolume>,
    live: Boolean,
    volumesLive: Boolean,
) {
    when (card.type) {
        DashboardCardType.Group -> {
            DashboardGroupCard(
                group = groupsById[card.reference],
                reference = card.reference,
                wide = card.wide,
                live = live,
            )
        }

        DashboardCardType.Volume -> {
            DashboardVolumeCard(
                volume = volumesById[card.reference],
                reference = card.reference,
                wide = card.wide,
                live = volumesLive,
            )
        }
    }
}

@Composable
private fun DashboardHeader(
    customizeEnabled: Boolean,
    onCustomize: () -> Unit,
    onOpenConnection: () -> Unit,
) {
    Column {
        AppHeader()
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(
                onClick = onCustomize,
                enabled = customizeEnabled,
            ) {
                Text(stringResource(R.string.dashboard_customize_button))
            }
            TextButton(onClick = onOpenConnection) {
                Text(stringResource(R.string.dashboard_connection_button))
            }
        }
    }
}

@Composable
private fun DashboardStatusBanner(state: ControlPcUiState) {
    val connected = state.connection is TelemetryConnectionState.Connected
    val title = connectionSummary(state.connection)
    val detail = dashboardStatusDetail(state, connected)
    val tone = dashboardBannerTone(state)
    val dotColor =
        when (tone) {
            DashboardBannerTone.Live -> MaterialTheme.colorScheme.tertiary
            DashboardBannerTone.Waiting -> MaterialTheme.colorScheme.outline
            DashboardBannerTone.Error -> MaterialTheme.colorScheme.error
        }

    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier =
                    Modifier
                        .padding(top = 6.dp)
                        .size(10.dp)
                        .background(dotColor, CircleShape),
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    style =
                        if (connected) {
                            MaterialTheme.typography.titleMedium
                        } else {
                            MaterialTheme.typography.bodyMedium
                        },
                )
                if (detail != null) {
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun dashboardStatusDetail(
    state: ControlPcUiState,
    connected: Boolean,
): String? {
    val telemetryStatus = state.telemetryStatus
    return when {
        !connected -> null
        telemetryStatus == null -> stringResource(R.string.connection_waiting_data)
        telemetryStatus.availability == TelemetryServiceAvailabilityUi.Starting -> {
            stringResource(R.string.connection_telemetry_starting)
        }

        telemetryStatus.availability == TelemetryServiceAvailabilityUi.Unavailable -> {
            telemetryStatus.message.ifBlank {
                stringResource(R.string.connection_telemetry_unavailable)
            }
        }

        state.sensorCount == null -> stringResource(R.string.connection_waiting_data)
        else -> {
            val count = state.sensorCount
            pluralStringResource(R.plurals.sensor_count, count, count)
        }
    }
}

@Composable
private fun DashboardVolumesUnavailable(message: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
            ),
    ) {
        Text(
            text = message,
            modifier = Modifier.padding(16.dp),
            color = MaterialTheme.colorScheme.onErrorContainer,
        )
    }
}

@Composable
private fun DashboardEmptyState(
    waitingForData: Boolean,
    onCustomize: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (waitingForData) {
                Text(
                    text = stringResource(R.string.connection_waiting_data),
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else {
                Text(
                    text = stringResource(R.string.dashboard_empty_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = stringResource(R.string.dashboard_empty_message),
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedButton(onClick = onCustomize) {
                    Text(stringResource(R.string.dashboard_customize_button))
                }
            }
        }
    }
}

private enum class DashboardBannerTone {
    Live,
    Waiting,
    Error,
}

private fun isDashboardLive(state: ControlPcUiState): Boolean =
    state.connection is TelemetryConnectionState.Connected &&
        state.sensorCount != null &&
        state.telemetryStatus?.availability == TelemetryServiceAvailabilityUi.Available

private fun dashboardBannerTone(state: ControlPcUiState): DashboardBannerTone =
    when (state.connection) {
        is TelemetryConnectionState.Connected -> {
            when {
                state.telemetryStatus?.availability == TelemetryServiceAvailabilityUi.Unavailable -> {
                    DashboardBannerTone.Error
                }

                state.telemetryStatus?.availability == TelemetryServiceAvailabilityUi.Available &&
                    state.sensorCount != null -> {
                    DashboardBannerTone.Live
                }

                else -> DashboardBannerTone.Waiting
            }
        }

        is TelemetryConnectionState.Reconnecting,
        TelemetryConnectionState.Connecting,
        TelemetryConnectionState.Stopped,
        -> DashboardBannerTone.Waiting

        TelemetryConnectionState.Unauthorized,
        TelemetryConnectionState.Forbidden,
        TelemetryConnectionState.SecureConnectionFailed,
        TelemetryConnectionState.IncompatibleProtocol,
        -> DashboardBannerTone.Error
    }

private const val GRID_COLUMNS = 2
