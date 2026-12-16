package io.github.antoniorb1913.controlpc.dashboard

import io.github.antoniorb1913.controlpc.protocol.v1.LogicalVolume
import io.github.antoniorb1913.controlpc.protocol.v1.SensorDescriptor
import io.github.antoniorb1913.controlpc.protocol.v1.SensorReading
import io.github.antoniorb1913.controlpc.protocol.v1.SensorState
import io.github.antoniorb1913.controlpc.telemetry.TelemetryData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DashboardMapperTest {
    @Test
    fun selectsRepresentativeUsageAndTemperatureMetrics() {
        val data =
            TelemetryData(
                sensors =
                    listOf(
                        descriptor("cpu-core-1", "CPU Core #1", "cpu"),
                        descriptor("cpu-total", "CPU Total", "cpu"),
                        descriptor("cpu-core-max", "CPU Core Max", "cpu"),
                        descriptor("cpu-tctl", "Core (Tctl/Tdie)", "cpu", type = "temperature", unit = "°C"),
                        descriptor("cpu-ccd", "CCD1 (Tdie)", "cpu", type = "temperature", unit = "°C"),
                        descriptor("gpu-power", "GPU Power", "gpu_nvidia"),
                        descriptor("gpu-core", "GPU Core", "gpu_nvidia"),
                        descriptor("gpu-d3d", "D3D 3D", "gpu_nvidia"),
                        descriptor("gpu-temp", "GPU Core", "gpu_nvidia", type = "temperature", unit = "°C"),
                        descriptor("gpu-hotspot", "GPU Hot Spot", "gpu_nvidia", type = "temperature", unit = "°C"),
                    ),
                readings =
                    readings(
                        reading("cpu-core-1", 5.0),
                        reading("cpu-total", 12.0),
                        reading("cpu-core-max", 30.0),
                        reading("cpu-tctl", 47.0),
                        reading("cpu-ccd", 41.0),
                        reading("gpu-power", 34.0),
                        reading("gpu-core", 20.0),
                        reading("gpu-d3d", 1.0),
                        reading("gpu-temp", 52.0),
                        reading("gpu-hotspot", 64.0),
                    ),
            )

        val groups = DashboardMapper.map(data).groups
        val cpu = groups.single { it.id == "cpu" }
        val gpu = groups.single { it.id == "gpu_nvidia" }

        assertEquals(listOf(DashboardMetricKind.Usage, DashboardMetricKind.Temperature), cpu.metrics.map { it.kind })
        assertEquals("cpu-total", cpu.metrics.first().sensorId)
        assertEquals(12.0, cpu.metrics.first().value!!, 0.0)
        assertEquals("cpu-tctl", cpu.metrics.last().sensorId)
        assertEquals(47.0, cpu.metrics.last().value!!, 0.0)
        assertEquals("gpu-core", gpu.metrics.first().sensorId)
        assertEquals("gpu-hotspot", gpu.metrics.last().sensorId)
        assertEquals(DashboardMetricState.Ok, gpu.metrics.first().state)
    }

    @Test
    fun prefersPhysicalMemoryAndActiveNetwork() {
        val data =
            TelemetryData(
                sensors =
                    listOf(
                        descriptor(
                            "memory-virtual",
                            "Memory",
                            "memory",
                            hardwareName = "Virtual Memory",
                        ),
                        descriptor(
                            "memory-total",
                            "Memory",
                            "memory",
                            hardwareName = "Total Memory",
                        ),
                        descriptor("network-idle", "Network Utilization", "network"),
                        descriptor("network-active", "Network Utilization", "network"),
                    ),
                readings =
                    readings(
                        reading("memory-virtual", 70.0),
                        reading("memory-total", 40.0),
                        reading("network-idle", 0.0),
                        reading("network-active", 12.5),
                    ),
            )

        val groups = DashboardMapper.map(data).groups
        assertEquals(
            "memory-total",
            groups
                .single { it.id == "memory" }
                .metrics
                .single()
                .sensorId,
        )
        assertEquals(
            "network-active",
            groups
                .single { it.id == "network" }
                .metrics
                .single()
                .sensorId,
        )
    }

    @Test
    fun prefersFreshTemperatureReadingOverStaleHotterOne() {
        val data =
            TelemetryData(
                sensors =
                    listOf(
                        descriptor("socket-stale", "CPU Socket", "motherboard", type = "temperature", unit = "°C"),
                        descriptor("motherboard-fresh", "Chipset", "motherboard", type = "temperature", unit = "°C"),
                    ),
                readings =
                    readings(
                        reading("socket-stale", 80.0, SensorState.SENSOR_STATE_OBSOLETO),
                        reading("motherboard-fresh", 60.0),
                    ),
            )

        val group = DashboardMapper.map(data).groups.single()

        assertEquals(listOf("motherboard-fresh"), group.metrics.map { it.sensorId })
        assertEquals(60.0, group.metrics.single().value!!, 0.0)
        assertEquals(DashboardMetricState.Ok, group.metrics.single().state)
    }

    @Test
    fun mapsMissingReadingsAndSensorStatesWithoutInventingValues() {
        val data =
            TelemetryData(
                sensors =
                    listOf(
                        descriptor("network-load", "Network Utilization", "network"),
                        descriptor(
                            "storage-temp",
                            "Composite Temperature",
                            "storage",
                            type = "temperature",
                            unit = "",
                        ),
                        descriptor("other-load", "Other Load", "other"),
                    ),
                readings =
                    readings(
                        reading("storage-temp", null, SensorState.SENSOR_STATE_NO_DISPONIBLE),
                        reading("other-load", 55.0, SensorState.SENSOR_STATE_ERROR),
                    ),
            )

        val groups = DashboardMapper.map(data).groups
        val network = groups.single { it.id == "network" }.metrics.single()
        val storage = groups.single { it.id == "storage" }.metrics.single()
        val other = groups.single { it.id == "other" }.metrics.single()

        assertEquals(DashboardMetricState.SinDatos, network.state)
        assertNull(network.value)
        assertEquals("%", network.unit)
        assertEquals(DashboardMetricState.NoDisponible, storage.state)
        assertEquals("°C", storage.unit)
        assertEquals(DashboardMetricState.Error, other.state)
        assertEquals(55.0, other.value!!, 0.0)
        assertEquals("%", other.unit)
    }

    @Test
    fun mapsVolumesInDriveOrderAndAssociatesTemperature() {
        val temperature =
            descriptor(
                "disk-temperature",
                "Composite Temperature",
                "storage",
                type = "temperature",
                unit = "°C",
            )
        val data =
            TelemetryData(
                sensors = listOf(temperature),
                readings = readings(reading("disk-temperature", 45.0)),
                volumes =
                    listOf(
                        volume(
                            id = "volume:D:",
                            driveLetter = "D:",
                            label = "Datos",
                            usedPercent = 75.0,
                            temperatureSensorId = "",
                        ),
                        volume(
                            id = "volume:C:",
                            driveLetter = "C:",
                            label = "Sistema",
                            usedPercent = 33.3,
                            temperatureSensorId = "disk-temperature",
                        ),
                    ),
            )

        val volumes = DashboardMapper.map(data).volumes

        assertEquals(listOf("volume:C:", "volume:D:"), volumes.map { it.id })
        val system = volumes.first()
        assertEquals("C:", system.driveLetter)
        assertEquals(33.3f, system.usedPercent, 0.001f)
        assertEquals("disk-temperature", system.temperature?.sensorId)
        assertEquals(45.0, system.temperature?.value ?: 0.0, 0.0)
        assertEquals("°C", system.temperature?.unit)
        assertNull(volumes.last().temperature)
    }

    @Test
    fun volumeWithUnknownTemperatureSensorHasNoValue() {
        val data =
            TelemetryData(
                volumes =
                    listOf(
                        volume(
                            id = "volume:E:",
                            driveLetter = "E:",
                            label = "Extra",
                            usedPercent = 10.0,
                            temperatureSensorId = "missing-sensor",
                        ),
                    ),
            )

        val temperature =
            DashboardMapper
                .map(data)
                .volumes
                .single()
                .temperature

        assertEquals("missing-sensor", temperature?.sensorId)
        assertEquals(DashboardMetricState.SinDatos, temperature?.state)
        assertNull(temperature?.value)
    }

    private fun descriptor(
        id: String,
        name: String,
        group: String,
        type: String = "load",
        unit: String = "%",
        hardwareName: String = "Hardware $group",
    ): SensorDescriptor =
        SensorDescriptor
            .newBuilder()
            .setId(id)
            .setName(name)
            .setSensorType(type)
            .setHardwareGroup(group)
            .setHardwareName(hardwareName)
            .setUnit(unit)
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

    private fun readings(vararg values: SensorReading): Map<String, SensorReading> = values.associateBy { it.id }

    private fun volume(
        id: String,
        driveLetter: String,
        label: String,
        usedPercent: Double,
        temperatureSensorId: String,
    ): LogicalVolume =
        LogicalVolume
            .newBuilder()
            .setId(id)
            .setDriveLetter(driveLetter)
            .setLabel(label)
            .setFileSystem("NTFS")
            .setUsedBytes(100L)
            .setFreeBytes(200L)
            .setTotalBytes(300L)
            .setUsedPercent(usedPercent)
            .setTemperatureSensorId(temperatureSensorId)
            .build()
}
