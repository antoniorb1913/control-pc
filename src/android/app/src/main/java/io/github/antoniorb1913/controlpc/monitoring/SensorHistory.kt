package io.github.antoniorb1913.controlpc.monitoring

import io.github.antoniorb1913.controlpc.protocol.v1.SensorReading
import io.github.antoniorb1913.controlpc.protocol.v1.SensorState

internal const val MONITORING_HISTORY_WINDOW_MILLIS = 60_000L
internal const val MONITORING_HISTORY_MAX_SAMPLES_PER_SENSOR = 360

internal data class SensorHistorySample(
    val timestampMillis: Long,
    val value: Double,
)

internal class SensorHistoryBuffer(
    private val windowMillis: Long = MONITORING_HISTORY_WINDOW_MILLIS,
    private val maxSamplesPerSensor: Int = MONITORING_HISTORY_MAX_SAMPLES_PER_SENSOR,
) {
    private val samplesBySensor = linkedMapOf<String, ArrayDeque<SensorHistorySample>>()

    init {
        require(windowMillis > 0L) { "La ventana del historial debe ser positiva." }
        require(maxSamplesPerSensor > 0) { "El número máximo de muestras debe ser positivo." }
    }

    fun record(
        readings: Map<String, SensorReading>,
        nowMillis: Long,
    ) {
        samplesBySensor.keys.retainAll(readings.keys)
        readings.forEach { (sensorId, reading) ->
            val samples = samplesBySensor.getOrPut(sensorId) { ArrayDeque() }
            if (reading.state == SensorState.SENSOR_STATE_OK && reading.hasValue() && reading.value.isFinite()) {
                samples.addLast(SensorHistorySample(timestampMillis = nowMillis, value = reading.value))
            }
            prune(samples, nowMillis)
        }
    }

    fun samples(sensorIds: Set<String>): Map<String, List<SensorHistorySample>> =
        sensorIds
            .mapNotNull { sensorId ->
                val samples = samplesBySensor[sensorId]?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                sensorId to samples.toList()
            }.toMap()

    fun clear() {
        samplesBySensor.clear()
    }

    private fun prune(
        samples: ArrayDeque<SensorHistorySample>,
        nowMillis: Long,
    ) {
        val cutoff = nowMillis - windowMillis
        while (samples.isNotEmpty() &&
            (samples.first().timestampMillis < cutoff || samples.size > maxSamplesPerSensor)
        ) {
            samples.removeFirst()
        }
    }
}
