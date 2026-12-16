package io.github.antoniorb1913.controlpc.telemetry

import io.github.antoniorb1913.controlpc.protocol.v1.Delta
import io.github.antoniorb1913.controlpc.protocol.v1.LogicalVolume
import io.github.antoniorb1913.controlpc.protocol.v1.SensorDescriptor
import io.github.antoniorb1913.controlpc.protocol.v1.SensorReading
import io.github.antoniorb1913.controlpc.protocol.v1.Snapshot
import io.github.antoniorb1913.controlpc.protocol.v1.TelemetryStatus

internal data class TelemetryData(
    val sensors: List<SensorDescriptor> = emptyList(),
    val readings: Map<String, SensorReading> = emptyMap(),
    val volumes: List<LogicalVolume> = emptyList(),
    val status: TelemetryStatus? = null,
)

internal class TelemetryAccumulator {
    private val sensors = linkedMapOf<String, SensorDescriptor>()
    private val readings = linkedMapOf<String, SensorReading>()
    private val volumes = linkedMapOf<String, LogicalVolume>()
    private var status: TelemetryStatus? = null

    fun applySnapshot(snapshot: Snapshot): TelemetryData {
        sensors.clear()
        readings.clear()
        volumes.clear()
        snapshot.sensorsList.forEach { sensors[it.id] = it }
        snapshot.readingsList.forEach { readings[it.id] = it }
        snapshot.volumesList.forEach { volumes[it.id] = it }
        status = if (snapshot.hasStatus()) snapshot.status else null
        return data()
    }

    fun applyDelta(delta: Delta): TelemetryData {
        delta.updatedSensorsList.forEach { sensors[it.id] = it }
        delta.readingsList.forEach { readings[it.id] = it }
        delta.removedSensorIdsList.forEach {
            sensors.remove(it)
            readings.remove(it)
        }
        delta.changedVolumesList.forEach { volumes[it.id] = it }
        delta.removedVolumeIdsList.forEach { volumes.remove(it) }
        if (delta.hasStatus()) {
            status = delta.status
        }
        return data()
    }

    fun applyStatus(value: TelemetryStatus): TelemetryData {
        status = value
        return data()
    }

    private fun data(): TelemetryData =
        TelemetryData(
            sensors = sensors.values.toList(),
            readings = readings.toMap(),
            volumes = volumes.values.toList(),
            status = status,
        )
}
