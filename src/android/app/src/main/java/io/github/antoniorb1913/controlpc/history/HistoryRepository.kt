package io.github.antoniorb1913.controlpc.history

import io.github.antoniorb1913.controlpc.pairing.PairingRecord
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

internal interface HistoryRepository {
    suspend fun cached(
        range: HistoryRange,
        sensorIds: List<String>,
    ): Map<String, HistorySeries>

    suspend fun refresh(
        record: PairingRecord,
        range: HistoryRange,
        sensorIds: List<String>,
    ): HistoryRefreshResult

    suspend fun query(
        record: PairingRecord,
        fromUtcMillis: Long,
        toUtcMillis: Long,
        resolutionSeconds: Int,
        sensorIds: List<String>,
    ): Map<String, HistorySeries>

    suspend fun clear()
}

internal class CachingHistoryRepository(
    private val apiFactory: (PairingRecord) -> HistoryApi,
    private val cache: HistoryCache,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) : HistoryRepository {
    override suspend fun cached(
        range: HistoryRange,
        sensorIds: List<String>,
    ): Map<String, HistorySeries> = cache.load(range, sensorIds)

    override suspend fun refresh(
        record: PairingRecord,
        range: HistoryRange,
        sensorIds: List<String>,
    ): HistoryRefreshResult {
        val requestedIds = sensorIds.distinct()
        if (requestedIds.isEmpty()) {
            return HistoryRefreshResult(series = emptyMap(), cacheSaved = true)
        }

        val now = nowMillis()
        val resolutionMillis = range.resolutionSeconds * MILLIS_PER_SECOND
        val toUtcMillis = (now / resolutionMillis) * resolutionMillis
        val fromUtcMillis = toUtcMillis - range.durationMillis
        val fetchedSeries =
            fetchSeries(
                record = record,
                sensorIds = requestedIds,
                fromUtcMillis = fromUtcMillis,
                toUtcMillis = toUtcMillis,
                resolutionSeconds = range.resolutionSeconds,
                fetchedAtMillis = now,
            )

        val cacheSaved =
            try {
                cache.replace(range, fetchedSeries.values)
                true
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                false
            }

        return HistoryRefreshResult(series = fetchedSeries, cacheSaved = cacheSaved)
    }

    override suspend fun query(
        record: PairingRecord,
        fromUtcMillis: Long,
        toUtcMillis: Long,
        resolutionSeconds: Int,
        sensorIds: List<String>,
    ): Map<String, HistorySeries> =
        fetchSeries(
            record = record,
            sensorIds = sensorIds.distinct(),
            fromUtcMillis = fromUtcMillis,
            toUtcMillis = toUtcMillis,
            resolutionSeconds = resolutionSeconds,
            fetchedAtMillis = nowMillis(),
        )

    override suspend fun clear() {
        cache.clear()
    }

    private suspend fun fetchSeries(
        record: PairingRecord,
        sensorIds: List<String>,
        fromUtcMillis: Long,
        toUtcMillis: Long,
        resolutionSeconds: Int,
        fetchedAtMillis: Long,
    ): Map<String, HistorySeries> {
        if (sensorIds.isEmpty()) {
            return emptyMap()
        }

        val api = apiFactory(record)
        val fetchedSeries = linkedMapOf<String, HistorySeries>()

        try {
            sensorIds.chunked(MAX_SERIES_PER_REQUEST).forEach { chunk ->
                val response =
                    api.fetch(
                        HistoryQuery(
                            fromUtcMillis = fromUtcMillis,
                            toUtcMillis = toUtcMillis,
                            resolutionSeconds = resolutionSeconds,
                            sensorIds = chunk,
                        ),
                    )
                chunk.forEach { sensorId ->
                    fetchedSeries[sensorId] =
                        HistorySeries(
                            sensorId = sensorId,
                            fromUtcMillis = response.fromUtcMillis,
                            toUtcMillis = response.toUtcMillis,
                            resolutionSeconds = response.resolutionSeconds,
                            fetchedAtMillis = fetchedAtMillis,
                            points = response.series[sensorId].orEmpty(),
                        )
                }
            }
        } finally {
            // Cerrar el pool puede escribir en la red; Android no lo permite en el hilo principal.
            withContext(NonCancellable + Dispatchers.IO) {
                api.close()
            }
        }

        return fetchedSeries
    }

    private companion object {
        const val MAX_SERIES_PER_REQUEST = 16
        const val MILLIS_PER_SECOND = 1_000L
    }
}
