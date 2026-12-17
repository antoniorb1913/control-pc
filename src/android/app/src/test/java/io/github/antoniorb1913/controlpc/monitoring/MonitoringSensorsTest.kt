package io.github.antoniorb1913.controlpc.monitoring

import io.github.antoniorb1913.controlpc.protocol.v1.SensorDescriptor
import org.junit.Assert.assertEquals
import org.junit.Test

class MonitoringSensorsTest {
    @Test
    fun groupsSensorsByHardwareAndSortsThemByName() {
        val tree =
            buildSensorTree(
                listOf(
                    sensor("cpu-temp", "Core (Tctl/Tdie)", hardwareId = "cpu", hardwareName = "CPU"),
                    sensor("gpu-temp", "GPU Core", hardwareId = "gpu", hardwareName = "GPU"),
                    sensor("cpu-load", "CPU Total", hardwareId = "cpu", hardwareName = "CPU"),
                    sensor(
                        "volumes-free",
                        "C:\\ libre",
                        hardwareId = MONITORING_VOLUME_HARDWARE_ID,
                        hardwareName = "Unidades",
                    ),
                ),
            )

        assertEquals(listOf("Unidades", "CPU", "GPU"), tree.map { it.title })
        assertEquals(
            listOf("Core (Tctl/Tdie)", "CPU Total"),
            tree.single { it.title == "CPU" }.sensors.map { it.name },
        )
    }

    @Test
    fun fallsBackToGroupOrUnknownWhenHardwareIdAndNameAreEmpty() {
        val byGroup =
            buildSensorTree(
                listOf(
                    sensor(
                        "disk-temp",
                        "Disco",
                        hardwareId = "",
                        hardwareName = "",
                        hardwareGroup = "disk",
                    ),
                ),
            )
        val unknown =
            buildSensorTree(
                listOf(sensor("orphan", "Huérfano", hardwareId = "", hardwareName = "", hardwareGroup = "")),
            )

        assertEquals("disk", byGroup.single().title)
        assertEquals("unknown", unknown.single().id)
    }

    private fun sensor(
        id: String,
        name: String,
        hardwareId: String,
        hardwareName: String,
        hardwareGroup: String = "cpu",
    ): SensorDescriptor =
        SensorDescriptor
            .newBuilder()
            .setId(id)
            .setName(name)
            .setHardwareId(hardwareId)
            .setHardwareName(hardwareName)
            .setHardwareGroup(hardwareGroup)
            .build()
}
