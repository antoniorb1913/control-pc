package io.github.antoniorb1913.controlpc.ui

import io.github.antoniorb1913.controlpc.alerts.AlertWatchError
import io.github.antoniorb1913.controlpc.dashboard.DashboardGroup
import io.github.antoniorb1913.controlpc.dashboard.DashboardVolume
import io.github.antoniorb1913.controlpc.discovery.DiscoveredPc
import io.github.antoniorb1913.controlpc.pairing.PairingRecord
import io.github.antoniorb1913.controlpc.telemetry.TelemetryConnectionState
import io.github.antoniorb1913.controlpc.telemetry.TelemetryData

internal enum class TelemetryServiceAvailabilityUi {
    Starting,
    Available,
    Unavailable,
}

internal data class TelemetryServiceStatusUi(
    val availability: TelemetryServiceAvailabilityUi,
    val message: String,
    val volumesAvailable: Boolean = true,
    val volumesMessage: String = "",
)

internal data class TelemetrySnapshot(
    val connection: TelemetryConnectionState = TelemetryConnectionState.Stopped,
    val sensorCount: Int? = null,
    val telemetryStatus: TelemetryServiceStatusUi? = null,
    val telemetryData: TelemetryData? = null,
    val lastTelemetryReceivedAtElapsedMillis: Long? = null,
)

internal data class ControlPcUiState(
    val loaded: Boolean = false,
    val pairing: PairingRecord? = null,
    val localNetworkPermissionGranted: Boolean = true,
    val deviceName: String = "",
    val pairingInProgress: Boolean = false,
    val unpairInProgress: Boolean = false,
    val message: String? = null,
    val notificationsEnabled: Boolean = false,
    val alertWatchEnabled: Boolean = false,
    val alertWatchError: AlertWatchError? = null,
    val batteryOptimizationIgnored: Boolean = false,
    val showSystemBars: Boolean = false,
    val keepScreenOn: Boolean = false,
    val discoveredPcs: List<DiscoveredPc> = emptyList(),
    val discoveryFailed: Boolean = false,
    val connection: TelemetryConnectionState = TelemetryConnectionState.Stopped,
    val sensorCount: Int? = null,
    val telemetryStatus: TelemetryServiceStatusUi? = null,
    val dashboardGroups: List<DashboardGroup> = emptyList(),
    val dashboardVolumes: List<DashboardVolume> = emptyList(),
    val telemetryData: TelemetryData? = null,
    val lastTelemetryReceivedAtElapsedMillis: Long? = null,
)
