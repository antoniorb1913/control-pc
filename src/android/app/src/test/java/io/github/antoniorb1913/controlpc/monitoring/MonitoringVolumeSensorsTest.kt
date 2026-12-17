package io.github.antoniorb1913.controlpc.monitoring

import io.github.antoniorb1913.controlpc.protocol.v1.LogicalVolume
import io.github.antoniorb1913.controlpc.telemetry.TelemetryData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MonitoringVolumeSensorsTest {
    @Test
    fun buildsVolumeSensorsWithTheDriveValues() {
        val enriched =
            TelemetryData(volumes = listOf(cDrive())).withMonitoringVolumeSensors()

        assertEquals(5, enriched.sensors.size)
        assertEquals(5, enriched.readings.size)
        val free = enriched.sensors.single { it.id == "monitoring-volume:C:free" }
        assertEquals("C:\\ libre", free.name)
        assertEquals("GB", free.unit)
        assertEquals("Unidades", free.hardwareName)
        assertEquals(389.0, enriched.readings.getValue("monitoring-volume:C:free").value, 0.0001)
        assertEquals(539.0, enriched.readings.getValue("monitoring-volume:C:used").value, 0.0001)
        assertEquals(928.0, enriched.readings.getValue("monitoring-volume:C:total").value, 0.0001)
        assertEquals(
            539.0 / 928.0 * 100.0,
            enriched.readings.getValue("monitoring-volume:C:used_percent").value,
            0.0001,
        )
        assertTrue(enriched.readings.getValue("monitoring-volume:C:free_percent").value > 0.0)
    }

    @Test
    fun volumeSensorsUseCapacityAsTheDefaultRange() {
        val enriched =
            TelemetryData(volumes = listOf(cDrive())).withMonitoringVolumeSensors()

        assertEquals(
            MonitoringResolvedRange(0.0, 928.0),
            monitoringVolumeDefaultRange("monitoring-volume:C:free", enriched.readings),
        )
        assertEquals(
            MonitoringResolvedRange(0.0, 100.0),
            monitoringVolumeDefaultRange("monitoring-volume:C:used_percent", enriched.readings),
        )
        assertNull(monitoringVolumeDefaultRange("cpu-temp", enriched.readings))
    }

    private fun cDrive(): LogicalVolume =
        LogicalVolume
            .newBuilder()
            .setId("volume:C")
            .setDriveLetter("C:")
            .setLabel("Windows")
            .setFileSystem("NTFS")
            .setUsedBytes(539L * GIB)
            .setFreeBytes(389L * GIB)
            .setTotalBytes(928L * GIB)
            .build()

    private companion object {
        const val GIB = 1024L * 1024L * 1024L
    }
}
