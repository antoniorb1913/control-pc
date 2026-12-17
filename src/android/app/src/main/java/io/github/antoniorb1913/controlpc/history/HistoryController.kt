package io.github.antoniorb1913.controlpc.history

import io.github.antoniorb1913.controlpc.monitoring.MonitoringProfile
import io.github.antoniorb1913.controlpc.pairing.PairingRecord
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal data class HistoryUiState(
    val loaded: Boolean = false,
    val loading: Boolean = false,
    val profileId: String? = null,
    val range: HistoryRange = HistoryRange.OneHour,
    val series: Map<String, HistorySeries> = emptyMap(),
    val failure: HistoryFailureKind? = null,
    val usingCache: Boolean = false,
    val cacheWarning: Boolean = false,
) {
    val hasData: Boolean
        get() = series.values.any { it.points.isNotEmpty() }
}

internal class HistoryController(
    private val repository: HistoryRepository,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(HistoryUiState())
    private var profile: MonitoringProfile? = null
    private var record: PairingRecord? = null
    private var loadJob: Job? = null

    val state: StateFlow<HistoryUiState> = _state.asStateFlow()

    fun open(
        profile: MonitoringProfile?,
        record: PairingRecord?,
    ) {
        this.profile = profile
        this.record = record
        startLoad(_state.value.range)
    }

    fun selectRange(range: HistoryRange) {
        if (range == _state.value.range && _state.value.loaded) {
            return
        }
        _state.update { it.copy(range = range) }
        startLoad(range)
    }

    fun retry() {
        startLoad(_state.value.range)
    }

    fun reset() {
        loadJob?.cancel()
        loadJob = null
        profile = null
        record = null
        _state.value = HistoryUiState()
    }

    private fun startLoad(range: HistoryRange) {
        loadJob?.cancel()
        val activeProfile = profile
        val activeRecord = record
        val sensorIds =
            activeProfile
                ?.charts
                ?.map { it.sensorId }
                ?.distinct()
                .orEmpty()

        loadJob =
            scope.launch {
                loadHistory(activeProfile, activeRecord, range, sensorIds)
            }
    }

    private suspend fun loadHistory(
        activeProfile: MonitoringProfile?,
        activeRecord: PairingRecord?,
        range: HistoryRange,
        sensorIds: List<String>,
    ) {
        beginLoad(activeProfile?.id, range)

        if (activeProfile == null || sensorIds.isEmpty()) {
            _state.update { it.copy(loading = false) }
            return
        }

        val cached = readCache(range, sensorIds)
        if (cached.isNotEmpty()) {
            _state.update {
                it.copy(
                    series = cached,
                    usingCache = true,
                    loading = true,
                    failure = null,
                )
            }
        }

        val failure = preflightFailure(activeRecord)
        if (activeRecord != null && failure == null) {
            loadFromNetwork(activeRecord, range, sensorIds, cached)
        } else {
            publishNetworkFailure(failure ?: HistoryFailureKind.InvalidResponse, cached)
        }
    }

    private fun beginLoad(
        profileId: String?,
        range: HistoryRange,
    ) {
        _state.update {
            it.copy(
                loaded = true,
                loading = true,
                profileId = profileId,
                range = range,
                series = emptyMap(),
                failure = null,
                usingCache = false,
                cacheWarning = false,
            )
        }
    }

    private suspend fun readCache(
        range: HistoryRange,
        sensorIds: List<String>,
    ): Map<String, HistorySeries> =
        try {
            repository.cached(range, sensorIds).filterValues { it.points.isNotEmpty() }
        } catch (exception: CancellationException) {
            throw exception
        } catch (_: Exception) {
            emptyMap()
        }

    private fun preflightFailure(record: PairingRecord?): HistoryFailureKind? =
        when {
            record == null -> HistoryFailureKind.MissingPairing
            MONITOR_PERMISSION !in record.permissions -> HistoryFailureKind.Forbidden
            else -> null
        }

    private suspend fun loadFromNetwork(
        record: PairingRecord,
        range: HistoryRange,
        sensorIds: List<String>,
        cached: Map<String, HistorySeries>,
    ) {
        try {
            val result = repository.refresh(record, range, sensorIds)
            _state.update {
                it.copy(
                    loaded = true,
                    loading = false,
                    range = range,
                    series = result.series,
                    failure = null,
                    usingCache = false,
                    cacheWarning = !result.cacheSaved,
                )
            }
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: HistoryApiException) {
            publishNetworkFailure(exception.kind, cached)
        } catch (_: Exception) {
            publishNetworkFailure(HistoryFailureKind.InvalidResponse, cached)
        }
    }

    private fun publishNetworkFailure(
        failure: HistoryFailureKind,
        cached: Map<String, HistorySeries>,
    ) {
        _state.update {
            it.copy(
                loaded = true,
                loading = false,
                failure = failure,
                usingCache = cached.isNotEmpty(),
                cacheWarning = false,
            )
        }
    }

    private companion object {
        const val MONITOR_PERMISSION = "monitor"
    }
}
