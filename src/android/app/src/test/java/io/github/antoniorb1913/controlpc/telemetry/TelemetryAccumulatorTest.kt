package io.github.antoniorb1913.controlpc.telemetry

import io.github.antoniorb1913.controlpc.protocol.v1.Delta
import io.github.antoniorb1913.controlpc.protocol.v1.LogicalVolume
import io.github.antoniorb1913.controlpc.protocol.v1.SensorDescriptor
import io.github.antoniorb1913.controlpc.protocol.v1.SensorReading
import io.github.antoniorb1913.controlpc.protocol.v1.SensorState
import io.github.antoniorb1913.controlpc.protocol.v1.Snapshot
import io.github.antoniorb1913.controlpc.protocol.v1.TelemetryAvailability
import io.github.antoniorb1913.controlpc.protocol.v1.TelemetryStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class TelemetryAccumulatorTest {
    private val accumulator = TelemetryAccumulator()

    @Test
    fun snapshotReplacesPreviousContent() {
        accumulator.applySnapshot(
            Snapshot
                .newBuilder()
                .addSensors(descriptor("s1"))
                .addReadings(reading("s1", value = 4.0))
                .addVolumes(volume("volume:C:"))
                .setStatus(status(TelemetryAvailability.TELEMETRY_AVAILABILITY_AVAILABLE))
                .build(),
        )

        val data =
            accumulator.applySnapshot(
                Snapshot
                    .newBuilder()
                    .addSensors(descriptor("s2"))
                    .addVolumes(volume("volume:D:"))
                    .setStatus(status(TelemetryAvailability.TELEMETRY_AVAILABILITY_STARTING))
                    .build(),
            )

        assertEquals(listOf("s2"), data.sensors.map { it.id })
        assertEquals(emptyMap<String, SensorReading>(), data.readings)
        assertEquals(listOf("volume:D:"), data.volumes.map { it.id })
        assertEquals(TelemetryAvailability.TELEMETRY_AVAILABILITY_STARTING, data.status?.availability)
    }

    @Test
    fun deltaUpdatesCatalogReadingsAndVolumes() {
        accumulator.applySnapshot(
            Snapshot
                .newBuilder()
                .addSensors(descriptor("s1"))
                .addSensors(descriptor("s2"))
                .addReadings(reading("s1", value = 4.0))
                .addReadings(reading("s2", value = 8.0))
                .addVolumes(volume("volume:C:"))
                .setStatus(status(TelemetryAvailability.TELEMETRY_AVAILABILITY_AVAILABLE))
                .build(),
        )

        val data =
            accumulator.applyDelta(
                Delta
                    .newBuilder()
                    .addUpdatedSensors(descriptor("s3"))
                    .addReadings(reading("s1", value = 9.0))
                    .addRemovedSensorIds("s2")
                    .addChangedVolumes(volume("volume:D:"))
                    .addRemovedVolumeIds("volume:C:")
                    .setStatus(
                        status(
                            TelemetryAvailability.TELEMETRY_AVAILABILITY_UNAVAILABLE,
                            "Servicio de sensores no disponible.",
                        ),
                    ).build(),
            )

        assertEquals(listOf("s1", "s3"), data.sensors.map { it.id })
        assertEquals(setOf("s1"), data.readings.keys)
        assertEquals(9.0, data.readings.getValue("s1").value, 0.0)
        assertEquals(listOf("volume:D:"), data.volumes.map { it.id })
        assertEquals(TelemetryAvailability.TELEMETRY_AVAILABILITY_UNAVAILABLE, data.status?.availability)
    }

    @Test
    fun statusPreservesCurrentData() {
        accumulator.applySnapshot(
            Snapshot
                .newBuilder()
                .addSensors(descriptor("s1"))
                .addReadings(reading("s1", value = 12.0))
                .setStatus(status(TelemetryAvailability.TELEMETRY_AVAILABILITY_AVAILABLE))
                .build(),
        )

        val data =
            accumulator.applyStatus(
                status(
                    TelemetryAvailability.TELEMETRY_AVAILABILITY_UNAVAILABLE,
                    "Servicio de sensores no disponible.",
                ),
            )

        assertEquals(listOf("s1"), data.sensors.map { it.id })
        assertEquals(12.0, data.readings.getValue("s1").value, 0.0)
        assertEquals("Servicio de sensores no disponible.", data.status?.message)
    }

    @Test
    fun noDisponibleReadingHasNoValue() {
        val reading = reading("s1", value = null, state = SensorState.SENSOR_STATE_NO_DISPONIBLE)

        val data =
            accumulator.applySnapshot(
                Snapshot
                    .newBuilder()
                    .addSensors(descriptor("s1"))
                    .addReadings(reading)
                    .build(),
            )

        assertEquals(SensorState.SENSOR_STATE_NO_DISPONIBLE, data.readings.getValue("s1").state)
        assertFalse(data.readings.getValue("s1").hasValue())
        assertNull(data.status)
    }

    private fun descriptor(id: String): SensorDescriptor =
        SensorDescriptor
            .newBuilder()
            .setId(id)
            .setName("Sensor $id")
            .setSensorType("load")
            .setHardwareGroup("cpu")
            .setUnit("%")
            .build()

    private fun reading(
        id: String,
        value: Double?,
        state: SensorState = SensorState.SENSOR_STATE_OK,
    ): SensorReading =
        SensorReading
            .newBuilder()
            .setId(id)
            .setState(state)
            .apply {
                if (value != null) {
                    setValue(value)
                }
            }.build()

    private fun volume(id: String): LogicalVolume =
        LogicalVolume
            .newBuilder()
            .setId(id)
            .setDriveLetter(id.removePrefix("volume:"))
            .build()

    private fun status(
        availability: TelemetryAvailability,
        message: String = "",
    ): TelemetryStatus =
        TelemetryStatus
            .newBuilder()
            .setAvailability(availability)
            .setMessage(message)
            .build()
}
