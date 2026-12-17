package io.github.antoniorb1913.controlpc.monitoring

import io.github.antoniorb1913.controlpc.protocol.v1.SensorDescriptor
import java.util.Locale

internal data class SensorTreeGroup(
    val id: String,
    val title: String,
    val sensors: List<SensorDescriptor>,
)

internal fun buildSensorTree(sensors: List<SensorDescriptor>): List<SensorTreeGroup> {
    val grouped = linkedMapOf<String, MutableList<SensorDescriptor>>()
    sensors.forEach { sensor ->
        val key =
            sensor.hardwareId
                .trim()
                .ifEmpty { sensor.hardwareName.trim() }
                .ifEmpty { sensor.hardwareGroup.trim() }
                .ifEmpty { UNKNOWN_HARDWARE_ID }
        grouped.getOrPut(key) { mutableListOf() }.add(sensor)
    }

    return grouped
        .map { (hardwareId, groupSensors) ->
            val title =
                groupSensors
                    .firstNotNullOfOrNull { it.hardwareName.trim().takeIf(String::isNotEmpty) }
                    ?: hardwareId
            SensorTreeGroup(
                id = hardwareId,
                title = title,
                sensors =
                    groupSensors.sortedWith(
                        compareBy<SensorDescriptor> { it.name.lowercase(Locale.ROOT) }
                            .thenBy { it.id },
                    ),
            )
        }.sortedWith(
            compareBy<SensorTreeGroup> {
                if (it.id == MONITORING_VOLUME_HARDWARE_ID) 0 else 1
            }.thenBy { it.title.lowercase(Locale.ROOT) }
                .thenBy { it.id },
        )
}

private const val UNKNOWN_HARDWARE_ID = "unknown"
