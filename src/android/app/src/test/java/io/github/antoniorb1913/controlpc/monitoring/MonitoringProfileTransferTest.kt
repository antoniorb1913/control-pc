package io.github.antoniorb1913.controlpc.monitoring

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class MonitoringProfileTransferTest {
    @Test
    fun roundTripsAllProfilesIncludingChartsAndLayouts() {
        val profiles =
            listOf(
                profile(
                    id = "profile-1",
                    name = "Juegos",
                    charts =
                        listOf(
                            chart(
                                id = "chart-1",
                                sensorId = "cpu-temp",
                                type = MonitoringChartType.Circular,
                                title = "CPU",
                                rangeMin = 20.0,
                                rangeMax = 90.0,
                            ),
                        ),
                    manualLayout = true,
                ),
                profile(
                    id = "profile-2",
                    name = "Libre",
                    charts =
                        listOf(
                            chart(
                                id = "chart-2",
                                sensorId = "gpu-temp",
                                bounds = MonitoringChartBounds(0.1f, 0.2f, 0.5f, 0.4f),
                            ),
                        ),
                    freeLayout = true,
                ),
            )

        val encoded = MonitoringProfileTransferCodec.encode(profiles)
        val decoded = MonitoringProfileTransferCodec.decode(encoded)

        assertEquals(profiles, decoded)
    }

    @Test
    fun rejectsMalformedOrUnknownFormatFiles() {
        assertTransferError(MonitoringProfileTransferError.InvalidFile) {
            MonitoringProfileTransferCodec.decode("no es un archivo json")
        }
        assertTransferError(MonitoringProfileTransferError.InvalidFile) {
            MonitoringProfileTransferCodec.decode(
                transferJson(
                    format = "otro.formato",
                    profiles = listOf(profile(id = "profile-1", name = "General")),
                ),
            )
        }
    }

    @Test
    fun rejectsUnsupportedTransferVersion() {
        assertTransferError(MonitoringProfileTransferError.UnsupportedVersion) {
            MonitoringProfileTransferCodec.decode(
                transferJson(
                    version = MONITORING_PROFILE_TRANSFER_VERSION + 1,
                    profiles = listOf(profile(id = "profile-1", name = "General")),
                ),
            )
        }
    }

    @Test
    fun rejectsFilesWithInvalidProfiles() {
        assertTransferError(MonitoringProfileTransferError.InvalidFile) {
            MonitoringProfileTransferCodec.decode(transferJson(profiles = emptyList()))
        }
        assertTransferError(MonitoringProfileTransferError.InvalidFile) {
            MonitoringProfileTransferCodec.decode(
                transferJson(
                    profiles =
                        listOf(
                            profile(id = "profile-1", name = "General"),
                            profile(id = "profile-2", name = "general"),
                        ),
                ),
            )
        }
    }

    @Test
    fun mergesImportedProfilesWithNewIdsAndUniqueNames() {
        val current =
            MonitoringDocument(
                profiles = listOf(profile(id = "profile-1", name = "General")),
                selectedProfileId = "profile-1",
            )
        val imported =
            listOf(
                profile(
                    id = "imported-1",
                    name = "General",
                    charts = listOf(chart(id = "chart-1", sensorId = "cpu-temp")),
                ),
                profile(id = "imported-2", name = "Juegos"),
            )
        val ids = ArrayDeque(listOf("id-1", "id-2"))

        val merged =
            mergeImportedMonitoringProfiles(current, imported) {
                ids.removeFirst()
            }

        assertNotNull(merged)
        assertEquals(current.profiles, merged?.profiles?.take(1))
        assertEquals("profile-1", merged?.selectedProfileId)
        assertEquals(listOf("id-1", "id-2"), merged?.profiles?.drop(1)?.map { it.id })
        assertEquals(listOf("General (2)", "Juegos"), merged?.profiles?.drop(1)?.map { it.name })
        assertEquals(imported[0].charts, merged?.profiles?.get(1)?.charts)
    }

    @Test
    fun keepsCollisionNamesWithinLengthLimit() {
        val name = "X".repeat(MONITORING_MAX_PROFILE_NAME_LENGTH)
        val current =
            MonitoringDocument(
                profiles = listOf(profile(id = "profile-1", name = name)),
                selectedProfileId = "profile-1",
            )

        val merged =
            mergeImportedMonitoringProfiles(
                current,
                listOf(profile(id = "imported-1", name = name)),
                newId = { "id-1" },
            )
        val importedName =
            merged
                ?.profiles
                ?.get(1)
                ?.name
                .orEmpty()

        assertTrue(importedName.length <= MONITORING_MAX_PROFILE_NAME_LENGTH)
        assertTrue(importedName.endsWith(" (2)"))
        assertEquals(name, merged?.profiles?.first()?.name)
    }

    @Test
    fun rejectsMergeWhenProfileLimitWouldBeExceeded() {
        val current =
            MonitoringDocument(
                profiles =
                    (1..MONITORING_MAX_PROFILES - 1).map { index ->
                        profile(id = "profile-$index", name = "Perfil $index")
                    },
                selectedProfileId = "profile-1",
            )

        assertNull(
            mergeImportedMonitoringProfiles(
                current,
                listOf(
                    profile(id = "imported-1", name = "Uno"),
                    profile(id = "imported-2", name = "Dos"),
                ),
                newId = { "id-1" },
            ),
        )
    }

    private fun assertTransferError(
        expected: MonitoringProfileTransferError,
        block: () -> Unit,
    ) {
        val exception =
            assertThrows(MonitoringProfileTransferException::class.java) {
                block()
            }
        assertEquals(expected, exception.reason)
    }

    private fun transferJson(
        format: String = MONITORING_PROFILE_TRANSFER_FORMAT,
        version: Int = MONITORING_PROFILE_TRANSFER_VERSION,
        profiles: List<MonitoringProfile>,
    ): String =
        json.encodeToString(
            MonitoringProfileTransferFile(
                format = format,
                version = version,
                profiles = profiles,
            ),
        )

    private fun profile(
        id: String,
        name: String,
        charts: List<MonitoringChart> = emptyList(),
        manualLayout: Boolean = false,
        freeLayout: Boolean = false,
    ): MonitoringProfile =
        MonitoringProfile(
            id = id,
            name = name,
            charts = charts,
            manualLayout = manualLayout,
            freeLayout = freeLayout,
        )

    private fun chart(
        id: String,
        sensorId: String,
        type: MonitoringChartType = MonitoringChartType.Line,
        title: String? = null,
        rangeMin: Double? = null,
        rangeMax: Double? = null,
        bounds: MonitoringChartBounds? = null,
    ): MonitoringChart =
        MonitoringChart(
            id = id,
            sensorId = sensorId,
            type = type,
            title = title,
            rangeMin = rangeMin,
            rangeMax = rangeMax,
            bounds = bounds,
        )

    private companion object {
        val json =
            Json {
                encodeDefaults = true
                ignoreUnknownKeys = true
            }
    }
}
