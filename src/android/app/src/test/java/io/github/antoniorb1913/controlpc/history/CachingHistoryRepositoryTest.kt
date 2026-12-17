package io.github.antoniorb1913.controlpc.history

import io.github.antoniorb1913.controlpc.pairing.PairingRecord
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class CachingHistoryRepositoryTest {
    @Test
    fun refreshSplitsSeriesIntoBatchesUsesAlignedWindowAndCaches() =
        runBlocking {
            val now = Instant.parse("2026-12-17T14:30:45Z").toEpochMilli()
            val expectedTo = now - (now % (HistoryRange.SevenDays.resolutionSeconds * 1_000L))
            val expectedFrom = expectedTo - HistoryRange.SevenDays.durationMillis
            val api = FakeHistoryApi()
            val cache = FakeHistoryCache()
            val repository =
                CachingHistoryRepository(
                    apiFactory = { api },
                    cache = cache,
                    nowMillis = { now },
                )
            val sensorIds = (0 until 17).map { index -> "sensor-$index" }

            val result = repository.refresh(RECORD, HistoryRange.SevenDays, sensorIds)

            assertEquals(listOf(16, 1), api.queries.map { query -> query.sensorIds.size })
            assertTrue(api.queries.all { query -> query.fromUtcMillis == expectedFrom })
            assertTrue(api.queries.all { query -> query.toUtcMillis == expectedTo })
            assertTrue(api.queries.all { query -> query.resolutionSeconds == 3600 })
            assertEquals(sensorIds.toSet(), result.series.keys)
            assertEquals(now, result.series.getValue("sensor-0").fetchedAtMillis)
            assertTrue(result.cacheSaved)
            assertTrue(api.closed)
            assertEquals(17, cache.stored.size)
        }

    @Test
    fun refreshReturnsNetworkDataWhenCacheWriteFails() =
        runBlocking {
            val api = FakeHistoryApi()
            val cache = FakeHistoryCache(failReplace = true)
            val repository = CachingHistoryRepository(apiFactory = { api }, cache = cache)

            val result = repository.refresh(RECORD, HistoryRange.OneHour, listOf("cpu-temp"))

            assertFalse(result.cacheSaved)
            val points = result.series.getValue("cpu-temp").points
            assertTrue(points.isNotEmpty())
            assertTrue(api.closed)
        }

    @Test
    fun refreshWithoutSensorsDoesNotCreateAnApiClient() =
        runBlocking {
            var factoryCalls = 0
            val repository =
                CachingHistoryRepository(
                    apiFactory = {
                        factoryCalls++
                        FakeHistoryApi()
                    },
                    cache = FakeHistoryCache(),
                )

            val result = repository.refresh(RECORD, HistoryRange.OneHour, emptyList())

            assertTrue(result.series.isEmpty())
            assertTrue(result.cacheSaved)
            assertEquals(0, factoryCalls)
        }

    @Test
    fun closesApiOffTheCallerThread() =
        runBlocking {
            val api = FakeHistoryApi()
            val repository = CachingHistoryRepository(apiFactory = { api }, cache = FakeHistoryCache())

            repository.refresh(RECORD, HistoryRange.OneHour, listOf("cpu-temp"))

            assertNotNull(api.closedOnThread)
            assertNotSame(Thread.currentThread(), api.closedOnThread)
        }

    @Test
    fun queryUsesExactWindowResolutionAndBatches() =
        runBlocking {
            val api = FakeHistoryApi()
            val cache = FakeHistoryCache()
            val sensorIds = (0 until 17).map { index -> "sensor-$index" }
            val fromUtcMillis = 1_700_000_123_456L
            val toUtcMillis = fromUtcMillis + 21_600_000L
            val now = 1_700_100_000_000L
            val repositoryWithClock =
                CachingHistoryRepository(
                    apiFactory = { api },
                    cache = cache,
                    nowMillis = { now },
                )

            val result =
                repositoryWithClock.query(
                    record = RECORD,
                    fromUtcMillis = fromUtcMillis,
                    toUtcMillis = toUtcMillis,
                    resolutionSeconds = 900,
                    sensorIds = sensorIds + sensorIds.first(),
                )

            assertEquals(listOf(16, 1), api.queries.map { query -> query.sensorIds.size })
            assertTrue(api.queries.all { query -> query.fromUtcMillis == fromUtcMillis })
            assertTrue(api.queries.all { query -> query.toUtcMillis == toUtcMillis })
            assertTrue(api.queries.all { query -> query.resolutionSeconds == 900 })
            assertEquals(sensorIds.toSet(), result.keys)
            assertEquals(now, result.getValue("sensor-0").fetchedAtMillis)
            assertTrue(cache.stored.isEmpty())
            assertTrue(api.closed)
        }

    @Test
    fun cachedAndClearDelegateToCache() =
        runBlocking {
            val range = HistoryRange.SixHours
            val cachedSeries = series("cpu-temp", range)
            val cache = FakeHistoryCache().apply { stored[range to "cpu-temp"] = cachedSeries }
            val repository = CachingHistoryRepository(apiFactory = { FakeHistoryApi() }, cache = cache)

            assertEquals(cachedSeries, repository.cached(range, listOf("cpu-temp"))["cpu-temp"])

            repository.clear()

            assertTrue(cache.stored.isEmpty())
        }

    private fun series(
        sensorId: String,
        range: HistoryRange,
    ): HistorySeries =
        HistorySeries(
            sensorId = sensorId,
            fromUtcMillis = 1_000L,
            toUtcMillis = 2_000L,
            resolutionSeconds = range.resolutionSeconds,
            fetchedAtMillis = 3_000L,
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

    private class FakeHistoryApi : HistoryApi {
        val queries = mutableListOf<HistoryQuery>()
        var closed = false
        var closedOnThread: Thread? = null

        override suspend fun fetch(query: HistoryQuery): HistoryResponse {
            queries.add(query)
            return HistoryResponse(
                fromUtcMillis = query.fromUtcMillis,
                toUtcMillis = query.toUtcMillis,
                resolutionSeconds = query.resolutionSeconds,
                series =
                    query.sensorIds.associateWith {
                        listOf(
                            HistoryPoint(
                                startUtcMillis = query.fromUtcMillis,
                                minimum = 10.0,
                                maximum = 20.0,
                                average = 15.0,
                                sampleCount = 2,
                            ),
                        )
                    },
            )
        }

        override fun close() {
            closed = true
            closedOnThread = Thread.currentThread()
        }
    }

    private class FakeHistoryCache(
        private val failReplace: Boolean = false,
    ) : HistoryCache {
        val stored = linkedMapOf<Pair<HistoryRange, String>, HistorySeries>()

        override suspend fun load(
            range: HistoryRange,
            sensorIds: List<String>,
        ): Map<String, HistorySeries> =
            sensorIds
                .mapNotNull { sensorId ->
                    val series = stored[range to sensorId] ?: return@mapNotNull null
                    sensorId to series
                }.toMap()

        override suspend fun replace(
            range: HistoryRange,
            series: Collection<HistorySeries>,
        ) {
            if (failReplace) {
                error("Fallo de caché simulado.")
            }
            series.forEach { item ->
                stored[range to item.sensorId] = item
            }
        }

        override suspend fun clear() {
            stored.clear()
        }
    }

    private companion object {
        val RECORD =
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
