package io.github.antoniorb1913.controlpc.history

import io.github.antoniorb1913.controlpc.monitoring.MonitoringChart
import io.github.antoniorb1913.controlpc.monitoring.MonitoringProfile
import io.github.antoniorb1913.controlpc.pairing.PairingRecord
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryControllerTest {
    @Test
    fun showsCachedDataWhileRefreshingAndThenFreshData() =
        runTest {
            val cached = series("cpu-temp", fetchedAtMillis = 1L)
            val fresh = series("cpu-temp", fetchedAtMillis = 2L)
            val gate = CompletableDeferred<Unit>()
            val repository =
                FakeHistoryRepository().apply {
                    this.cached = mapOf("cpu-temp" to cached)
                    refreshResult = HistoryRefreshResult(mapOf("cpu-temp" to fresh), cacheSaved = true)
                    refreshGate = gate
                }
            val controller = HistoryController(repository, this)

            controller.open(profile("cpu-temp"), MONITOR_RECORD)
            runCurrent()

            val loadingState = controller.state.value
            assertTrue(loadingState.loaded)
            assertTrue(loadingState.loading)
            assertTrue(loadingState.usingCache)
            assertEquals(cached, loadingState.series["cpu-temp"])
            assertEquals("profile-1", loadingState.profileId)

            gate.complete(Unit)
            advanceUntilIdle()

            val finalState = controller.state.value
            assertFalse(finalState.loading)
            assertFalse(finalState.usingCache)
            assertEquals(fresh, finalState.series["cpu-temp"])
            assertEquals(listOf(HistoryRange.OneHour), repository.ranges)
            assertEquals(listOf(listOf("cpu-temp")), repository.requestedSensors)
        }

    @Test
    fun fallsBackToCachedDataWhenRefreshFails() =
        runTest {
            val cached = series("cpu-temp")
            val repository =
                FakeHistoryRepository().apply {
                    this.cached = mapOf("cpu-temp" to cached)
                    refreshFailure = HistoryApiException(HistoryFailureKind.Network)
                }
            val controller = HistoryController(repository, this)

            controller.open(profile("cpu-temp"), MONITOR_RECORD)
            advanceUntilIdle()

            val state = controller.state.value
            assertFalse(state.loading)
            assertEquals(HistoryFailureKind.Network, state.failure)
            assertEquals(cached, state.series["cpu-temp"])
            assertTrue(state.usingCache)
            assertTrue(state.hasData)
        }

    @Test
    fun missingMonitorPermissionSkipsNetworkRequest() =
        runTest {
            val cached = series("cpu-temp")
            val repository =
                FakeHistoryRepository().apply {
                    this.cached = mapOf("cpu-temp" to cached)
                }
            val controller = HistoryController(repository, this)

            controller.open(profile("cpu-temp"), MONITOR_RECORD.copy(permissions = setOf("files")))
            advanceUntilIdle()

            val state = controller.state.value
            assertEquals(HistoryFailureKind.Forbidden, state.failure)
            assertEquals(cached, state.series["cpu-temp"])
            assertTrue(state.usingCache)
            assertTrue(repository.ranges.isEmpty())
        }

    @Test
    fun reportsCacheSaveFailureWithoutDiscardingFreshData() =
        runTest {
            val fresh = series("cpu-temp")
            val repository =
                FakeHistoryRepository().apply {
                    refreshResult = HistoryRefreshResult(mapOf("cpu-temp" to fresh), cacheSaved = false)
                }
            val controller = HistoryController(repository, this)

            controller.open(profile("cpu-temp"), MONITOR_RECORD)
            advanceUntilIdle()

            val state = controller.state.value
            assertEquals(fresh, state.series["cpu-temp"])
            assertTrue(state.cacheWarning)
            assertFalse(state.usingCache)
            assertEquals(null, state.failure)
        }

    @Test
    fun selectingAnotherRangeStartsANewRequest() =
        runTest {
            val repository =
                FakeHistoryRepository().apply {
                    refreshResult = HistoryRefreshResult(mapOf("cpu-temp" to series("cpu-temp")), cacheSaved = true)
                }
            val controller = HistoryController(repository, this)

            controller.open(profile("cpu-temp"), MONITOR_RECORD)
            advanceUntilIdle()
            controller.selectRange(HistoryRange.SixHours)
            advanceUntilIdle()

            assertEquals(listOf(HistoryRange.OneHour, HistoryRange.SixHours), repository.ranges)
            assertEquals(HistoryRange.SixHours, controller.state.value.range)
        }

    @Test
    fun emptyProfileDoesNotRequestHistory() =
        runTest {
            val repository = FakeHistoryRepository()
            val controller = HistoryController(repository, this)

            controller.open(MonitoringProfile(id = "profile-1", name = "General"), MONITOR_RECORD)
            advanceUntilIdle()

            val state = controller.state.value
            assertTrue(state.loaded)
            assertFalse(state.loading)
            assertFalse(state.hasData)
            assertTrue(repository.ranges.isEmpty())
        }

    private fun profile(vararg sensorIds: String): MonitoringProfile =
        MonitoringProfile(
            id = "profile-1",
            name = "General",
            charts =
                sensorIds.mapIndexed { index, sensorId ->
                    MonitoringChart(id = "chart-$index", sensorId = sensorId)
                },
        )

    private fun series(
        sensorId: String,
        fetchedAtMillis: Long = 3_000L,
    ): HistorySeries =
        HistorySeries(
            sensorId = sensorId,
            fromUtcMillis = 1_000L,
            toUtcMillis = 2_000L,
            resolutionSeconds = 60,
            fetchedAtMillis = fetchedAtMillis,
            points =
                listOf(
                    HistoryPoint(
                        startUtcMillis = 1_000L,
                        minimum = 10.0,
                        maximum = 20.0,
                        average = 15.0,
                        sampleCount = 2,
                    ),
                ),
        )

    private class FakeHistoryRepository : HistoryRepository {
        var cached: Map<String, HistorySeries> = emptyMap()
        var refreshResult = HistoryRefreshResult(series = emptyMap(), cacheSaved = true)
        var refreshFailure: Throwable? = null
        var refreshGate: CompletableDeferred<Unit>? = null
        val ranges = mutableListOf<HistoryRange>()
        val requestedSensors = mutableListOf<List<String>>()

        override suspend fun cached(
            range: HistoryRange,
            sensorIds: List<String>,
        ): Map<String, HistorySeries> = cached

        override suspend fun refresh(
            record: PairingRecord,
            range: HistoryRange,
            sensorIds: List<String>,
        ): HistoryRefreshResult {
            ranges.add(range)
            requestedSensors.add(sensorIds)
            refreshGate?.await()
            refreshFailure?.let { failure -> throw failure }
            return refreshResult
        }

        override suspend fun clear() = Unit
    }

    private companion object {
        val MONITOR_RECORD =
            PairingRecord(
                host = "127.0.0.1",
                port = 54_444,
                fingerprint = "a".repeat(64),
                pcName = "PC",
                deviceId = "C".repeat(22),
                deviceName = "Móvil",
                token = "D".repeat(43),
                permissions = setOf("monitor"),
            )
    }
}
