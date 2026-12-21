@file:Suppress("TooGenericExceptionCaught", "TooManyFunctions")

package io.github.antoniorb1913.controlpc.cleanup

import io.github.antoniorb1913.controlpc.pairing.PairingRecord
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class CleanupController(
    private val scope: CoroutineScope,
    private val apiFactory: (PairingRecord) -> CleanupApi,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val _state = MutableStateFlow(CleanupUiState())
    val state: StateFlow<CleanupUiState> = _state.asStateFlow()

    private var pairing: PairingRecord? = null
    private var networkAvailable = true
    private var pairingGeneration = 0
    private var previewJob: Job? = null
    private var executeJob: Job? = null

    fun handle(action: CleanupAction) {
        when (action) {
            CleanupAction.Refresh -> refreshPreview()
            is CleanupAction.ToggleCategory -> toggleCategory(action.id)
            CleanupAction.Execute -> execute()
            CleanupAction.DismissExecutionResult -> _state.update { state -> state.copy(executionResult = null) }
            CleanupAction.DismissExecutionError -> _state.update { state -> state.copy(executionError = null) }
        }
    }

    fun setPairing(record: PairingRecord?) {
        val previous = pairing
        val sameDevice = previous != null && record != null && previous.deviceId == record.deviceId

        if (sameDevice) {
            pairing = record
            val canUseCleanup = hasCleanupPermission(record)
            if (canUseCleanup == hasCleanupPermission(previous)) {
                _state.update { state -> state.copy(hasCleanupPermission = canUseCleanup) }
                return
            }
        } else if (previous == null && record == null) {
            return
        }

        pairingGeneration += 1
        cancelActiveJobs()
        pairing = record
        _state.value =
            CleanupUiState(
                hasCleanupPermission = hasCleanupPermission(record),
                networkAvailable = networkAvailable,
            )
    }

    fun setNetworkAvailable(available: Boolean) {
        if (networkAvailable == available) {
            return
        }
        networkAvailable = available
        _state.update { state -> state.copy(networkAvailable = available) }
        if (!available) {
            previewJob?.cancel()
            previewJob = null
            _state.update { state -> state.copy(loading = false) }
        }
    }

    private fun refreshPreview() {
        if (_state.value.executing || !guardUsable()) {
            return
        }
        previewJob?.cancel()
        _state.update { state -> state.copy(loading = true, error = null) }
        val generation = pairingGeneration
        previewJob =
            scope.launch {
                try {
                    val preview = withApi { api -> api.preview() }
                    if (generation != pairingGeneration) {
                        return@launch
                    }
                    _state.update { state ->
                        state.copy(
                            preview = preview,
                            loading = false,
                            loaded = true,
                            error = null,
                            selectedIds = emptySet(),
                        )
                    }
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (exception: CleanupApiException) {
                    if (generation == pairingGeneration) {
                        _state.update { state ->
                            state.copy(
                                preview = null,
                                loading = false,
                                loaded = false,
                                error = exception.failure,
                                selectedIds = emptySet(),
                            )
                        }
                    }
                } catch (_: Exception) {
                    if (generation == pairingGeneration) {
                        _state.update { state ->
                            state.copy(
                                preview = null,
                                loading = false,
                                loaded = false,
                                error = CleanupFailure(CleanupFailureKind.InvalidResponse),
                                selectedIds = emptySet(),
                            )
                        }
                    }
                } finally {
                    if (previewJob === coroutineContext[Job]) {
                        previewJob = null
                    }
                }
            }
    }

    private fun toggleCategory(id: String) {
        val state = _state.value
        if (state.executing || state.loading) {
            return
        }
        val category = state.preview?.categories?.firstOrNull { entry -> entry.id == id }
        if (category?.isSelectable == true) {
            _state.update { current ->
                current.copy(
                    selectedIds =
                        if (id in current.selectedIds) {
                            current.selectedIds - id
                        } else {
                            current.selectedIds + id
                        },
                )
            }
        }
    }

    private fun execute() {
        val state = _state.value
        if (state.executing) {
            return
        }
        val request = executionRequest(state)
        if (request == null) {
            localFailure()?.let { failure ->
                _state.update { current -> current.copy(executionError = failure) }
            }
        } else {
            startExecution(request)
        }
    }

    private fun executionRequest(state: CleanupUiState): CleanupExecutionRequest? {
        val preview = state.preview
        val selected =
            preview
                ?.selectableCategories
                ?.filter { category -> category.id in state.selectedIds }
                .orEmpty()
        return if (preview == null || state.loading || selected.isEmpty()) {
            null
        } else {
            CleanupExecutionRequest(
                confirmationToken = preview.confirmationToken,
                categoryIds = selected.map { category -> category.id },
            )
        }
    }

    private fun startExecution(request: CleanupExecutionRequest) {
        executeJob?.cancel()
        _state.update { current ->
            current.copy(
                executing = true,
                executionError = null,
                executionResult = null,
            )
        }
        val generation = pairingGeneration
        executeJob =
            scope.launch {
                try {
                    runExecution(request, generation)
                } finally {
                    if (executeJob === coroutineContext[Job]) {
                        executeJob = null
                    }
                }
            }
    }

    private suspend fun runExecution(
        request: CleanupExecutionRequest,
        generation: Int,
    ) {
        try {
            val result =
                withApi { api ->
                    api.execute(
                        confirmationToken = request.confirmationToken,
                        categoryIds = request.categoryIds,
                    )
                }
            if (generation != pairingGeneration) {
                return
            }
            _state.update { current ->
                current.copy(
                    executing = false,
                    executionResult = result,
                    selectedIds = emptySet(),
                )
            }
            refreshPreview()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: CleanupApiException) {
            reportExecutionFailure(generation, exception.failure)
        } catch (_: Exception) {
            reportExecutionFailure(generation, CleanupFailure(CleanupFailureKind.InvalidResponse))
        }
    }

    private fun reportExecutionFailure(
        generation: Int,
        failure: CleanupFailure,
    ) {
        if (generation == pairingGeneration) {
            _state.update { current ->
                current.copy(
                    executing = false,
                    executionError = failure,
                )
            }
        }
    }

    private fun guardUsable(): Boolean = localFailure() == null

    private fun localFailure(): CleanupFailure? {
        val record = pairing
        return when {
            record == null -> CleanupFailure(CleanupFailureKind.MissingPairing)
            !hasCleanupPermission(record) -> CleanupFailure(CleanupFailureKind.PermissionRequired)
            !networkAvailable -> CleanupFailure(CleanupFailureKind.Network)
            else -> null
        }
    }

    private suspend fun <T> withApi(block: suspend (CleanupApi) -> T): T {
        val record = pairing ?: throw CleanupApiException(CleanupFailure(CleanupFailureKind.MissingPairing))
        if (!hasCleanupPermission(record)) {
            throw CleanupApiException(CleanupFailure(CleanupFailureKind.PermissionRequired))
        }
        val api = apiFactory(record)
        return try {
            block(api)
        } finally {
            withContext(NonCancellable + ioDispatcher) { api.close() }
        }
    }

    private fun cancelActiveJobs() {
        previewJob?.cancel()
        previewJob = null
        executeJob?.cancel()
        executeJob = null
    }

    private fun hasCleanupPermission(record: PairingRecord?): Boolean =
        record != null && "cleanup" in record.permissions
}

private data class CleanupExecutionRequest(
    val confirmationToken: String,
    val categoryIds: List<String>,
)
