package io.github.antoniorb1913.controlpc.history

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoomHistoryCacheTest {
    private lateinit var database: HistoryDatabase
    private lateinit var cache: RoomHistoryCache

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database =
            Room
                .inMemoryDatabaseBuilder(context, HistoryDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        cache = RoomHistoryCache(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun storesReplacesAndRemovesSeries() =
        runBlocking {
            val original =
                series(
                    points =
                        listOf(
                            point(startUtcMillis = 1_000L, average = 10.0),
                            point(startUtcMillis = 2_000L, average = 20.0),
                        ),
                )

            cache.replace(HistoryRange.OneHour, listOf(original))
            assertEquals(original, cache.load(HistoryRange.OneHour, listOf(SENSOR_ID))[SENSOR_ID])

            val replacement =
                series(
                    fetchedAtMillis = 9_000L,
                    points = listOf(point(startUtcMillis = 3_000L, average = 30.0)),
                )
            cache.replace(HistoryRange.OneHour, listOf(replacement))
            assertEquals(replacement, cache.load(HistoryRange.OneHour, listOf(SENSOR_ID))[SENSOR_ID])

            cache.replace(HistoryRange.OneHour, listOf(replacement.copy(points = emptyList())))
            assertTrue(cache.load(HistoryRange.OneHour, listOf(SENSOR_ID)).isEmpty())
        }

    @Test
    fun keepsRangesSeparateAndClearsAllRows() =
        runBlocking {
            val hourSeries = series(points = listOf(point(startUtcMillis = 1_000L, average = 10.0)))
            val daySeries =
                series(
                    resolutionSeconds = 900,
                    points = listOf(point(startUtcMillis = 4_000L, average = 20.0)),
                )
            cache.replace(HistoryRange.OneHour, listOf(hourSeries))
            cache.replace(HistoryRange.TwentyFourHours, listOf(daySeries))

            assertEquals(
                hourSeries,
                cache.load(HistoryRange.OneHour, listOf(SENSOR_ID))[SENSOR_ID],
            )
            assertEquals(
                daySeries,
                cache.load(HistoryRange.TwentyFourHours, listOf(SENSOR_ID))[SENSOR_ID],
            )

            cache.clear()

            assertTrue(cache.load(HistoryRange.OneHour, listOf(SENSOR_ID)).isEmpty())
            assertTrue(cache.load(HistoryRange.TwentyFourHours, listOf(SENSOR_ID)).isEmpty())
        }

    private fun series(
        resolutionSeconds: Int = 60,
        fetchedAtMillis: Long = 3_000L,
        points: List<HistoryPoint>,
    ): HistorySeries =
        HistorySeries(
            sensorId = SENSOR_ID,
            fromUtcMillis = 1_000L,
            toUtcMillis = 5_000L,
            resolutionSeconds = resolutionSeconds,
            fetchedAtMillis = fetchedAtMillis,
            points = points,
        )

    private fun point(
        startUtcMillis: Long,
        average: Double,
    ): HistoryPoint =
        HistoryPoint(
            startUtcMillis = startUtcMillis,
            minimum = average - 1.0,
            maximum = average + 1.0,
            average = average,
            sampleCount = 2,
        )

    private companion object {
        const val SENSOR_ID = "cpu-temp"
    }
}
