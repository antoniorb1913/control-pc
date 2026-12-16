package io.github.antoniorb1913.controlpc.dashboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardLayoutTest {
    @Test
    fun defaultLayoutShowsCoreGroupsAndAllVolumes() {
        val groups =
            listOf(
                group("cpu"),
                group("gpu_nvidia"),
                group("memory"),
                group("motherboard"),
                group("network"),
                group("storage"),
            )
        val volumes =
            listOf(
                volume("volume:C:", "C:"),
                volume("volume:D:", "D:"),
            )

        val layout = defaultDashboardLayout(groups, volumes)

        assertEquals(
            listOf(
                DashboardCard(DashboardCardType.Group, "cpu"),
                DashboardCard(DashboardCardType.Group, "gpu_nvidia"),
                DashboardCard(DashboardCardType.Group, "memory"),
                DashboardCard(DashboardCardType.Volume, "volume:C:", wide = true),
                DashboardCard(DashboardCardType.Volume, "volume:D:", wide = true),
            ),
            layout.cards,
        )
    }

    @Test
    fun defaultLayoutFallsBackToAvailableGroupsWithoutPreferredOnes() {
        val groups =
            listOf(
                group("motherboard"),
                group("network"),
                group("storage", metrics = emptyList()),
            )

        val layout = defaultDashboardLayout(groups, volumes = emptyList())

        assertEquals(
            listOf("motherboard", "network"),
            layout.cards.map { it.reference },
        )
    }

    @Test
    fun explicitEmptyLayoutIsNotEmptyAgainWhenDataArrives() {
        val custom = DashboardLayout()

        val resolved =
            resolveDashboardLayout(
                custom = custom,
                groups = listOf(group("cpu")),
                volumes = listOf(volume("volume:C:", "C:")),
            )

        assertTrue(resolved.cards.isEmpty())
    }

    @Test
    fun layoutOperationsAddRemoveResizeAndMove() {
        val cpu = DashboardCard(DashboardCardType.Group, "cpu")
        val gpu = DashboardCard(DashboardCardType.Group, "gpu_nvidia")
        val volume = DashboardCard(DashboardCardType.Volume, "volume:C:", wide = true)

        var layout = DashboardLayout()
        layout = layout.add(cpu).add(gpu).add(volume)
        layout = layout.add(cpu)
        layout = layout.add(DashboardCard(DashboardCardType.Group, ""))

        assertEquals(listOf("cpu", "gpu_nvidia", "volume:C:"), layout.cards.map { it.reference })

        layout = layout.toggleSize(DashboardCardType.Group, "cpu")
        assertTrue(layout.cards.first().wide)

        layout = layout.move(DashboardCardType.Group, "cpu", delta = 1)
        assertEquals(listOf("gpu_nvidia", "cpu", "volume:C:"), layout.cards.map { it.reference })

        layout = layout.move(DashboardCardType.Volume, "volume:C:", delta = 1)
        assertEquals(listOf("gpu_nvidia", "cpu", "volume:C:"), layout.cards.map { it.reference })

        layout = layout.remove(DashboardCardType.Group, "gpu_nvidia")
        assertEquals(listOf("cpu", "volume:C:"), layout.cards.map { it.reference })
    }

    @Test
    fun codecRoundTripPreservesOrderAndSize() {
        val layout =
            DashboardLayout(
                listOf(
                    DashboardCard(DashboardCardType.Group, "cpu"),
                    DashboardCard(DashboardCardType.Volume, "volume:C:", wide = true),
                ),
            )

        val decoded = DashboardLayoutCodec.decode(DashboardLayoutCodec.encode(layout))

        assertEquals(layout, decoded)
    }

    @Test
    fun codecRejectsUnknownVersionAndCorruptContent() {
        assertThrows(IllegalArgumentException::class.java) {
            DashboardLayoutCodec.decode("""{"version":2,"cards":[]}""")
        }
        assertThrows(IllegalArgumentException::class.java) {
            DashboardLayoutCodec.decode("no es json")
        }
        assertThrows(IllegalArgumentException::class.java) {
            DashboardLayoutCodec.decode(
                """{"version":1,"cards":[{"type":"Group","reference":"cpu"},{"type":"Group","reference":"cpu"}]}""",
            )
        }
        val tooLong = "x".repeat(DASHBOARD_MAX_REFERENCE_LENGTH + 1)
        val invalid =
            DashboardLayout(
                listOf(DashboardCard(DashboardCardType.Group, tooLong)),
            )
        assertThrows(IllegalArgumentException::class.java) {
            DashboardLayoutCodec.decode(DashboardLayoutCodec.encode(invalid))
        }
    }

    private fun group(
        id: String,
        metrics: List<DashboardMetric> = listOf(metric()),
    ): DashboardGroup = DashboardGroup(id = id, metrics = metrics)

    private fun volume(
        id: String,
        driveLetter: String,
    ): DashboardVolume =
        DashboardVolume(
            id = id,
            driveLetter = driveLetter,
            label = "",
            fileSystem = "NTFS",
            usedBytes = 1,
            freeBytes = 2,
            totalBytes = 3,
            usedPercent = 33f,
            temperature = null,
        )

    private fun metric(): DashboardMetric =
        DashboardMetric(
            sensorId = "sensor",
            kind = DashboardMetricKind.Usage,
            value = 10.0,
            unit = "%",
            state = DashboardMetricState.Ok,
        )
}
