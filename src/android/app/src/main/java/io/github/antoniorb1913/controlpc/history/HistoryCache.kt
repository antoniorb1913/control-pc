package io.github.antoniorb1913.controlpc.history

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.withTransaction

internal interface HistoryCache {
    suspend fun load(
        range: HistoryRange,
        sensorIds: List<String>,
    ): Map<String, HistorySeries>

    suspend fun replace(
        range: HistoryRange,
        series: Collection<HistorySeries>,
    )

    suspend fun clear()
}

@Entity(
    tableName = "history_series",
    primaryKeys = ["rangeKey", "seriesId"],
)
internal data class HistorySeriesEntity(
    val rangeKey: String,
    val seriesId: String,
    val fromUtcMillis: Long,
    val toUtcMillis: Long,
    val resolutionSeconds: Int,
    val fetchedAtMillis: Long,
)

@Entity(
    tableName = "history_points",
    primaryKeys = ["rangeKey", "seriesId", "startUtcMillis"],
)
internal data class HistoryPointEntity(
    val rangeKey: String,
    val seriesId: String,
    val startUtcMillis: Long,
    val minimum: Double,
    val maximum: Double,
    val average: Double,
    val sampleCount: Int,
)

@Dao
internal interface HistoryDao {
    @Query(
        "SELECT * FROM history_series WHERE rangeKey = :rangeKey AND seriesId IN (:seriesIds)",
    )
    suspend fun loadSeries(
        rangeKey: String,
        seriesIds: List<String>,
    ): List<HistorySeriesEntity>

    @Query(
        """
        SELECT * FROM history_points
        WHERE rangeKey = :rangeKey AND seriesId IN (:seriesIds)
        ORDER BY seriesId ASC, startUtcMillis ASC
        """,
    )
    suspend fun loadPoints(
        rangeKey: String,
        seriesIds: List<String>,
    ): List<HistoryPointEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSeries(series: List<HistorySeriesEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPoints(points: List<HistoryPointEntity>)

    @Query("DELETE FROM history_points WHERE rangeKey = :rangeKey AND seriesId IN (:seriesIds)")
    suspend fun deletePoints(
        rangeKey: String,
        seriesIds: List<String>,
    )

    @Query("DELETE FROM history_series WHERE rangeKey = :rangeKey AND seriesId IN (:seriesIds)")
    suspend fun deleteSeries(
        rangeKey: String,
        seriesIds: List<String>,
    )

    @Query("DELETE FROM history_points")
    suspend fun clearPoints()

    @Query("DELETE FROM history_series")
    suspend fun clearSeries()
}

@Database(
    entities = [HistorySeriesEntity::class, HistoryPointEntity::class],
    version = 1,
    exportSchema = true,
)
internal abstract class HistoryDatabase : RoomDatabase() {
    abstract fun historyDao(): HistoryDao

    companion object {
        @Volatile
        private var instance: HistoryDatabase? = null

        fun getInstance(context: Context): HistoryDatabase =
            instance ?: synchronized(this) {
                instance ?: Room
                    .databaseBuilder(
                        context.applicationContext,
                        HistoryDatabase::class.java,
                        DATABASE_NAME,
                    ).build()
                    .also { instance = it }
            }

        private const val DATABASE_NAME = "controlpc-history.db"
    }
}

internal class RoomHistoryCache(
    private val database: HistoryDatabase,
) : HistoryCache {
    private val dao = database.historyDao()

    override suspend fun load(
        range: HistoryRange,
        sensorIds: List<String>,
    ): Map<String, HistorySeries> {
        val headers =
            if (sensorIds.isEmpty()) {
                emptyList()
            } else {
                dao.loadSeries(range.cacheKey, sensorIds)
            }
        if (headers.isEmpty()) {
            return emptyMap()
        }
        val pointsBySeries = dao.loadPoints(range.cacheKey, sensorIds).groupBy { it.seriesId }

        return headers
            .mapNotNull { header ->
                val points =
                    pointsBySeries[header.seriesId].orEmpty().map { point ->
                        HistoryPoint(
                            startUtcMillis = point.startUtcMillis,
                            minimum = point.minimum,
                            maximum = point.maximum,
                            average = point.average,
                            sampleCount = point.sampleCount,
                        )
                    }
                if (points.isEmpty()) {
                    null
                } else {
                    header.seriesId to
                        HistorySeries(
                            sensorId = header.seriesId,
                            fromUtcMillis = header.fromUtcMillis,
                            toUtcMillis = header.toUtcMillis,
                            resolutionSeconds = header.resolutionSeconds,
                            fetchedAtMillis = header.fetchedAtMillis,
                            points = points,
                        )
                }
            }.toMap()
    }

    override suspend fun replace(
        range: HistoryRange,
        series: Collection<HistorySeries>,
    ) {
        if (series.isEmpty()) {
            return
        }
        val seriesIds = series.map { it.sensorId }.distinct()
        val withData = series.filter { it.points.isNotEmpty() }
        val headers =
            withData.map { item ->
                HistorySeriesEntity(
                    rangeKey = range.cacheKey,
                    seriesId = item.sensorId,
                    fromUtcMillis = item.fromUtcMillis,
                    toUtcMillis = item.toUtcMillis,
                    resolutionSeconds = item.resolutionSeconds,
                    fetchedAtMillis = item.fetchedAtMillis,
                )
            }
        val points =
            withData.flatMap { item ->
                item.points.map { point ->
                    HistoryPointEntity(
                        rangeKey = range.cacheKey,
                        seriesId = item.sensorId,
                        startUtcMillis = point.startUtcMillis,
                        minimum = point.minimum,
                        maximum = point.maximum,
                        average = point.average,
                        sampleCount = point.sampleCount,
                    )
                }
            }

        database.withTransaction {
            dao.deletePoints(range.cacheKey, seriesIds)
            dao.deleteSeries(range.cacheKey, seriesIds)
            if (headers.isNotEmpty()) {
                dao.insertSeries(headers)
            }
            if (points.isNotEmpty()) {
                dao.insertPoints(points)
            }
        }
    }

    override suspend fun clear() {
        database.withTransaction {
            dao.clearPoints()
            dao.clearSeries()
        }
    }
}
