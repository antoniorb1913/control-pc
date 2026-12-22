package io.github.antoniorb1913.controlpc.monitoring

import io.github.antoniorb1913.controlpc.protocol.v1.SensorReading
import io.github.antoniorb1913.controlpc.protocol.v1.SensorState
import io.github.antoniorb1913.controlpc.telemetry.TelemetryData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MonitoringControllerTest {
    @Test
    fun createsDefaultProfileWhenNothingIsStored() =
        runTest {
            val store = FakeMonitoringStore()
            val controller = controller(this, store)

            controller.load()
            advanceUntilIdle()

            val state = controller.state.value
            assertTrue(state.loaded)
            assertEquals(1, state.profiles.size)
            assertEquals(MONITORING_DEFAULT_PROFILE_NAME, state.profiles.single().name)
            assertEquals(state.profiles.single().id, state.selectedProfileId)
            assertEquals(state.profiles, store.saved?.profiles)
        }

    @Test
    fun showsLoadErrorAndCreatesDefaultProfileWhenLoadingFails() =
        runTest {
            var loadErrors = 0
            val store = FakeMonitoringStore(loadError = IllegalStateException("corrupto"))
            val controller = controller(this, store, onLoadError = { loadErrors++ })

            controller.load()
            advanceUntilIdle()

            assertEquals(1, loadErrors)
            assertEquals(1, controller.state.value.profiles.size)
            assertEquals(
                MONITORING_DEFAULT_PROFILE_NAME,
                controller.state.value.profiles
                    .single()
                    .name,
            )
        }

    @Test
    fun remembersSelectedProfileAcrossReload() =
        runTest {
            val firstProfile = MonitoringProfile(id = "profile-1", name = "General")
            val secondProfile = MonitoringProfile(id = "profile-2", name = "Juegos")
            val document =
                MonitoringDocument(
                    profiles = listOf(firstProfile, secondProfile),
                    selectedProfileId = secondProfile.id,
                )
            val store = FakeMonitoringStore(initial = document)
            val controller = controller(this, store)
            controller.load()
            advanceUntilIdle()

            assertEquals(secondProfile.id, controller.state.value.selectedProfileId)
            assertTrue(controller.handle(MonitoringAction.SelectProfile(firstProfile.id)))
            advanceUntilIdle()
            assertEquals(firstProfile.id, store.saved?.selectedProfileId)

            val reloaded = controller(this, FakeMonitoringStore(initial = store.saved))
            reloaded.load()
            advanceUntilIdle()
            assertEquals(firstProfile.id, reloaded.state.value.selectedProfileId)
        }

    @Test
    fun addsSelectsAndDeletesProfiles() =
        runTest {
            val store = FakeMonitoringStore()
            val controller = controller(this, store)
            controller.load()
            advanceUntilIdle()
            val firstId = controller.state.value.selectedProfileId!!

            assertTrue(controller.handle(MonitoringAction.AddProfile("Juegos")))
            val addedId = controller.state.value.selectedProfileId!!
            assertEquals(
                "Juegos",
                controller.state.value.profiles
                    .last()
                    .name,
            )
            assertTrue(controller.handle(MonitoringAction.SelectProfile(firstId)))
            assertTrue(controller.handle(MonitoringAction.DeleteProfile))
            advanceUntilIdle()

            assertEquals(
                listOf("Juegos"),
                controller.state.value.profiles
                    .map { it.name },
            )
            assertEquals(addedId, controller.state.value.selectedProfileId)
            assertFalse(controller.handle(MonitoringAction.DeleteProfile))
            assertEquals(1, controller.state.value.profiles.size)
            assertEquals(controller.state.value.profiles, store.saved?.profiles)
        }

    @Test
    fun addsUpdatesAndRemovesCharts() =
        runTest {
            val store = FakeMonitoringStore()
            val controller = controller(this, store)
            controller.load()
            advanceUntilIdle()

            assertTrue(controller.handle(MonitoringAction.AddChart("cpu-temp")))
            val chart =
                controller.state.value.profiles
                    .single()
                    .charts
                    .single()
            assertEquals(MonitoringChartType.Line, chart.type)

            val updated = chart.copy(type = MonitoringChartType.Circular, colorArgb = 0xFF112233L)
            assertTrue(controller.handle(MonitoringAction.UpdateChart(updated)))
            assertEquals(
                updated,
                controller.state.value.profiles
                    .single()
                    .charts
                    .single(),
            )

            assertTrue(controller.handle(MonitoringAction.RemoveChart(chart.id)))
            assertTrue(
                controller.state.value.profiles
                    .single()
                    .charts
                    .isEmpty(),
            )
            advanceUntilIdle()
            assertTrue(
                store.saved
                    ?.profiles
                    ?.single()
                    ?.charts
                    ?.isEmpty() == true,
            )
        }

    @Test
    fun usesRequestedChartIdAndRejectsDuplicates() =
        runTest {
            val store = FakeMonitoringStore()
            val controller = controller(this, store)
            controller.load()
            advanceUntilIdle()

            assertTrue(
                controller.handle(
                    MonitoringAction.AddChart(
                        sensorId = "cpu-temp",
                        chartId = "requested-chart",
                    ),
                ),
            )
            assertEquals(
                "requested-chart",
                controller.state.value.profiles
                    .single()
                    .charts
                    .single()
                    .id,
            )
            assertFalse(
                controller.handle(
                    MonitoringAction.AddChart(
                        sensorId = "gpu-temp",
                        chartId = "requested-chart",
                    ),
                ),
            )
            assertEquals(
                1,
                controller.state.value.profiles
                    .single()
                    .charts.size,
            )
        }

    @Test
    fun addingAChartKeepsItsInitialCapacityRange() =
        runTest {
            val store = FakeMonitoringStore()
            val controller = controller(this, store)
            controller.load()
            advanceUntilIdle()

            assertTrue(
                controller.handle(
                    MonitoringAction.AddChart(
                        sensorId = "monitoring-volume:C:free",
                        rangeMin = 0.0,
                        rangeMax = 928.0,
                    ),
                ),
            )
            val chart =
                controller.state.value.profiles
                    .single()
                    .charts
                    .single()
            assertEquals(0.0, chart.rangeMin)
            assertEquals(928.0, chart.rangeMax)
            assertFalse(
                controller.handle(
                    MonitoringAction.AddChart(
                        sensorId = "monitoring-volume:C:used",
                        rangeMin = 1.0,
                        rangeMax = 1.0,
                    ),
                ),
            )
            assertEquals(
                1,
                controller.state.value.profiles
                    .single()
                    .charts.size,
            )
        }

    @Test
    fun movingOrResizingAChartMarksTheLayoutAsManual() =
        runTest {
            val store = FakeMonitoringStore()
            val controller = controller(this, store)
            controller.load()
            advanceUntilIdle()
            controller.handle(MonitoringAction.AddChart("cpu-temp"))
            controller.handle(MonitoringAction.AddChart("gpu-temp"))
            val firstChart =
                controller.state.value.profiles
                    .single()
                    .charts
                    .first()
            val secondChart =
                controller.state.value.profiles
                    .single()
                    .charts
                    .last()
            assertFalse(
                controller.state.value.profiles
                    .single()
                    .manualLayout,
            )

            assertTrue(controller.handle(MonitoringAction.MoveChart(firstChart.id, 1)))
            assertEquals(
                listOf("gpu-temp", "cpu-temp"),
                controller.state.value.profiles
                    .single()
                    .charts
                    .map { it.sensorId },
            )
            assertTrue(
                controller.state.value.profiles
                    .single()
                    .manualLayout,
            )

            assertTrue(controller.handle(MonitoringAction.ResizeChart(secondChart.id, 4, 8)))
            val resized =
                controller.state.value.profiles
                    .single()
                    .charts
                    .first { it.id == secondChart.id }
            assertEquals(4, resized.widthUnits)
            assertEquals(8, resized.heightUnits)
        }

    @Test
    fun renamesProfilesAndRejectsInvalidOrDuplicateNames() =
        runTest {
            val document =
                MonitoringDocument(
                    profiles =
                        listOf(
                            MonitoringProfile(id = "profile-1", name = "General"),
                            MonitoringProfile(id = "profile-2", name = "Juegos"),
                        ),
                    selectedProfileId = "profile-1",
                )
            val store = FakeMonitoringStore(initial = document)
            val controller = controller(this, store)
            controller.load()
            advanceUntilIdle()

            assertTrue(controller.handle(MonitoringAction.RenameProfile("profile-1", "Uso diario")))
            assertEquals(
                listOf("Uso diario", "Juegos"),
                controller.state.value.profiles
                    .map { it.name },
            )
            assertEquals("profile-1", controller.state.value.selectedProfileId)
            assertFalse(controller.handle(MonitoringAction.RenameProfile("profile-1", "juegos")))
            assertFalse(controller.handle(MonitoringAction.RenameProfile("profile-1", " ")))
            assertFalse(controller.handle(MonitoringAction.RenameProfile("missing", "Otro")))
            assertTrue(controller.handle(MonitoringAction.RenameProfile("profile-2", "JUEGOS")))
            assertEquals(
                "JUEGOS",
                controller.state.value.profiles
                    .last()
                    .name,
            )
            advanceUntilIdle()
            assertEquals(controller.state.value.profiles, store.saved?.profiles)
        }

    @Test
    fun convertsToFreeLayoutAndRejectsIncompleteBounds() =
        runTest {
            val store = FakeMonitoringStore()
            val controller = controller(this, store)
            controller.load()
            advanceUntilIdle()
            controller.handle(MonitoringAction.AddChart("cpu-temp"))
            controller.handle(MonitoringAction.AddChart("gpu-temp"))
            val charts =
                controller.state.value.profiles
                    .single()
                    .charts
            val first = charts.first()
            val second = charts.last()
            val firstBounds = MonitoringChartBounds(0f, 0f, 0.4f, 0.4f)
            val secondBounds = MonitoringChartBounds(0.5f, 0f, 0.4f, 0.4f)

            assertFalse(
                controller.handle(
                    MonitoringAction.ConvertToFreeLayout(mapOf(first.id to firstBounds)),
                ),
            )
            assertTrue(
                controller.handle(
                    MonitoringAction.ConvertToFreeLayout(
                        mapOf(
                            first.id to firstBounds,
                            second.id to secondBounds,
                        ),
                    ),
                ),
            )

            val freeProfile =
                controller.state.value.profiles
                    .single()
            assertTrue(freeProfile.freeLayout)
            assertEquals(firstBounds, freeProfile.charts.first().bounds)
            assertEquals(secondBounds, freeProfile.charts.last().bounds)
        }

    @Test
    fun updatesChartBoundsIndependentlyAndAddsChartsInFreeMode() =
        runTest {
            val first =
                MonitoringChart(
                    id = "chart-1",
                    sensorId = "cpu-temp",
                    bounds = MonitoringChartBounds(0f, 0f, 0.4f, 0.4f),
                )
            val second =
                MonitoringChart(
                    id = "chart-2",
                    sensorId = "gpu-temp",
                    bounds = MonitoringChartBounds(0.5f, 0f, 0.4f, 0.4f),
                )
            val document =
                MonitoringDocument(
                    profiles =
                        listOf(
                            MonitoringProfile(
                                id = "profile-1",
                                name = "General",
                                charts = listOf(first, second),
                                freeLayout = true,
                            ),
                        ),
                    selectedProfileId = "profile-1",
                )
            val controller = controller(this, FakeMonitoringStore(initial = document))
            controller.load()
            advanceUntilIdle()

            val changedBounds = MonitoringChartBounds(0.3f, 0.3f, 0.25f, 0.3f)
            assertTrue(controller.handle(MonitoringAction.UpdateChartBounds(second.id, changedBounds)))
            assertEquals(
                changedBounds,
                controller.state.value.profiles
                    .single()
                    .charts
                    .last()
                    .bounds,
            )
            assertEquals(
                first.bounds,
                controller.state.value.profiles
                    .single()
                    .charts
                    .first()
                    .bounds,
            )
            assertFalse(controller.handle(MonitoringAction.ResizeChart(first.id, 2, 2)))
            assertFalse(
                controller.handle(
                    MonitoringAction.UpdateChartBounds(
                        second.id,
                        MonitoringChartBounds(-0.1f, 0f, 0.2f, 0.2f),
                    ),
                ),
            )
        }

    @Test
    fun addsChartInFreeModeWithAVisibleDefaultBounds() =
        runTest {
            val existing =
                MonitoringChart(
                    id = "chart-1",
                    sensorId = "cpu-temp",
                    bounds = MonitoringChartBounds(0f, 0f, 1f, 1f),
                )
            val document =
                MonitoringDocument(
                    profiles =
                        listOf(
                            MonitoringProfile(
                                id = "profile-1",
                                name = "General",
                                charts = listOf(existing),
                                freeLayout = true,
                            ),
                        ),
                    selectedProfileId = "profile-1",
                )
            val controller = controller(this, FakeMonitoringStore(initial = document))
            controller.load()
            advanceUntilIdle()

            assertTrue(controller.handle(MonitoringAction.AddChart("cpu-temp")))
            val added =
                controller.state.value.profiles
                    .single()
                    .charts
                    .last()
            val bounds = requireNotNull(added.bounds)
            assertTrue(isValidMonitoringChartBounds(bounds))
            assertEquals(0.25f, bounds.width, 0.001f)
            assertEquals(0.5f, bounds.height, 0.001f)
        }

    @Test
    fun recordsHistoryForAChartAddedAfterTheSample() =
        runTest {
            val store = FakeMonitoringStore()
            val controller = controller(this, store)
            controller.load()
            advanceUntilIdle()
            val data =
                TelemetryData(
                    readings =
                        mapOf(
                            "cpu-temp" to
                                SensorReading
                                    .newBuilder()
                                    .setId("cpu-temp")
                                    .setState(SensorState.SENSOR_STATE_OK)
                                    .setValue(48.0)
                                    .build(),
                        ),
                )

            controller.recordSample(data, nowMillis = 1_000L)
            controller.handle(MonitoringAction.AddChart("cpu-temp"))

            assertEquals(
                listOf(48.0),
                controller.state.value.history
                    .getValue("cpu-temp")
                    .map { it.value },
            )
        }

    @Test
    fun importsProfilesWithNewIdsAndUniqueNames() =
        runTest {
            val existing = MonitoringProfile(id = "profile-1", name = "General")
            val imported =
                listOf(
                    MonitoringProfile(
                        id = "imported-1",
                        name = "General",
                        charts = listOf(MonitoringChart(id = "chart-1", sensorId = "cpu-temp")),
                    ),
                    MonitoringProfile(id = "imported-2", name = "Juegos"),
                )
            val store =
                FakeMonitoringStore(
                    initial =
                        MonitoringDocument(
                            profiles = listOf(existing),
                            selectedProfileId = existing.id,
                        ),
                )
            val controller = controller(this, store)
            controller.load()
            advanceUntilIdle()

            val result = controller.importProfiles(imported)
            advanceUntilIdle()

            assertTrue(result is MonitoringProfileImportResult.Imported)
            assertEquals(2, (result as MonitoringProfileImportResult.Imported).count)
            val state = controller.state.value
            assertEquals(3, state.profiles.size)
            assertEquals(existing, state.profiles.first())
            assertEquals(listOf("id-1", "id-2"), state.profiles.drop(1).map { it.id })
            assertEquals(listOf("General (2)", "Juegos"), state.profiles.drop(1).map { it.name })
            assertEquals(imported.first().charts, state.profiles[1].charts)
            assertEquals(existing.id, state.selectedProfileId)
            assertEquals(state.profiles, store.saved?.profiles)
        }

    @Test
    fun rejectsImportWhenTheProfileLimitWouldBeExceeded() =
        runTest {
            val profiles =
                (1..MONITORING_MAX_PROFILES - 1).map { index ->
                    MonitoringProfile(id = "profile-$index", name = "Perfil $index")
                }
            val store =
                FakeMonitoringStore(
                    initial =
                        MonitoringDocument(
                            profiles = profiles,
                            selectedProfileId = profiles.first().id,
                        ),
                )
            val controller = controller(this, store)
            controller.load()
            advanceUntilIdle()

            val result =
                controller.importProfiles(
                    listOf(
                        MonitoringProfile(id = "imported-1", name = "Uno"),
                        MonitoringProfile(id = "imported-2", name = "Dos"),
                    ),
                )
            advanceUntilIdle()

            assertEquals(MonitoringProfileImportResult.LimitReached, result)
            assertEquals(MONITORING_MAX_PROFILES - 1, controller.state.value.profiles.size)
            assertNull(store.saved)
        }

    private fun controller(
        scope: CoroutineScope,
        store: MonitoringStore,
        onLoadError: () -> Unit = {},
    ): MonitoringController {
        var nextId = 0
        return MonitoringController(
            store = store,
            scope = scope,
            onLoadError = onLoadError,
            newId = { "id-${++nextId}" },
        )
    }

    private class FakeMonitoringStore(
        private val initial: MonitoringDocument? = null,
        private val loadError: Exception? = null,
    ) : MonitoringStore {
        var saved: MonitoringDocument? = null

        override suspend fun load(): MonitoringDocument? {
            loadError?.let { throw it }
            return initial ?: saved
        }

        override suspend fun save(document: MonitoringDocument) {
            saved = document
        }
    }
}
