package io.github.antoniorb1913.controlpc.ui

import android.os.SystemClock
import io.github.antoniorb1913.controlpc.network.AgentTls
import io.github.antoniorb1913.controlpc.pairing.PairingRecord
import io.github.antoniorb1913.controlpc.protocol.v1.ServerMessage
import io.github.antoniorb1913.controlpc.protocol.v1.TelemetryAvailability
import io.github.antoniorb1913.controlpc.protocol.v1.TelemetryStatus
import io.github.antoniorb1913.controlpc.telemetry.TelemetryAccumulator
import io.github.antoniorb1913.controlpc.telemetry.TelemetryClient
import io.github.antoniorb1913.controlpc.telemetry.TelemetryConnectionState
import io.github.antoniorb1913.controlpc.telemetry.TelemetryData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

internal class TelemetryController(
    private val onUpdate: (TelemetrySnapshot) -> Unit,
    private val onSample: (TelemetryData) -> Unit = {},
) {
    private var client: TelemetryClient? = null
    private var scope: CoroutineScope? = null
    private var endpointKey: String? = null
    private var snapshot = TelemetrySnapshot()
    private var accumulator = TelemetryAccumulator()

    fun start(record: PairingRecord) {
        val key = endpointKey(record)

        if (scope != null && endpointKey == key) {
            return
        }

        stop(clearConnectionState = false)
        accumulator = TelemetryAccumulator()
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
            newClient.messages.collect { message ->
                onTelemetryMessage(message)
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
            accumulator = TelemetryAccumulator()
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
        update(snapshot.copy(connection = state))
    }

    private fun onTelemetryMessage(message: ServerMessage) {
        when (message.payloadCase) {
            ServerMessage.PayloadCase.SNAPSHOT -> {
                val data = accumulator.applySnapshot(message.snapshot)
                onSample(data)
                update(
                    snapshot.copy(
                        sensorCount = data.sensors.size,
                        telemetryStatus = data.status?.toUi(),
                        telemetryData = data,
                        lastTelemetryReceivedAtElapsedMillis = SystemClock.elapsedRealtime(),
                    ),
                )
            }

            ServerMessage.PayloadCase.DELTA -> {
                val data = accumulator.applyDelta(message.delta)
                onSample(data)
                update(
                    snapshot.copy(
                        sensorCount = data.sensors.size,
                        telemetryStatus = data.status?.toUi(),
                        telemetryData = data,
                        lastTelemetryReceivedAtElapsedMillis = SystemClock.elapsedRealtime(),
                    ),
                )
            }

            ServerMessage.PayloadCase.STATUS -> {
                val data = accumulator.applyStatus(message.status)
                update(
                    snapshot.copy(
                        telemetryStatus = data.status?.toUi(),
                        telemetryData = data,
                    ),
                )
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
        volumesAvailable = volumesAvailable,
        volumesMessage = volumesMessage,
    )
}
