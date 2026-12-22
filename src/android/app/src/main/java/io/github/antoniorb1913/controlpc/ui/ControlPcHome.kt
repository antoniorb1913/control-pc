package io.github.antoniorb1913.controlpc.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.pairing.PairingRecord
import io.github.antoniorb1913.controlpc.telemetry.TelemetryConnectionState
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcColors

@Composable
internal fun ControlPcHome(
    state: ControlPcUiState,
    cameraPermissionDenied: Boolean,
    onDeviceNameChange: (String) -> Unit,
    onScanQr: () -> Unit,
    onRequestLocalNetwork: () -> Unit,
    onOpenSettings: () -> Unit,
    onUnpair: () -> Unit,
    onDismissMessage: () -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
) {
    var showUnpairDialog by rememberSaveable { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        InteriorBackdrop(
            accent = ControlPcColors.DashboardBlue,
            modifier = Modifier.matchParentSize(),
        )
        CompositionLocalProvider(LocalContentColor provides ControlPcColors.TextPrimary) {
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .safeDrawingPadding()
                        .imePadding()
                        .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (onBack != null) {
                    InteriorTextButton(
                        text = stringResource(R.string.back),
                        onClick = onBack,
                        accent = ControlPcColors.DashboardBlue,
                        compact = true,
                    )
                }
                AppHeader()
                PermissionNotices(
                    state = state,
                    cameraPermissionDenied = cameraPermissionDenied,
                    onRequestLocalNetwork = onRequestLocalNetwork,
                    onOpenSettings = onOpenSettings,
                )
                state.message?.let { message ->
                    NoticeCard(message = message, onDismiss = onDismissMessage)
                }

                if (!state.loaded) {
                    LoadingCard()
                } else {
                    HomeCards(
                        state = state,
                        onDeviceNameChange = onDeviceNameChange,
                        onScanQr = onScanQr,
                        onUnpairRequested = { showUnpairDialog = true },
                    )
                }
            }
        }
    }

    if (showUnpairDialog && state.pairing != null) {
        UnpairDialog(
            onDismiss = { showUnpairDialog = false },
            onConfirm = {
                showUnpairDialog = false
                onUnpair()
            },
        )
    }
}

@Composable
private fun HomeCards(
    state: ControlPcUiState,
    onDeviceNameChange: (String) -> Unit,
    onScanQr: () -> Unit,
    onUnpairRequested: () -> Unit,
) {
    val pairing = state.pairing

    if (pairing == null) {
        UnpairedCard(
            state = state,
            onDeviceNameChange = onDeviceNameChange,
            onScanQr = onScanQr,
        )
    } else {
        PairedCard(
            state = state,
            pairing = pairing,
            onUnpairRequested = onUnpairRequested,
        )
    }

    if (state.localNetworkPermissionGranted) {
        DiscoveryCard(state.discoveredPcs, state.discoveryFailed, pairing)
    }
}

@Composable
private fun UnpairDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    InteriorAlertDialog(
        accent = ControlPcColors.Error,
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.unpair_dialog_title)) },
        text = { Text(stringResource(R.string.unpair_dialog_text)) },
        confirmButton = {
            InteriorTextButton(
                text = stringResource(R.string.unpair_confirm),
                onClick = onConfirm,
                accent = ControlPcColors.Error,
                compact = true,
            )
        },
        dismissButton = {
            InteriorTextButton(
                text = stringResource(R.string.cancel),
                onClick = onDismiss,
                accent = ControlPcColors.TextSecondary,
                compact = true,
            )
        },
    )
}

@Composable
private fun UnpairedCard(
    state: ControlPcUiState,
    onDeviceNameChange: (String) -> Unit,
    onScanQr: () -> Unit,
) {
    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .interiorGlassPanel(
                    accent = ControlPcColors.DashboardBlue,
                    cornerRadius = HOME_CARD_CORNER_RADIUS,
                ),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = RoundedCornerShape(HOME_CARD_CORNER_RADIUS),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.pairing_card_title),
                style = MaterialTheme.typography.titleLarge,
            )
            Text(text = stringResource(R.string.pairing_card_explanation))
            OutlinedTextField(
                value = state.deviceName,
                onValueChange = onDeviceNameChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.device_name_label)) },
                singleLine = true,
                enabled = !state.pairingInProgress,
                shape = RoundedCornerShape(14.dp),
                colors = interiorTextFieldColors(ControlPcColors.DashboardBlue),
            )

            if (state.pairingInProgress) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = ControlPcColors.DashboardBlue,
                )
                Text(text = stringResource(R.string.pairing_in_progress))
            } else {
                InteriorPrimaryButton(
                    text = stringResource(R.string.scan_qr_button),
                    onClick = onScanQr,
                    accent = ControlPcColors.DashboardBlue,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = state.localNetworkPermissionGranted,
                )
            }
        }
    }
}

@Composable
private fun PairedCard(
    state: ControlPcUiState,
    pairing: PairingRecord,
    onUnpairRequested: () -> Unit,
) {
    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .interiorGlassPanel(
                    accent = ControlPcColors.DashboardBlue,
                    cornerRadius = HOME_CARD_CORNER_RADIUS,
                ),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = RoundedCornerShape(HOME_CARD_CORNER_RADIUS),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.paired_card_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = pairing.pcName,
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                text = stringResource(R.string.paired_mobile_format, pairing.deviceName),
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                text =
                    stringResource(
                        R.string.paired_permissions_format,
                        permissionSummary(pairing.permissions),
                    ),
                style = MaterialTheme.typography.bodySmall,
            )

            Spacer(modifier = Modifier.height(4.dp))
            ConnectionSection(state)
            Spacer(modifier = Modifier.height(4.dp))

            InteriorTextButton(
                text = stringResource(R.string.unpair_button),
                onClick = onUnpairRequested,
                accent = ControlPcColors.Error,
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.unpairInProgress,
            )

            if (state.unpairInProgress) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = ControlPcColors.DashboardBlue,
                )
            }
        }
    }
}

@Composable
private fun ConnectionSection(state: ControlPcUiState) {
    Text(
        text = stringResource(R.string.connection_title),
        style = MaterialTheme.typography.titleMedium,
    )
    Text(
        text = connectionSummary(state.connection),
        style = MaterialTheme.typography.bodyMedium,
    )

    if (state.connection !is TelemetryConnectionState.Connected) {
        return
    }

    val telemetryStatus = state.telemetryStatus

    if (telemetryStatus == null) {
        TelemetryNote(stringResource(R.string.connection_waiting_data))
        return
    }

    when (telemetryStatus.availability) {
        TelemetryServiceAvailabilityUi.Starting -> {
            TelemetryNote(stringResource(R.string.connection_telemetry_starting))
        }

        TelemetryServiceAvailabilityUi.Available -> {
            val sensorCount = state.sensorCount

            if (sensorCount == null) {
                TelemetryNote(stringResource(R.string.connection_waiting_data))
            } else {
                TelemetryNote(
                    pluralStringResource(R.plurals.sensor_count, sensorCount, sensorCount),
                )
            }
        }

        TelemetryServiceAvailabilityUi.Unavailable -> {
            val message =
                telemetryStatus.message.ifBlank {
                    stringResource(R.string.connection_telemetry_unavailable)
                }
            TelemetryNote(message)
        }
    }
}

@Composable
private fun TelemetryNote(message: String) {
    Text(
        text = message,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
internal fun connectionSummary(connection: TelemetryConnectionState): String =
    when (connection) {
        TelemetryConnectionState.Stopped -> stringResource(R.string.connection_stopped)
        TelemetryConnectionState.Connecting -> stringResource(R.string.connection_connecting)
        is TelemetryConnectionState.Connected -> stringResource(R.string.connection_connected)
        is TelemetryConnectionState.Reconnecting -> {
            stringResource(R.string.connection_reconnecting, connection.attempt)
        }

        TelemetryConnectionState.Unauthorized -> stringResource(R.string.connection_unauthorized)
        TelemetryConnectionState.Forbidden -> stringResource(R.string.connection_forbidden)
        TelemetryConnectionState.SecureConnectionFailed -> {
            stringResource(R.string.connection_tls_failed)
        }

        TelemetryConnectionState.IncompatibleProtocol -> {
            stringResource(R.string.connection_incompatible)
        }
    }

@Composable
private fun permissionSummary(permissions: Set<String>): String {
    val monitor = stringResource(R.string.permission_monitor)
    val files = stringResource(R.string.permission_files)
    val cleanup = stringResource(R.string.permission_cleanup)
    val known =
        listOfNotNull(
            monitor.takeIf { "monitor" in permissions },
            files.takeIf { "files" in permissions },
            cleanup.takeIf { "cleanup" in permissions },
        )
    val extras =
        permissions
            .filterNot { it == "monitor" || it == "files" || it == "cleanup" }
            .sorted()
    return (known + extras).joinToString(", ")
}

private val HOME_CARD_CORNER_RADIUS = 22.dp
