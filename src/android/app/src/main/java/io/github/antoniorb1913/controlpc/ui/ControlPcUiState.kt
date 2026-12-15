package io.github.antoniorb1913.controlpc.ui

import io.github.antoniorb1913.controlpc.discovery.DiscoveredPc
import io.github.antoniorb1913.controlpc.pairing.PairingRecord
import io.github.antoniorb1913.controlpc.telemetry.TelemetryConnectionState

internal enum class TelemetryServiceAvailabilityUi {
    Starting,
    Available,
    Unavailable,
}

internal data class TelemetryServiceStatusUi(
    val availability: TelemetryServiceAvailabilityUi,
    val message: String,
)

internal data class TelemetrySnapshot(
    val connection: TelemetryConnectionState = TelemetryConnectionState.Stopped,
    val sensorCount: Int? = null,
    val telemetryStatus: TelemetryServiceStatusUi? = null,
)

internal data class ControlPcUiState(
    val loaded: Boolean = false,
    val pairing: PairingRecord? = null,
    val localNetworkPermissionGranted: Boolean = true,
    val deviceName: String = "",
    val pairingInProgress: Boolean = false,
    val unpairInProgress: Boolean = false,
    val message: String? = null,
    val discoveredPcs: List<DiscoveredPc> = emptyList(),
    val discoveryFailed: Boolean = false,
    val connection: TelemetryConnectionState = TelemetryConnectionState.Stopped,
    val sensorCount: Int? = null,
    val telemetryStatus: TelemetryServiceStatusUi? = null,
)
