package io.github.antoniorb1913.controlpc.dashboard

import io.github.antoniorb1913.controlpc.protocol.v1.LogicalVolume
import io.github.antoniorb1913.controlpc.protocol.v1.SensorDescriptor
import io.github.antoniorb1913.controlpc.protocol.v1.SensorReading
import io.github.antoniorb1913.controlpc.protocol.v1.SensorState
import io.github.antoniorb1913.controlpc.telemetry.TelemetryData
import java.util.Locale

internal object DashboardMapper {
    fun map(data: TelemetryData?): DashboardTelemetry {
        if (data == null) {
            return DashboardTelemetry()
        }

        return DashboardTelemetry(
            groups = mapGroups(data),
            volumes = mapVolumes(data),
        )
    }

    private fun mapGroups(data: TelemetryData): List<DashboardGroup> {
        val sensorsByGroup = linkedMapOf<String, MutableList<SensorDescriptor>>()

        data.sensors.forEach { sensor ->
            val groupId = sensor.hardwareGroup.trim()
            if (groupId.isNotEmpty()) {
                sensorsByGroup.getOrPut(groupId) { mutableListOf() }.add(sensor)
            }
        }

        return sensorsByGroup.map { (groupId, sensors) ->
            DashboardGroup(
                id = groupId,
                metrics =
                    listOfNotNull(
                        selectUsageMetric(groupId, sensors, data.readings),
                        selectTemperatureMetric(sensors, data.readings),
                    ),
            )
        }
    }

    private fun mapVolumes(data: TelemetryData): List<DashboardVolume> =
        data.volumes
            .sortedWith(
                compareBy<LogicalVolume> { it.driveLetter.lowercase(Locale.ROOT) }
                    .thenBy { it.id },
            ).map { volume -> volume.toDashboardVolume(data) }

    private fun selectUsageMetric(
        groupId: String,
        sensors: List<SensorDescriptor>,
        readings: Map<String, SensorReading>,
    ): DashboardMetric? {
        val candidates = sensors.filter { it.sensorType.equals(SENSOR_TYPE_LOAD, ignoreCase = true) }
        if (candidates.isEmpty()) {
            return null
        }

        val selected =
            candidates
                .sortedWith(
                    compareByDescending<SensorDescriptor> { loadPriority(groupId, it) }
                        .thenByDescending { readingQuality(readings[it.id]) }
                        .thenByDescending { readings[it.id].valueOrNull() ?: Double.NEGATIVE_INFINITY }
                        .thenBy { it.id },
                ).first()
        val reading = readings[selected.id]

        return DashboardMetric(
            sensorId = selected.id,
            kind = DashboardMetricKind.Usage,
            value = reading.valueOrNull(),
            unit = selected.unit.ifBlank { PERCENT_UNIT },
            state = reading.toMetricState(),
        )
    }

    private fun selectTemperatureMetric(
        sensors: List<SensorDescriptor>,
        readings: Map<String, SensorReading>,
    ): DashboardMetric? {
        val candidates = sensors.filter { it.sensorType.equals(SENSOR_TYPE_TEMPERATURE, ignoreCase = true) }
        if (candidates.isEmpty()) {
            return null
        }

        val withOkValue =
            candidates.filter { sensor ->
                val reading = readings[sensor.id]
                reading?.state == SensorState.SENSOR_STATE_OK && reading.hasValue()
            }
        val withValue = candidates.filter { readings[it.id]?.hasValue() == true }
        val pool =
            when {
                withOkValue.isNotEmpty() -> withOkValue
                withValue.isNotEmpty() -> withValue
                else -> candidates
            }
        val selected =
            pool
                .sortedWith(
                    compareByDescending<SensorDescriptor> {
                        readings[it.id].valueOrNull() ?: Double.NEGATIVE_INFINITY
                    }.thenBy { it.id },
                ).first()
        val reading = readings[selected.id]

        return DashboardMetric(
            sensorId = selected.id,
            kind = DashboardMetricKind.Temperature,
            value = reading.valueOrNull(),
            unit = selected.unit.ifBlank { CELSIUS_UNIT },
            state = reading.toMetricState(),
        )
    }

    private fun loadPriority(
        groupId: String,
        sensor: SensorDescriptor,
    ): Int {
        val name = sensor.name.lowercase(Locale.ROOT)
        val hardware = sensor.hardwareName.lowercase(Locale.ROOT)
        val group = groupId.lowercase(Locale.ROOT)
        val base =
            when {
                name.contains("total") -> 100
                name.contains("core max") -> 95
                group.startsWith("gpu") && name == "gpu core" -> 95
                name.contains("network utilization") -> 90
                name.contains("memory") -> 85
                else -> 10
            }
        val penalty =
            when {
                name.contains("power") -> 100
                name.contains("d3d") -> 100
                name.contains("core #") -> 80
                name.contains("virtual") || hardware.contains("virtual") -> 50
                else -> 0
            }
        return base - penalty
    }

    private fun readingQuality(reading: SensorReading?): Int =
        when {
            reading == null -> 0
            reading.state == SensorState.SENSOR_STATE_OK && reading.hasValue() -> 2
            reading.hasValue() -> 1
            else -> 0
        }

    private fun LogicalVolume.toDashboardVolume(data: TelemetryData): DashboardVolume {
        val sensorId = temperatureSensorId.trim()
        val temperature =
            if (sensorId.isEmpty()) {
                null
            } else {
                val descriptor = data.sensors.firstOrNull { it.id == sensorId }
                val reading = data.readings[sensorId]
                DashboardMetric(
                    sensorId = sensorId,
                    kind = DashboardMetricKind.Temperature,
                    value = reading.valueOrNull(),
                    unit = descriptor?.unit?.ifBlank { CELSIUS_UNIT } ?: CELSIUS_UNIT,
                    state = reading.toMetricState(),
                )
            }

        return DashboardVolume(
            id = id,
            driveLetter = driveLetter,
            label = label,
            fileSystem = fileSystem,
            usedBytes = usedBytes,
            freeBytes = freeBytes,
            totalBytes = totalBytes,
            usedPercent = usedPercent.toDashboardPercent(),
            temperature = temperature,
        )
    }

    private fun SensorReading?.valueOrNull(): Double? =
        if (this != null && hasValue()) {
            value
        } else {
            null
        }

    private fun SensorReading?.toMetricState(): DashboardMetricState =
        when {
            this == null -> DashboardMetricState.SinDatos
            state == SensorState.SENSOR_STATE_OK && hasValue() -> DashboardMetricState.Ok
            state == SensorState.SENSOR_STATE_OK -> DashboardMetricState.SinDatos
            state == SensorState.SENSOR_STATE_NO_DISPONIBLE -> DashboardMetricState.NoDisponible
            state == SensorState.SENSOR_STATE_OBSOLETO -> DashboardMetricState.Obsoleto
            state == SensorState.SENSOR_STATE_ERROR -> DashboardMetricState.Error
            else -> DashboardMetricState.SinDatos
        }

    private fun Double.toDashboardPercent(): Float =
        if (isFinite()) {
            toFloat().coerceIn(0f, PERCENT_LIMIT)
        } else {
            0f
        }

    private const val SENSOR_TYPE_LOAD = "load"
    private const val SENSOR_TYPE_TEMPERATURE = "temperature"
    private const val PERCENT_UNIT = "%"
    private const val CELSIUS_UNIT = "°C"
    private const val PERCENT_LIMIT = 100f
}
