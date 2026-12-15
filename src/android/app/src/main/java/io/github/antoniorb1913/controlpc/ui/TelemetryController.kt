package io.github.antoniorb1913.controlpc.ui

import io.github.antoniorb1913.controlpc.network.AgentTls
import io.github.antoniorb1913.controlpc.pairing.PairingRecord
import io.github.antoniorb1913.controlpc.protocol.v1.ServerMessage
import io.github.antoniorb1913.controlpc.protocol.v1.TelemetryAvailability
import io.github.antoniorb1913.controlpc.protocol.v1.TelemetryStatus
import io.github.antoniorb1913.controlpc.telemetry.TelemetryClient
import io.github.antoniorb1913.controlpc.telemetry.TelemetryConnectionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

internal class TelemetryController(
    private val onUpdate: (TelemetrySnapshot) -> Unit,
) {
    private var client: TelemetryClient? = null
    private var scope: CoroutineScope? = null
    private var endpointKey: String? = null
    private var snapshot = TelemetrySnapshot()

    fun start(record: PairingRecord) {
        val key = endpointKey(record)

        if (scope != null && endpointKey == key) {
            return
        }

        stop(clearConnectionState = false)
        val newClient = createClient(record)

        if (newClient == null) {
            update(TelemetrySnapshot())
            return
        }

        val newScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        client = newClient
        scope = newScope
        endpointKey = key
        update(TelemetrySnapshot(connection = TelemetryConnectionState.Connecting))
        newClient.start(newScope)
        newScope.launch {
            newClient.connectionState.collect { state ->
                onConnectionStateChanged(state)
            }
        }
        newScope.launch {
            val sensorIds = mutableSetOf<String>()

            newClient.messages.collect { message ->
                onTelemetryMessage(message, sensorIds)
            }
        }
    }

    fun stop(clearConnectionState: Boolean) {
        val currentClient = client
        val currentScope = scope
        client = null
        scope = null
        endpointKey = null
        currentScope?.cancel()
        currentClient?.stop()

        if (clearConnectionState) {
            update(TelemetrySnapshot())
        }
    }

    private fun createClient(record: PairingRecord): TelemetryClient? =
        try {
            TelemetryClient(
                client = AgentTls.createWebSocketClient(record.fingerprint),
                host = record.host,
                port = record.port,
                token = record.token,
            )
        } catch (_: Exception) {
            null
        }

    private fun onConnectionStateChanged(state: TelemetryConnectionState) {
        if (state is TelemetryConnectionState.Connected) {
            update(snapshot.copy(connection = state))
        } else {
            update(TelemetrySnapshot(connection = state))
        }
    }

    private fun onTelemetryMessage(
        message: ServerMessage,
        sensorIds: MutableSet<String>,
    ) {
        when (message.payloadCase) {
            ServerMessage.PayloadCase.SNAPSHOT -> {
                val current = message.snapshot
                sensorIds.clear()
                current.sensorsList.mapTo(sensorIds) { it.id }
                update(
                    snapshot.copy(
                        sensorCount = sensorIds.size,
                        telemetryStatus = current.status.toUi(),
                    ),
                )
            }

            ServerMessage.PayloadCase.DELTA -> {
                val current = message.delta
                current.updatedSensorsList.mapTo(sensorIds) { it.id }
                sensorIds.removeAll(current.removedSensorIdsList)
                update(
                    snapshot.copy(
                        sensorCount = sensorIds.size,
                        telemetryStatus = current.status.toUi(),
                    ),
                )
            }

            ServerMessage.PayloadCase.STATUS -> {
                update(snapshot.copy(telemetryStatus = message.status.toUi()))
            }

            ServerMessage.PayloadCase.HELLO,
            ServerMessage.PayloadCase.SUBSCRIBED,
            ServerMessage.PayloadCase.ERROR,
            ServerMessage.PayloadCase.PAYLOAD_NOT_SET,
            null,
            -> Unit
        }
    }

    private fun update(snapshot: TelemetrySnapshot) {
        this.snapshot = snapshot
        onUpdate(snapshot)
    }

    private fun endpointKey(record: PairingRecord): String = "${record.host}:${record.port}:${record.fingerprint}"
}

private fun TelemetryStatus.toUi(): TelemetryServiceStatusUi {
    val availability =
        when (this.availability) {
            TelemetryAvailability.TELEMETRY_AVAILABILITY_AVAILABLE -> {
                TelemetryServiceAvailabilityUi.Available
            }

            TelemetryAvailability.TELEMETRY_AVAILABILITY_UNAVAILABLE -> {
                TelemetryServiceAvailabilityUi.Unavailable
            }

            else -> TelemetryServiceAvailabilityUi.Starting
        }

    return TelemetryServiceStatusUi(
        availability = availability,
        message = message,
    )
}
