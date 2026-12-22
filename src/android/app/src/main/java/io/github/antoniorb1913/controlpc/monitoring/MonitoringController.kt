package io.github.antoniorb1913.controlpc.monitoring

import io.github.antoniorb1913.controlpc.telemetry.TelemetryData
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

internal data class MonitoringUiState(
    val loaded: Boolean = false,
    val profiles: List<MonitoringProfile> = emptyList(),
    val selectedProfileId: String? = null,
    val history: Map<String, List<SensorHistorySample>> = emptyMap(),
)

internal sealed interface MonitoringAction {
    data class SelectProfile(
        val profileId: String,
    ) : MonitoringAction

    data class AddProfile(
        val name: String,
    ) : MonitoringAction

    data class RenameProfile(
        val profileId: String,
        val name: String,
    ) : MonitoringAction

    data object DeleteProfile : MonitoringAction

    data class AddChart(
        val sensorId: String,
        val rangeMin: Double? = null,
        val rangeMax: Double? = null,
        val chartId: String? = null,
    ) : MonitoringAction

    data class UpdateChart(
        val chart: MonitoringChart,
    ) : MonitoringAction

    data class RemoveChart(
        val chartId: String,
    ) : MonitoringAction

    data class MoveChart(
        val chartId: String,
        val targetIndex: Int,
    ) : MonitoringAction

    data class ResizeChart(
        val chartId: String,
        val widthUnits: Int,
        val heightUnits: Int,
    ) : MonitoringAction

    data class ConvertToFreeLayout(
        val boundsByChartId: Map<String, MonitoringChartBounds>,
    ) : MonitoringAction

    data class UpdateChartBounds(
        val chartId: String,
        val bounds: MonitoringChartBounds,
    ) : MonitoringAction
}

internal class MonitoringController(
    private val store: MonitoringStore,
    private val scope: CoroutineScope,
    private val onLoadError: () -> Unit = {},
    private val onSaveError: () -> Unit = {},
    private val newId: () -> String = { UUID.randomUUID().toString() },
) {
    private val history = SensorHistoryBuffer()
    private val reducer = MonitoringReducer(newId)
    private val _state = MutableStateFlow(MonitoringUiState())
    private val saveMutex = Mutex()
    private var document = MonitoringDocument()
    private var loaded = false
    private var loading = false

    val state: StateFlow<MonitoringUiState> = _state.asStateFlow()

    fun load() {
        if (loaded || loading) {
            return
        }

        loading = true
        scope.launch {
            var loadFailed = false
            val stored =
                try {
                    store.load()
                } catch (exception: CancellationException) {
                    throw exception
                } catch (_: Exception) {
                    loadFailed = true
                    null
                }
            document =
                when {
                    stored == null -> newDefaultDocument()
                    isValidDocument(stored) -> stored
                    else -> {
                        loadFailed = true
                        newDefaultDocument()
                    }
                }
            loaded = true
            loading = false
            publish()
            if (loadFailed) {
                onLoadError()
            }
            if (document != stored) {
                persist()
            }
        }
    }

    fun handle(action: MonitoringAction): Boolean {
        val updated = if (loaded) reducer.reduce(document, action) else null
        if (updated != null && updated != document) {
            document = updated
            publish()
            persist()
            return true
        }
        return false
    }

    fun profilesForExport(): List<MonitoringProfile>? = if (loaded) document.profiles else null

    fun importProfiles(profiles: List<MonitoringProfile>): MonitoringProfileImportResult {
        if (!loaded) {
            return MonitoringProfileImportResult.NotReady
        }

        return try {
            validateImportedMonitoringProfiles(profiles)
            val merged = mergeImportedMonitoringProfiles(document, profiles, newId)
            if (merged == null) {
                MonitoringProfileImportResult.LimitReached
            } else {
                document = merged
                publish()
                persist()
                MonitoringProfileImportResult.Imported(profiles.size)
            }
        } catch (_: IllegalArgumentException) {
            MonitoringProfileImportResult.Invalid
        }
    }

    fun recordSample(
        data: TelemetryData,
        nowMillis: Long,
    ) {
        history.record(data.readings, nowMillis)
        if (loaded && selectedMonitoringProfile(document)?.charts?.isNotEmpty() == true) {
            publish()
        }
    }

    fun clearHistory() {
        history.clear()
        if (loaded) {
            publish()
        }
    }

    private fun newDefaultDocument(): MonitoringDocument {
        val profile =
            MonitoringProfile(
                id = generateUniqueMonitoringId(emptySet(), newId),
                name = MONITORING_DEFAULT_PROFILE_NAME,
            )
        return MonitoringDocument(
            profiles = listOf(profile),
            selectedProfileId = profile.id,
        )
    }

    private fun isValidDocument(document: MonitoringDocument): Boolean =
        try {
            validateMonitoringDocument(document)
            true
        } catch (_: IllegalArgumentException) {
            false
        }

    private fun publish() {
        val selected = selectedMonitoringProfile(document)
        val sensorIds = selected?.charts?.mapTo(mutableSetOf()) { it.sensorId }.orEmpty()
        _state.value =
            MonitoringUiState(
                loaded = loaded,
                profiles = document.profiles,
                selectedProfileId = document.selectedProfileId,
                history = history.samples(sensorIds),
            )
    }

    private fun persist() {
        if (!loaded) {
            return
        }

        val snapshot = document
        scope.launch {
            try {
                saveMutex.withLock { store.save(snapshot) }
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                onSaveError()
            }
        }
    }
}
