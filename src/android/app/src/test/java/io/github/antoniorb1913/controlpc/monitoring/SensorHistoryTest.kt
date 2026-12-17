package io.github.antoniorb1913.controlpc.monitoring

import io.github.antoniorb1913.controlpc.protocol.v1.SensorReading
import io.github.antoniorb1913.controlpc.protocol.v1.SensorState
import org.junit.Assert.assertEquals
import org.junit.Test

class SensorHistoryTest {
    @Test
    fun recordsOnlyAvailableValuesAndIgnoresUnavailableReadings() {
        val history = SensorHistoryBuffer()

        history.record(
            readings =
                mapOf(
                    "cpu" to reading("cpu", 42.5),
                    "gpu" to reading("gpu", 61.0, state = SensorState.SENSOR_STATE_NO_DISPONIBLE),
                    "memory" to reading("memory", null),
                ),
            nowMillis = 1_000L,
        )

        val samples = history.samples(setOf("cpu", "gpu", "memory"))
        assertEquals(listOf(42.5), samples.getValue("cpu").map { it.value })
        assertEquals(null, samples["gpu"])
        assertEquals(null, samples["memory"])
    }

    @Test
    fun dropsSamplesOlderThanSixtySeconds() {
        val history = SensorHistoryBuffer()
        history.record(mapOf("cpu" to reading("cpu", 40.0)), nowMillis = 1_000L)
        history.record(mapOf("cpu" to reading("cpu", 41.0)), nowMillis = 30_000L)
        history.record(mapOf("cpu" to reading("cpu", 42.0)), nowMillis = 61_001L)

        val samples = history.samples(setOf("cpu")).getValue("cpu")

        assertEquals(listOf(41.0, 42.0), samples.map { it.value })
        assertEquals(listOf(30_000L, 61_001L), samples.map { it.timestampMillis })
    }

    @Test
    fun limitsTheSamplesPerSensor() {
        val history =
            SensorHistoryBuffer(
                windowMillis = 600_000L,
                maxSamplesPerSensor = 3,
            )

        repeat(5) { index ->
            history.record(
                mapOf("cpu" to reading("cpu", index.toDouble())),
                nowMillis = index * 1_000L,
            )
        }

        assertEquals(listOf(2.0, 3.0, 4.0), history.samples(setOf("cpu")).getValue("cpu").map { it.value })
    }

    @Test
    fun forgetsRemovedSensorsAndCanBeCleared() {
        val history = SensorHistoryBuffer()
        history.record(mapOf("cpu" to reading("cpu", 42.0)), nowMillis = 1_000L)
        history.record(emptyMap(), nowMillis = 2_000L)

        assertEquals(emptyMap<String, List<SensorHistorySample>>(), history.samples(setOf("cpu")))

        history.record(mapOf("cpu" to reading("cpu", 43.0)), nowMillis = 3_000L)
        history.clear()
        assertEquals(emptyMap<String, List<SensorHistorySample>>(), history.samples(setOf("cpu")))
    }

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
}
