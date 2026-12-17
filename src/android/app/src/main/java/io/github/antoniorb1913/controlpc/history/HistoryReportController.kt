package io.github.antoniorb1913.controlpc.history

import io.github.antoniorb1913.controlpc.pairing.PairingRecord
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.ZoneId

internal data class HistoryReportUiState(
    val generating: Boolean = false,
    val failure: HistoryFailureKind? = null,
    val result: HistoryReportResult? = null,
)

internal sealed interface HistoryReportResult {
    data class Saved(
        val file: HistoryReportFile,
    ) : HistoryReportResult

    data class Invalid(
        val reason: HistoryReportValidationError,
    ) : HistoryReportResult

    data object NoData : HistoryReportResult

    data object SaveFailed : HistoryReportResult
}

internal class HistoryReportController(
    private val repository: HistoryRepository,
    private val renderer: HistoryReportRenderer,
    private val fileStore: HistoryReportFileStore,
    private val scope: CoroutineScope,
    private val nowMillis: () -> Long = System::currentTimeMillis,
    private val zoneId: ZoneId = ZoneId.systemDefault(),
) {
    private val _state = MutableStateFlow(HistoryReportUiState())
    private var generationJob: Job? = null

    val state: StateFlow<HistoryReportUiState> = _state.asStateFlow()

    fun generate(
        record: PairingRecord?,
        request: HistoryReportRequest,
    ) {
        generationJob?.cancel()
        val now = nowMillis()
        val validation =
            validateHistoryReportRequest(
                sensorCount = request.sensors.size,
                fromUtcMillis = request.fromUtcMillis,
                toUtcMillis = request.toUtcMillis,
                nowMillis = now,
            )
        if (validation != null) {
            _state.value = HistoryReportUiState(result = HistoryReportResult.Invalid(validation))
            return
        }
        if (record == null) {
            _state.value = HistoryReportUiState(failure = HistoryFailureKind.MissingPairing)
            return
        }

        _state.value = HistoryReportUiState(generating = true)
        generationJob =
            scope.launch {
                performGeneration(record, request, now)
            }
    }

    fun reset() {
        generationJob?.cancel()
        generationJob = null
        _state.value = HistoryReportUiState()
    }

    @Suppress("ReturnCount")
    private suspend fun performGeneration(
        record: PairingRecord,
        request: HistoryReportRequest,
        generatedAtMillis: Long,
    ) {
        val resolutionSeconds =
            historyReportResolutionSeconds(request.toUtcMillis - request.fromUtcMillis)
        val series =
            try {
                repository.query(
                    record = record,
                    fromUtcMillis = request.fromUtcMillis,
                    toUtcMillis = request.toUtcMillis,
                    resolutionSeconds = resolutionSeconds,
                    sensorIds = request.sensors.map { sensor -> sensor.id },
                )
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: HistoryApiException) {
                _state.value = HistoryReportUiState(failure = exception.kind)
                return
            } catch (_: Exception) {
                _state.value = HistoryReportUiState(failure = HistoryFailureKind.InvalidResponse)
                return
            }

        val report =
            buildHistoryReport(
                pcName = record.pcName,
                request = request,
                resolutionSeconds = resolutionSeconds,
                seriesBySensor = series,
                generatedAtMillis = generatedAtMillis,
            )
        if (!report.hasData) {
            _state.value = HistoryReportUiState(result = HistoryReportResult.NoData)
            return
        }

        val saved =
            try {
                fileStore.save(
                    fileName = historyReportFileName(report, zoneId),
                    bytes = renderer.render(report),
                )
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                _state.value = HistoryReportUiState(result = HistoryReportResult.SaveFailed)
                return
            }

        _state.value = HistoryReportUiState(result = HistoryReportResult.Saved(saved))
    }
}
