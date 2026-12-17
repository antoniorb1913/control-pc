package io.github.antoniorb1913.controlpc.monitoring

import io.github.antoniorb1913.controlpc.protocol.v1.SensorDescriptor
import io.github.antoniorb1913.controlpc.protocol.v1.SensorReading
import io.github.antoniorb1913.controlpc.protocol.v1.SensorState
import io.github.antoniorb1913.controlpc.telemetry.TelemetryData
import java.util.Locale

internal const val MONITORING_VOLUME_SENSOR_PREFIX = "monitoring-volume:"
internal const val MONITORING_VOLUME_HARDWARE_ID = "volumes"

internal fun TelemetryData.withMonitoringVolumeSensors(): TelemetryData {
    if (volumes.isEmpty()) {
        return this
    }
    val generatedSensors = mutableListOf<SensorDescriptor>()
    val generatedReadings = mutableMapOf<String, SensorReading>()
    volumes.forEach { volume ->
        val drive = volume.driveLetter.trim().uppercase(Locale.ROOT)
        val totalBytes = volume.totalBytes.toDouble()
        if (drive.isEmpty() || totalBytes <= 0.0) {
            return@forEach
        }
        val key = drive.removeSuffix(":")
        val total = totalBytes / BYTES_PER_GIBIBYTE
        val used = volume.usedBytes.toDouble() / BYTES_PER_GIBIBYTE
        val free = volume.freeBytes.toDouble() / BYTES_PER_GIBIBYTE
        val usedPercent = (volume.usedBytes.toDouble() * PERCENT_FULL / totalBytes).coerceIn(0.0, PERCENT_FULL)
        val values =
            mapOf(
                VolumeMetric.Free to free,
                VolumeMetric.Used to used,
                VolumeMetric.Total to total,
                VolumeMetric.UsedPercent to usedPercent,
                VolumeMetric.FreePercent to PERCENT_FULL - usedPercent,
            )
        values.forEach { (metric, value) ->
            val sensorId = "$MONITORING_VOLUME_SENSOR_PREFIX$key:${metric.suffix}"
            generatedSensors +=
                volumeSensor(
                    id = sensorId,
                    name = "$drive\\ ${metric.label}",
                    metric = metric,
                )
            generatedReadings[sensorId] =
                SensorReading
                    .newBuilder()
                    .setId(sensorId)
                    .setValue(value)
                    .setState(SensorState.SENSOR_STATE_OK)
                    .build()
        }
    }
    return copy(
        sensors = this.sensors + generatedSensors,
        readings = this.readings + generatedReadings,
    )
}

internal fun monitoringVolumeDefaultRange(
    sensorId: String,
    readings: Map<String, SensorReading>,
): MonitoringResolvedRange? {
    if (!sensorId.startsWith(MONITORING_VOLUME_SENSOR_PREFIX)) {
        return null
    }
    val metric = VolumeMetric.fromSuffix(sensorId.substringAfterLast(':'))
    return when (metric) {
        null -> null
        VolumeMetric.UsedPercent, VolumeMetric.FreePercent -> {
            MonitoringResolvedRange(0.0, PERCENT_FULL)
        }

        VolumeMetric.Free, VolumeMetric.Used, VolumeMetric.Total -> {
            val totalId = sensorId.substringBeforeLast(':') + ":" + VolumeMetric.Total.suffix
            val total = readings[totalId]?.finiteValue()
            total?.takeIf { it > 0.0 }?.let { MonitoringResolvedRange(0.0, it) }
        }
    }
}

private fun volumeSensor(
    id: String,
    name: String,
    metric: VolumeMetric,
): SensorDescriptor =
    SensorDescriptor
        .newBuilder()
        .setId(id)
        .setName(name)
        .setSensorType(metric.sensorType)
        .setHardwareId(MONITORING_VOLUME_HARDWARE_ID)
        .setHardwareName("Unidades")
        .setHardwareType("Storage")
        .setHardwareGroup("storage")
        .setUnit(metric.unit)
        .build()

private fun SensorReading.finiteValue(): Double? =
    if (state == SensorState.SENSOR_STATE_OK && hasValue() && value.isFinite()) value else null

private enum class VolumeMetric(
    val suffix: String,
    val label: String,
    val unit: String,
    val sensorType: String,
) {
    Free("free", "libre", "GB", "data"),
    Used("used", "usado", "GB", "data"),
    Total("total", "total", "GB", "data"),
    UsedPercent("used_percent", "usado %", "%", "load"),
    FreePercent("free_percent", "libre %", "%", "load"),
    ;

    companion object {
        fun fromSuffix(suffix: String): VolumeMetric? = entries.firstOrNull { it.suffix == suffix }
    }
}

private const val BYTES_PER_GIBIBYTE = 1024.0 * 1024.0 * 1024.0
private const val PERCENT_FULL = 100.0
