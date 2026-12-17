package io.github.antoniorb1913.controlpc.ui

import io.github.antoniorb1913.controlpc.history.HistoryReportSensorInfo
import io.github.antoniorb1913.controlpc.monitoring.buildSensorTree
import io.github.antoniorb1913.controlpc.protocol.v1.SensorDescriptor

internal fun selectedHistoryReportDescriptors(
    sensors: List<SensorDescriptor>,
    selectedIds: Set<String>,
): List<SensorDescriptor> =
    buildSensorTree(sensors)
        .flatMap { group -> group.sensors }
        .filter { sensor -> sensor.id in selectedIds }

internal fun selectedHistoryReportSensors(
    sensors: List<SensorDescriptor>,
    selectedIds: Set<String>,
): List<HistoryReportSensorInfo> =
    selectedHistoryReportDescriptors(sensors, selectedIds).map { sensor ->
        sensor.toHistoryReportSensorInfo()
    }

private fun SensorDescriptor.toHistoryReportSensorInfo(): HistoryReportSensorInfo =
    HistoryReportSensorInfo(
        id = id,
        hardwareName = hardwareName.trim(),
        name = name.trim().ifEmpty { id },
        unit = unit.trim(),
    )
