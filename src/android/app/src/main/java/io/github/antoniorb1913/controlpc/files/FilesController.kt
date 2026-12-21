@file:Suppress(
    "CyclomaticComplexMethod",
    "LargeClass",
    "LongMethod",
    "LoopWithTooManyJumpStatements",
    "ReturnCount",
    "ThrowsCount",
    "TooGenericExceptionCaught",
    "TooManyFunctions",
)

package io.github.antoniorb1913.controlpc.files

import io.github.antoniorb1913.controlpc.pairing.PairingRecord
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import java.util.UUID

internal class FilesController(
    private val scope: CoroutineScope,
    private val apiFactory: (PairingRecord) -> FilesApi,
    private val fileStore: TransferFileStore,
    private val queueStore: TransferQueueStore,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) {
    private val _state = MutableStateFlow(FilesUiState())
    val state: StateFlow<FilesUiState> = _state.asStateFlow()

    private var pairing: PairingRecord? = null
    private var networkAvailable = true
    private var pairingGeneration = 0
    private var browserGeneration = 0
    private var historyJob: Job? = null
    private var historyMutationJob: Job? = null
    private var browserJob: Job? = null
    private var browserDeleteJob: Job? = null
    private var prepareUploadJob: Job? = null
    private var queueJob: Job? = null
    private var activeTaskJob: Job? = null
    private var activeTaskId: String? = null
    private val downloadJobs = mutableMapOf<String, Job>()
    private val downloadPartialFiles = mutableMapOf<String, File>()
    private val persistenceMutex = Mutex()
    private val downloadPublishMutex = Mutex()

    fun handle(action: TransfersAction) {
        when (action) {
            TransfersAction.RefreshRecent -> refreshRecent()
            TransfersAction.OpenDownloadBrowser -> openDownloadBrowser()
            TransfersAction.OpenUploadBrowser -> openUploadBrowser()
            is TransfersAction.PrepareUpload -> prepareUpload(action.uris)
            is TransfersAction.OpenRoot -> openRoot(action.root)
            is TransfersAction.OpenDirectory -> openDirectory(action.entry)
            TransfersAction.NavigateBrowserBack -> navigateBrowserBack()
            TransfersAction.CloseBrowser -> closeBrowser()
            TransfersAction.RefreshBrowser -> refreshBrowser()
            is TransfersAction.DeleteEntry -> deleteEntry(action.entry)
            is TransfersAction.StartDownloads -> startDownloads(action.entries)
            is TransfersAction.RetryDownload -> retryDownload(action.id)
            is TransfersAction.DismissDownload -> dismissDownload(action.id)
            TransfersAction.EnqueueUploads -> enqueuePendingUploads()
            is TransfersAction.RetryUpload -> retryUpload(action.id)
            is TransfersAction.OverwriteUpload -> overwriteUpload(action.id)
            is TransfersAction.RemoveUpload -> removeUpload(action.id)
            is TransfersAction.DeleteRecentTransfer -> deleteRecentTransfer(action.id)
            TransfersAction.ClearRecentTransfers -> clearRecentTransfers()
            TransfersAction.DismissError -> _state.update { it.copy(error = null) }
        }
    }

    fun setPairing(record: PairingRecord?) {
        val previous = pairing
        val sameDevice = previous != null && record != null && previous.deviceId == record.deviceId

        if (sameDevice) {
            pairing = record
            val canUseFiles = hasFilesPermission(record)
            if (canUseFiles == hasFilesPermission(previous)) {
                _state.update { it.copy(hasFilesPermission = canUseFiles) }
                return
            }
        } else if (previous == null && record == null) {
            return
        }

        val previousDeviceId = previous?.deviceId
        val recordDeviceId = record?.deviceId
        val generation = ++pairingGeneration
        cancelActiveJobs()
        pairing = record
        val canUseFiles = hasFilesPermission(record)
        _state.value =
            FilesUiState(
                hasFilesPermission = canUseFiles,
                networkAvailable = networkAvailable,
            )

        scope.launch {
            val clearQueueDeviceId =
                when {
                    previousDeviceId != null -> previousDeviceId
                    recordDeviceId != null && !canUseFiles -> recordDeviceId
                    else -> null
                }
            cleanupSession(
                clearQueueDeviceId = clearQueueDeviceId,
                generation = generation,
            )
            if (generation != pairingGeneration || record == null || !canUseFiles) {
                return@launch
            }
            loadStoredQueue(record, generation)
        }
    }

    fun setNetworkAvailable(available: Boolean) {
        if (networkAvailable == available) {
            return
        }
        networkAvailable = available
        _state.update { it.copy(networkAvailable = available) }
        if (available) {
            startQueueIfNeeded()
        }
    }

    private fun refreshRecent() {
        if (!guardUsable()) {
            return
        }
        historyJob?.cancel()
        _state.update { it.copy(recent = it.recent.copy(loading = true, error = null)) }
        historyJob =
            scope.launch {
                try {
                    val transfers = withApi { api -> api.transfers(FILES_HISTORY_DEFAULT_LIMIT) }
                    _state.update {
                        it.copy(
                            recent =
                                it.recent.copy(
                                    loading = false,
                                    loaded = true,
                                    transfers = transfers,
                                    error = null,
                                ),
                        )
                    }
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (exception: FilesApiException) {
                    _state.update {
                        it.copy(recent = it.recent.copy(loading = false, error = exception.failure))
                    }
                } catch (_: Exception) {
                    _state.update {
                        it.copy(
                            recent =
                                it.recent.copy(
                                    loading = false,
                                    error = FilesFailure(FilesFailureKind.InvalidResponse),
                                ),
                        )
                    }
                }
            }
    }

    private fun mutateRecent(operation: suspend (FilesApi) -> Unit) {
        if (_state.value.recent.mutating || !guardUsable()) {
            return
        }
        historyJob?.cancel()
        historyJob = null
        val generation = pairingGeneration
        _state.update {
            it.copy(
                recent =
                    it.recent.copy(
                        loading = false,
                        mutating = true,
                        error = null,
                    ),
            )
        }
        historyMutationJob?.cancel()
        historyMutationJob =
            scope.launch {
                try {
                    withApi { api -> operation(api) }
                    if (generation != pairingGeneration) {
                        return@launch
                    }
                    _state.update { state ->
                        state.copy(recent = state.recent.copy(mutating = false))
                    }
                    refreshRecent()
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (exception: FilesApiException) {
                    if (generation == pairingGeneration) {
                        _state.update { state ->
                            state.copy(
                                recent =
                                    state.recent.copy(
                                        mutating = false,
                                        error = exception.failure,
                                    ),
                            )
                        }
                    }
                } catch (_: Exception) {
                    if (generation == pairingGeneration) {
                        _state.update { state ->
                            state.copy(
                                recent =
                                    state.recent.copy(
                                        mutating = false,
                                        error = FilesFailure(FilesFailureKind.InvalidResponse),
                                    ),
                            )
                        }
                    }
                }
            }
    }

    private fun deleteRecentTransfer(id: String) {
        if (id.isBlank()) {
            return
        }
        mutateRecent { api -> api.deleteTransfer(id) }
    }

    private fun clearRecentTransfers() {
        mutateRecent { api -> api.clearTransfers() }
    }

    private fun openDownloadBrowser() {
        if (!guardUsable()) {
            return
        }
        prepareUploadJob?.cancel()
        prepareUploadJob = null
        startBrowser(mode = BrowserMode.Download, pendingUploads = emptyList())
    }

    private fun openUploadBrowser() {
        if (!guardUsable()) {
            return
        }
        prepareUploadJob?.cancel()
        prepareUploadJob = null
        startBrowser(mode = BrowserMode.UploadDestination, pendingUploads = emptyList())
    }

    private fun prepareUpload(uris: List<String>) {
        if (uris.isEmpty() || !guardUsable()) {
            return
        }
        prepareUploadJob?.cancel()
        val generation = pairingGeneration
        prepareUploadJob =
            scope.launch {
                val pending =
                    try {
                        uris.map { uri ->
                            fileStore.persistReadPermission(uri)
                            val file = fileStore.describe(uri)
                            PendingUpload(uri = file.uri, displayName = file.displayName, sizeBytes = file.sizeBytes)
                        }
                    } catch (cancellation: CancellationException) {
                        throw cancellation
                    } catch (_: Exception) {
                        if (generation == pairingGeneration) {
                            setError(FilesFailure(FilesFailureKind.LocalFile))
                        }
                        return@launch
                    }

                if (generation != pairingGeneration) {
                    return@launch
                }
                prepareUploadJob = null
                attachPendingUploads(pending)
            }
    }

    private fun attachPendingUploads(pending: List<PendingUpload>) {
        val browser = _state.value.browser
        if (browser?.mode == BrowserMode.UploadDestination) {
            _state.update { state ->
                val current = state.browser
                if (current?.mode == BrowserMode.UploadDestination) {
                    state.copy(browser = current.copy(pendingUploads = pending))
                } else {
                    state
                }
            }
        } else {
            startBrowser(mode = BrowserMode.UploadDestination, pendingUploads = pending)
        }
    }

    private fun startBrowser(
        mode: BrowserMode,
        pendingUploads: List<PendingUpload>,
    ) {
        browserJob?.cancel()
        browserDeleteJob?.cancel()
        browserDeleteJob = null
        val generation = ++browserGeneration
        _state.update {
            it.copy(
                browser =
                    FileBrowserState(
                        mode = mode,
                        pendingUploads = pendingUploads,
                        loading = true,
                    ),
                error = null,
            )
        }
        browserJob = scope.launch { loadRoots(generation) }
    }

    private suspend fun loadRoots(generation: Int) {
        try {
            val roots = withApi { api -> api.roots() }
            if (generation != browserGeneration) {
                return
            }
            _state.update { state ->
                val browser = state.browser ?: return@update state
                state.copy(
                    browser =
                        browser.copy(
                            roots = roots.roots,
                            maxUploadBytes = roots.maxUploadBytes,
                            maxChunkBytes = roots.maxChunkBytes,
                            loading = false,
                            loaded = true,
                            error = null,
                        ),
                )
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: FilesApiException) {
            applyBrowserFailure(generation, exception.failure)
        } catch (_: Exception) {
            applyBrowserFailure(generation, FilesFailure(FilesFailureKind.InvalidResponse))
        }
    }

    private fun openRoot(root: FileRoot) {
        val browser = _state.value.browser ?: return
        if (browser.currentRoot != null || !browser.roots.any { it.id == root.id }) {
            return
        }
        openEntries(root, path = "")
    }

    private fun openDirectory(entry: RemoteEntry) {
        if (entry.kind != RemoteEntryKind.Directory) {
            return
        }
        val browser = _state.value.browser ?: return
        val root = browser.currentRoot ?: return
        openEntries(root, entry.path)
    }

    private fun openEntries(
        root: FileRoot,
        path: String,
    ) {
        browserJob?.cancel()
        val generation = ++browserGeneration
        _state.update { state ->
            val browser = state.browser ?: return@update state
            state.copy(
                browser =
                    browser.copy(
                        currentRoot = root,
                        path = path,
                        entries = emptyList(),
                        loading = true,
                        loaded = false,
                        error = null,
                    ),
            )
        }
        browserJob = scope.launch { loadEntries(generation, root.id, path) }
    }

    private suspend fun loadEntries(
        generation: Int,
        rootId: String,
        path: String,
    ) {
        try {
            val listing = withApi { api -> api.entries(rootId, path) }
            if (listing.rootId != rootId) {
                throw FilesApiException(FilesFailure(FilesFailureKind.InvalidResponse))
            }
            if (generation != browserGeneration) {
                return
            }
            _state.update { state ->
                val browser = state.browser ?: return@update state
                if (browser.currentRoot?.id != rootId || browser.path != path) {
                    return@update state
                }
                state.copy(
                    browser =
                        browser.copy(
                            path = listing.path,
                            entries = listing.entries,
                            loading = false,
                            loaded = true,
                            error = null,
                        ),
                )
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: FilesApiException) {
            applyBrowserFailure(generation, exception.failure)
        } catch (_: Exception) {
            applyBrowserFailure(generation, FilesFailure(FilesFailureKind.InvalidResponse))
        }
    }

    private fun applyBrowserFailure(
        generation: Int,
        failure: FilesFailure,
    ) {
        if (generation != browserGeneration) {
            return
        }
        _state.update { state ->
            val browser = state.browser ?: return@update state
            state.copy(browser = browser.copy(loading = false, error = failure))
        }
    }

    private fun navigateBrowserBack() {
        val browser = _state.value.browser ?: return
        browserJob?.cancel()
        val generation = ++browserGeneration
        val root = browser.currentRoot

        if (root == null) {
            _state.update { state ->
                if (state.browser === browser) {
                    state.copy(browser = null)
                } else {
                    state
                }
            }
            return
        }

        if (browser.path.isNotEmpty()) {
            val parent = parentPath(browser.path)
            _state.update { state ->
                val current = state.browser ?: return@update state
                state.copy(
                    browser =
                        current.copy(
                            path = parent,
                            entries = emptyList(),
                            loading = true,
                            loaded = false,
                            error = null,
                        ),
                )
            }
            browserJob = scope.launch { loadEntries(generation, root.id, parent) }
            return
        }

        _state.update { state ->
            val current = state.browser ?: return@update state
            state.copy(
                browser =
                    current.copy(
                        currentRoot = null,
                        path = "",
                        entries = emptyList(),
                        loading = false,
                        loaded = true,
                        error = null,
                    ),
            )
        }
    }

    private fun closeBrowser() {
        browserJob?.cancel()
        browserJob = null
        browserDeleteJob?.cancel()
        browserDeleteJob = null
        prepareUploadJob?.cancel()
        prepareUploadJob = null
        browserGeneration += 1
        _state.update { state ->
            if (state.browser == null) {
                state
            } else {
                state.copy(browser = null)
            }
        }
    }

    private fun refreshBrowser() {
        val browser = _state.value.browser ?: return
        if (!guardUsable()) {
            return
        }
        browserJob?.cancel()
        val generation = ++browserGeneration
        _state.update { state ->
            val current = state.browser ?: return@update state
            state.copy(browser = current.copy(loading = true, error = null))
        }
        val root = browser.currentRoot
        browserJob =
            if (root == null) {
                scope.launch { loadRoots(generation) }
            } else {
                scope.launch { loadEntries(generation, root.id, browser.path) }
            }
    }

    private fun deleteEntry(entry: RemoteEntry) {
        val browser = _state.value.browser ?: return
        val root = browser.currentRoot ?: return
        if (browser.deletingPath != null || !guardUsable()) {
            return
        }
        val generation = browserGeneration
        browserDeleteJob?.cancel()
        _state.update { state ->
            val current = state.browser ?: return@update state
            state.copy(browser = current.copy(deletingPath = entry.path))
        }
        browserDeleteJob =
            scope.launch {
                try {
                    withApi { api -> api.deleteEntry(root.id, entry.path) }
                    val current = _state.value.browser
                    if (generation == browserGeneration &&
                        current?.currentRoot?.id == root.id &&
                        current.path == browser.path
                    ) {
                        _state.update { state ->
                            val activeBrowser = state.browser ?: return@update state
                            state.copy(
                                browser =
                                    activeBrowser.copy(
                                        deletingPath = null,
                                        loading = true,
                                        error = null,
                                    ),
                            )
                        }
                        val listedGeneration = ++browserGeneration
                        browserJob?.cancel()
                        browserJob = scope.launch { loadEntries(listedGeneration, root.id, browser.path) }
                    }
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (exception: FilesApiException) {
                    applyDeleteFailure(generation, root.id, browser.path, exception.failure)
                } catch (_: Exception) {
                    applyDeleteFailure(
                        generation,
                        root.id,
                        browser.path,
                        FilesFailure(FilesFailureKind.InvalidResponse),
                    )
                }
            }
    }

    private fun applyDeleteFailure(
        generation: Int,
        rootId: String,
        path: String,
        failure: FilesFailure,
    ) {
        _state.update { state ->
            val current = state.browser
            val browser =
                if (generation == browserGeneration &&
                    current?.currentRoot?.id == rootId &&
                    current.path == path
                ) {
                    current.copy(deletingPath = null)
                } else {
                    current
                }
            state.copy(browser = browser, error = failure)
        }
    }

    private fun enqueuePendingUploads() {
        val browser = _state.value.browser ?: return
        if (browser.mode != BrowserMode.UploadDestination || browser.deletingPath != null) {
            return
        }
        val root = browser.currentRoot ?: return
        if (browser.pendingUploads.isEmpty() || !guardUsable()) {
            return
        }
        if (browser.maxUploadBytes <= 0 || browser.maxChunkBytes <= 0) {
            setError(FilesFailure(FilesFailureKind.InvalidResponse))
            return
        }
        if (browser.pendingUploads.any { it.sizeBytes > browser.maxUploadBytes }) {
            setError(FilesFailure(FilesFailureKind.TooLarge, "file_too_large"))
            return
        }

        val chunkBytes = minOf(FILES_DEFAULT_CHUNK_BYTES, browser.maxChunkBytes)
        val tasks =
            browser.pendingUploads.map { pendingFile ->
                UploadTask(
                    id = newId(),
                    uri = pendingFile.uri,
                    displayName = pendingFile.displayName,
                    sizeBytes = pendingFile.sizeBytes,
                    rootId = root.id,
                    rootName = root.name,
                    directoryPath = browser.path,
                    chunkBytes = chunkBytes,
                )
            }

        browserDeleteJob?.cancel()
        browserDeleteJob = null
        browserJob?.cancel()
        browserJob = null
        browserGeneration += 1
        _state.update {
            it.copy(
                uploads = it.uploads + tasks,
                browser = null,
                error = null,
            )
        }
        persistQueue()
        startQueueIfNeeded()
    }

    private fun startQueueIfNeeded() {
        if (queueJob?.isActive == true || !networkAvailable || !hasFilesPermission(pairing)) {
            return
        }
        if (_state.value.uploads.none { it.status == UploadTaskStatus.Queued }) {
            return
        }
        queueJob =
            scope.launch {
                try {
                    while (isActive) {
                        if (!networkAvailable || !hasFilesPermission(pairing)) {
                            break
                        }
                        val next = _state.value.uploads.firstOrNull { it.status == UploadTaskStatus.Queued } ?: break
                        activeTaskId = next.id
                        val taskJob = launch { processUpload(next.id) }
                        activeTaskJob = taskJob
                        taskJob.join()
                        activeTaskJob = null
                        activeTaskId = null
                    }
                } finally {
                    queueJob = null
                    activeTaskJob = null
                    activeTaskId = null
                }
            }
    }

    private fun retryUpload(id: String) {
        val task = findUpload(id) ?: return
        if (task.status != UploadTaskStatus.Paused && task.status != UploadTaskStatus.Failed) {
            return
        }
        updateUpload(id) { it.copy(status = UploadTaskStatus.Queued, failure = null) }
        persistQueue()
        startQueueIfNeeded()
    }

    private fun overwriteUpload(id: String) {
        val task = findUpload(id) ?: return
        if (task.status != UploadTaskStatus.Conflict) {
            return
        }
        updateUpload(id) {
            it.copy(
                overwrite = true,
                uploadId = null,
                transferredBytes = 0,
                status = UploadTaskStatus.Queued,
                failure = null,
            )
        }
        persistQueue()
        startQueueIfNeeded()
    }

    private fun removeUpload(id: String) {
        val task = findUpload(id) ?: return
        val activeJob = if (activeTaskId == id) activeTaskJob else null
        updateUploadList { tasks -> tasks.filterNot { it.id == id } }
        persistQueue()
        if (activeJob != null) {
            activeJob.cancel()
            scope.launch {
                activeJob.join()
                cancelRemoteUpload(task.uploadId)
            }
        } else {
            cancelRemoteUpload(task.uploadId)
        }
    }

    private fun cancelRemoteUpload(uploadId: String?) {
        if (uploadId.isNullOrBlank()) {
            return
        }
        val record = pairing ?: return
        if (!networkAvailable || !hasFilesPermission(record)) {
            return
        }
        scope.launch {
            try {
                withApi { api -> api.cancelUpload(uploadId) }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: FilesApiException) {
                if (exception.failure.kind != FilesFailureKind.Conflict &&
                    exception.failure.kind != FilesFailureKind.NotFound &&
                    exception.failure.kind != FilesFailureKind.Gone
                ) {
                    setError(exception.failure)
                }
            } catch (_: Exception) {
                setError(FilesFailure(FilesFailureKind.LocalStorage))
            }
            if (hasFilesPermission(pairing)) {
                refreshRecent()
            }
        }
    }

    private suspend fun processUpload(taskId: String) {
        if (!networkAvailable || !hasFilesPermission(pairing)) {
            return
        }
        try {
            withApi { api -> executeUpload(taskId, api) }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: FilesApiException) {
            handleUploadFailure(taskId, exception.failure)
        } catch (_: Exception) {
            handleUploadFailure(taskId, FilesFailure(FilesFailureKind.InvalidResponse))
        }
    }

    private suspend fun executeUpload(
        taskId: String,
        api: FilesApi,
    ) {
        var task = findUpload(taskId) ?: return

        if (task.sha256 == null) {
            updateUpload(taskId) { it.copy(status = UploadTaskStatus.Hashing, failure = null) }
            val sha256 = computeSha256(task.uri)
            updateUpload(taskId) { it.copy(sha256 = sha256) }
            persistQueue()
            task = findUpload(taskId) ?: return
        }

        task = reconcileSession(task, api)
        val reconciled = findUpload(taskId) ?: return
        if (reconciled.status == UploadTaskStatus.Conflict || reconciled.status == UploadTaskStatus.Failed) {
            return
        }
        task = reconciled

        val roots = api.roots()
        if (roots.roots.none { it.id == task.rootId } || task.sizeBytes > roots.maxUploadBytes) {
            throw FilesApiException(
                if (roots.roots.none { it.id == task.rootId }) {
                    FilesFailure(FilesFailureKind.NotFound, "file_root_not_found")
                } else {
                    FilesFailure(FilesFailureKind.TooLarge, "file_too_large")
                },
            )
        }
        val chunkBytes = minOf(FILES_DEFAULT_CHUNK_BYTES, roots.maxChunkBytes)
        if (chunkBytes <= 0) {
            throw FilesApiException(FilesFailure(FilesFailureKind.InvalidResponse))
        }
        if (task.chunkBytes != chunkBytes) {
            updateUpload(taskId) { it.copy(chunkBytes = chunkBytes) }
            task = task.copy(chunkBytes = chunkBytes)
        }

        if (task.uploadId == null) {
            val sha256 = task.sha256 ?: throw FilesApiException(FilesFailure(FilesFailureKind.InvalidResponse))
            val created =
                api.createUpload(
                    UploadCreate(
                        rootId = task.rootId,
                        path = task.targetPath,
                        sizeBytes = task.sizeBytes,
                        sha256 = sha256,
                        overwrite = task.overwrite,
                    ),
                )
            task =
                when (created.status) {
                    FileTransferStatus.Completed -> {
                        completeUpload(taskId)
                        return
                    }

                    FileTransferStatus.InProgress -> {
                        val next =
                            task.copy(
                                uploadId = created.id,
                                transferredBytes = created.transferredBytes,
                                status = UploadTaskStatus.Uploading,
                                failure = null,
                            )
                        updateUpload(taskId) { next }
                        persistQueue()
                        next
                    }

                    FileTransferStatus.Failed,
                    FileTransferStatus.Cancelled,
                    -> {
                        handleRemoteTerminal(taskId, created)
                        return
                    }
                }
        } else {
            task = task.copy(status = UploadTaskStatus.Uploading, failure = null)
            updateUpload(taskId) { task }
        }

        if (task.sizeBytes == 0L) {
            throw FilesApiException(FilesFailure(FilesFailureKind.InvalidResponse))
        }
        sendChunks(task, api)
    }

    private suspend fun reconcileSession(
        task: UploadTask,
        api: FilesApi,
    ): UploadTask {
        if (task.uploadId == null) {
            return task
        }
        val remote =
            try {
                api.getUpload(task.uploadId)
            } catch (exception: FilesApiException) {
                if (exception.failure.kind == FilesFailureKind.NotFound ||
                    exception.failure.kind == FilesFailureKind.Gone
                ) {
                    updateUpload(task.id) { it.copy(uploadId = null, transferredBytes = 0) }
                    return task.copy(uploadId = null, transferredBytes = 0)
                }
                throw exception
            }

        return when (remote.status) {
            FileTransferStatus.Completed -> {
                completeUpload(task.id)
                task.copy(status = UploadTaskStatus.Failed)
            }

            FileTransferStatus.InProgress -> {
                val updated =
                    task.copy(
                        uploadId = remote.id,
                        transferredBytes = remote.transferredBytes,
                        sha256 = remote.sha256 ?: task.sha256,
                        status = UploadTaskStatus.Uploading,
                        failure = null,
                    )
                updateUpload(task.id) { updated }
                updated
            }

            FileTransferStatus.Failed,
            FileTransferStatus.Cancelled,
            -> {
                handleRemoteTerminal(task.id, remote)
                task.copy(status = UploadTaskStatus.Failed)
            }
        }
    }

    private suspend fun computeSha256(uri: String): String {
        val input =
            try {
                fileStore.openInput(uri)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: Exception) {
                throw FilesApiException(FilesFailure(FilesFailureKind.LocalFile), exception)
            }

        try {
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(HASH_BUFFER_BYTES)
            withContext(ioDispatcher) {
                while (true) {
                    val read = input.read(buffer)
                    if (read == -1) {
                        break
                    }
                    if (read > 0) {
                        digest.update(buffer, 0, read)
                    }
                }
            }
            return digest.digest().joinToString("") { byte -> "%02x".format(byte) }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            throw FilesApiException(FilesFailure(FilesFailureKind.LocalFile), exception)
        } finally {
            withContext(NonCancellable + ioDispatcher) {
                try {
                    input.close()
                } catch (_: IOException) {
                    // El cierre del archivo local no debe ocultar el resultado del hash.
                }
            }
        }
    }

    private suspend fun sendChunks(
        task: UploadTask,
        api: FilesApi,
    ) {
        val uploadId = task.uploadId ?: return
        val input =
            try {
                fileStore.openInput(task.uri)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: Exception) {
                throw FilesApiException(FilesFailure(FilesFailureKind.LocalFile), exception)
            }

        try {
            skipInput(input, task.transferredBytes)
            var offset = task.transferredBytes
            while (offset < task.sizeBytes) {
                val chunkLength = minOf(task.chunkBytes.toLong(), task.sizeBytes - offset).toInt()
                val chunk = readChunk(input, chunkLength)
                val updated = api.uploadChunk(uploadId, offset, task.sizeBytes, chunk)
                when (updated.status) {
                    FileTransferStatus.Completed -> {
                        completeUpload(task.id)
                        return
                    }

                    FileTransferStatus.InProgress -> {
                        if (updated.transferredBytes <= offset) {
                            throw FilesApiException(FilesFailure(FilesFailureKind.InvalidResponse))
                        }
                        offset = updated.transferredBytes
                        updateUpload(task.id) {
                            it.copy(
                                uploadId = updated.id,
                                transferredBytes = offset,
                                status = UploadTaskStatus.Uploading,
                                failure = null,
                            )
                        }
                    }

                    FileTransferStatus.Failed,
                    FileTransferStatus.Cancelled,
                    -> {
                        handleRemoteTerminal(task.id, updated)
                        return
                    }
                }
            }
            throw FilesApiException(FilesFailure(FilesFailureKind.InvalidResponse))
        } finally {
            withContext(NonCancellable + ioDispatcher) {
                try {
                    input.close()
                } catch (_: IOException) {
                    // El cierre del archivo local no debe ocultar el resultado de la subida.
                }
            }
        }
    }

    private suspend fun skipInput(
        input: InputStream,
        count: Long,
    ) {
        if (count <= 0) {
            return
        }
        try {
            withContext(ioDispatcher) {
                var remaining = count
                val buffer = ByteArray(SKIP_BUFFER_BYTES)
                while (remaining > 0) {
                    val toRead = minOf(buffer.size.toLong(), remaining).toInt()
                    val read = input.read(buffer, 0, toRead)
                    if (read == -1) {
                        throw IOException("El archivo terminó antes de lo esperado.")
                    }
                    remaining -= read
                }
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            throw FilesApiException(FilesFailure(FilesFailureKind.LocalFile), exception)
        }
    }

    private suspend fun readChunk(
        input: InputStream,
        size: Int,
    ): ByteArray {
        try {
            return withContext(ioDispatcher) {
                val buffer = ByteArray(size)
                var offset = 0
                while (offset < size) {
                    val read = input.read(buffer, offset, size - offset)
                    if (read == -1) {
                        throw IOException("El archivo terminó antes de lo esperado.")
                    }
                    offset += read
                }
                buffer
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            throw FilesApiException(FilesFailure(FilesFailureKind.LocalFile), exception)
        }
    }

    private fun handleRemoteTerminal(
        taskId: String,
        remote: RemoteFileTransfer,
    ) {
        val failure =
            when (remote.errorCode) {
                "file_conflict" -> FilesFailure(FilesFailureKind.Conflict, "file_conflict")
                "hash_mismatch" -> FilesFailure(FilesFailureKind.HashMismatch, "hash_mismatch")
                else -> FilesFailure(FilesFailureKind.TransferFailed, remote.errorCode ?: "remote_failed")
            }
        val task = findUpload(taskId) ?: return
        val conflict = failure.kind == FilesFailureKind.Conflict && !task.overwrite
        updateUpload(taskId) {
            it.copy(
                status = if (conflict) UploadTaskStatus.Conflict else UploadTaskStatus.Failed,
                failure = failure,
                uploadId = null,
                transferredBytes = 0,
                sha256 = if (failure.kind == FilesFailureKind.HashMismatch) null else it.sha256,
            )
        }
        persistQueue()
    }

    private fun handleUploadFailure(
        taskId: String,
        failure: FilesFailure,
    ) {
        val task = findUpload(taskId) ?: return
        val fileConflict = failure.kind == FilesFailureKind.Conflict && failure.code == "file_conflict"
        val transient =
            failure.kind == FilesFailureKind.Network ||
                failure.kind == FilesFailureKind.SecureConnection ||
                failure.kind == FilesFailureKind.Unavailable ||
                failure.kind == FilesFailureKind.Server ||
                (failure.kind == FilesFailureKind.Conflict && failure.code == "upload_conflict")
        val hashMismatch = failure.kind == FilesFailureKind.HashMismatch
        val missingSession =
            failure.kind == FilesFailureKind.Gone ||
                (failure.kind == FilesFailureKind.NotFound && failure.code == "upload_not_found")
        val status =
            when {
                fileConflict && !task.overwrite -> UploadTaskStatus.Conflict
                transient -> UploadTaskStatus.Paused
                else -> UploadTaskStatus.Failed
            }
        val clearSession = fileConflict || hashMismatch || missingSession

        updateUpload(taskId) {
            it.copy(
                status = status,
                failure = failure,
                uploadId = if (clearSession) null else it.uploadId,
                transferredBytes = if (clearSession) 0 else it.transferredBytes,
                sha256 = if (hashMismatch) null else it.sha256,
            )
        }
        persistQueue()
    }

    private fun completeUpload(taskId: String) {
        if (findUpload(taskId) == null) {
            return
        }
        updateUploadList { tasks -> tasks.filterNot { it.id == taskId } }
        persistQueue()
        refreshRecent()
    }

    private fun startDownloads(entries: List<RemoteEntry>) {
        val browser = _state.value.browser ?: return
        if (browser.mode != BrowserMode.Download || browser.deletingPath != null) {
            return
        }
        val root = browser.currentRoot ?: return
        val files = entries.filter { it.kind == RemoteEntryKind.File }.distinctBy { it.path }
        if (files.isEmpty() || !guardUsable()) {
            return
        }

        val tasks =
            files.map { entry ->
                DownloadTask(
                    id = newId(),
                    rootId = root.id,
                    rootName = root.name,
                    remotePath = entry.path,
                    displayName = entry.name,
                    totalBytes = entry.sizeBytes,
                )
            }
        browserJob?.cancel()
        browserJob = null
        browserDeleteJob?.cancel()
        browserDeleteJob = null
        browserGeneration += 1
        _state.update { it.copy(downloads = it.downloads + tasks, browser = null, error = null) }
        tasks.forEach(::launchDownload)
    }

    private fun launchDownload(task: DownloadTask) {
        if (downloadJobs[task.id]?.isActive == true) {
            return
        }
        downloadJobs.remove(task.id)
        val job =
            scope.launch(start = CoroutineStart.LAZY) {
                try {
                    performDownload(task)
                } finally {
                    val finishedJob = coroutineContext[Job]
                    if (downloadJobs[task.id] == finishedJob) {
                        downloadJobs.remove(task.id)
                    }
                }
            }
        downloadJobs[task.id] = job
        job.start()
    }

    private fun retryDownload(id: String) {
        val task = findDownload(id) ?: return
        if (task.status != DownloadTaskStatus.Failed) {
            return
        }
        if (downloadJobs[id]?.isActive == true || !guardUsable()) {
            return
        }
        val retryTask = task.copy(status = DownloadTaskStatus.Starting, failure = null)
        updateDownload(id) {
            it.copy(status = DownloadTaskStatus.Starting, failure = null)
        }
        launchDownload(retryTask)
    }

    private fun dismissDownload(id: String) {
        val job = downloadJobs.remove(id)
        val temp = downloadPartialFiles.remove(id)
        _state.update { state ->
            state.copy(downloads = state.downloads.filterNot { task -> task.id == id })
        }
        if (job != null) {
            job.cancel()
            scope.launch {
                job.join()
                if (temp != null) {
                    deleteTemporaryFile(temp)
                }
            }
        } else if (temp != null) {
            scope.launch { deleteTemporaryFile(temp) }
        }
    }

    private suspend fun performDownload(task: DownloadTask) {
        val existingTemp =
            downloadPartialFiles[task.id]?.takeIf { file ->
                withContext(ioDispatcher) { file.exists() }
            }
        val tempFile =
            existingTemp
                ?: try {
                    fileStore.createPartialDownload(task.id).also { file ->
                        downloadPartialFiles[task.id] = file
                    }
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (_: Exception) {
                    markDownloadFailed(task.id, FilesFailure(FilesFailureKind.LocalStorage))
                    return
                }
        var restartedAfterRangeFailure = false

        while (true) {
            val offset = withContext(ioDispatcher) { if (tempFile.exists()) tempFile.length() else 0L }
            val sink = DownloadSink(task.id, tempFile)
            val failure =
                try {
                    withApi { api ->
                        api.download(task.rootId, task.remotePath, offset, sink)
                    }
                    sink.close()
                    null
                } catch (cancellation: CancellationException) {
                    closeDownloadSink(sink)
                    throw cancellation
                } catch (exception: FilesApiException) {
                    closeDownloadSink(sink)
                    exception.failure
                } catch (_: Exception) {
                    closeDownloadSink(sink)
                    FilesFailure(FilesFailureKind.InvalidResponse)
                }

            if (failure != null) {
                if (failure.kind == FilesFailureKind.RangeNotSatisfiable &&
                    offset > 0 &&
                    !restartedAfterRangeFailure
                ) {
                    restartedAfterRangeFailure = true
                    deleteTemporaryFile(tempFile)
                    updateDownload(task.id) {
                        it.copy(transferredBytes = 0, status = DownloadTaskStatus.Starting)
                    }
                    continue
                }
                markDownloadFailed(task.id, failure)
                return
            }

            val totalBytes = findDownload(task.id)?.totalBytes
            val fileLength = withContext(ioDispatcher) { if (tempFile.exists()) tempFile.length() else 0L }
            if (totalBytes != null && totalBytes != fileLength) {
                markDownloadFailed(task.id, FilesFailure(FilesFailureKind.InvalidResponse))
                return
            }

            try {
                val published =
                    downloadPublishMutex.withLock {
                        fileStore.publishDownload(tempFile, task.displayName)
                    }
                downloadPartialFiles.remove(task.id)
                deleteTemporaryFile(tempFile)
                updateDownload(task.id) {
                    it.copy(
                        status = DownloadTaskStatus.Completed,
                        transferredBytes = fileLength,
                        totalBytes = totalBytes ?: fileLength,
                        failure = null,
                        savedName = published.displayName,
                        publicDownloads = published.publicDownloads,
                    )
                }
                refreshRecent()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                markDownloadFailed(task.id, FilesFailure(FilesFailureKind.LocalStorage))
            }
            return
        }
    }

    private fun updateDownload(
        taskId: String,
        transform: (DownloadTask) -> DownloadTask,
    ) {
        _state.update { state ->
            val download = state.downloads.firstOrNull { task -> task.id == taskId }
            if (download == null) {
                state
            } else {
                state.copy(
                    downloads =
                        state.downloads.map { task ->
                            if (task.id == taskId) transform(task) else task
                        },
                )
            }
        }
    }

    private fun findDownload(id: String): DownloadTask? = _state.value.downloads.firstOrNull { task -> task.id == id }

    private fun markDownloadFailed(
        taskId: String,
        failure: FilesFailure,
    ) {
        updateDownload(taskId) {
            it.copy(
                status = DownloadTaskStatus.Failed,
                failure = failure,
            )
        }
    }

    private fun closeDownloadSink(sink: DownloadSink) {
        try {
            sink.close()
        } catch (_: IOException) {
            // Si la descarga ya falló, el error de cierre no cambia el resultado.
        }
    }

    private suspend fun deleteTemporaryFile(file: File) {
        try {
            fileStore.deleteFile(file)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            setError(FilesFailure(FilesFailureKind.LocalStorage))
        }
    }

    private fun updateUpload(
        taskId: String,
        transform: (UploadTask) -> UploadTask,
    ) {
        _state.update { state ->
            state.copy(
                uploads =
                    state.uploads.map { task ->
                        if (task.id == taskId) transform(task) else task
                    },
            )
        }
    }

    private fun updateUploadList(transform: (List<UploadTask>) -> List<UploadTask>) {
        _state.update { state -> state.copy(uploads = transform(state.uploads)) }
    }

    private fun findUpload(id: String): UploadTask? = _state.value.uploads.firstOrNull { it.id == id }

    private fun persistQueue() {
        val record = pairing ?: return
        if (!hasFilesPermission(record)) {
            return
        }
        scope.launch {
            persistenceMutex.withLock {
                val currentRecord = pairing ?: return@withLock
                if (currentRecord.deviceId != record.deviceId) {
                    return@withLock
                }
                try {
                    queueStore.save(currentRecord.deviceId, _state.value.uploads)
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (_: Exception) {
                    setError(FilesFailure(FilesFailureKind.LocalStorage))
                }
            }
        }
    }

    private suspend fun loadStoredQueue(
        record: PairingRecord,
        generation: Int,
    ) {
        val loaded =
            try {
                queueStore.load(record.deviceId)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                if (generation == pairingGeneration) {
                    setError(FilesFailure(FilesFailureKind.LocalStorage))
                }
                return
            }
        if (generation != pairingGeneration) {
            return
        }
        val normalized = loaded.map(::normalizeTask)
        _state.update { it.copy(uploads = normalized) }
        if (normalized != loaded) {
            persistQueue()
        }
        startQueueIfNeeded()
    }

    private fun normalizeTask(task: UploadTask): UploadTask =
        when (task.status) {
            UploadTaskStatus.Queued,
            UploadTaskStatus.Hashing,
            UploadTaskStatus.Uploading,
            UploadTaskStatus.Paused,
            -> task.copy(status = UploadTaskStatus.Queued, failure = null)

            UploadTaskStatus.Conflict,
            UploadTaskStatus.Failed,
            -> task
        }

    private suspend fun cleanupSession(
        clearQueueDeviceId: String?,
        generation: Int,
    ) {
        if (generation != pairingGeneration) {
            return
        }
        cleanupStep(generation) { fileStore.clearTemporaryDownloads() }
        if (generation != pairingGeneration) {
            return
        }
        if (clearQueueDeviceId != null) {
            cleanupStep(generation) { queueStore.clear(clearQueueDeviceId) }
        }
    }

    private suspend fun cleanupStep(
        generation: Int,
        block: suspend () -> Unit,
    ) {
        try {
            block()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            if (generation == pairingGeneration) {
                setError(FilesFailure(FilesFailureKind.LocalStorage))
            }
        }
    }

    private fun cancelActiveJobs() {
        historyJob?.cancel()
        historyJob = null
        historyMutationJob?.cancel()
        historyMutationJob = null
        browserJob?.cancel()
        browserJob = null
        browserDeleteJob?.cancel()
        browserDeleteJob = null
        prepareUploadJob?.cancel()
        prepareUploadJob = null
        activeTaskJob?.cancel()
        activeTaskJob = null
        queueJob?.cancel()
        queueJob = null
        activeTaskId = null
        downloadJobs.values.forEach { job -> job.cancel() }
        downloadJobs.clear()
        downloadPartialFiles.clear()
        browserGeneration += 1
    }

    private suspend fun <T> withApi(block: suspend (FilesApi) -> T): T {
        val record = pairing ?: throw FilesApiException(FilesFailure(FilesFailureKind.MissingPairing))
        if (!hasFilesPermission(record)) {
            throw FilesApiException(FilesFailure(FilesFailureKind.FilePermissionRequired))
        }
        val api = apiFactory(record)
        return try {
            block(api)
        } finally {
            withContext(NonCancellable + ioDispatcher) { api.close() }
        }
    }

    private fun guardUsable(): Boolean {
        val record = pairing
        val failure =
            when {
                record == null -> FilesFailure(FilesFailureKind.MissingPairing)
                !hasFilesPermission(record) -> FilesFailure(FilesFailureKind.FilePermissionRequired)
                !networkAvailable -> FilesFailure(FilesFailureKind.Network)
                else -> null
            }
        if (failure != null) {
            setError(failure)
            return false
        }
        return true
    }

    private fun hasFilesPermission(record: PairingRecord?): Boolean = record != null && "files" in record.permissions

    private fun setError(failure: FilesFailure) {
        _state.update { it.copy(error = failure) }
    }

    private fun parentPath(path: String): String {
        val separator = path.lastIndexOf('/')
        return if (separator <= 0) "" else path.substring(0, separator)
    }

    private inner class DownloadSink(
        private val taskId: String,
        private val file: File,
    ) : FilesDownloadSink {
        private var output: FileOutputStream? = null
        private var writtenBytes = 0L
        private var reportedBytes = 0L

        override fun onResponse(response: FilesDownloadResponse) {
            close()
            if (response.offset > 0 && (!file.exists() || file.length() != response.offset)) {
                throw IOException("El archivo parcial no coincide con la reanudación.")
            }
            output = FileOutputStream(file, response.offset > 0)
            writtenBytes = response.offset
            reportedBytes = writtenBytes
            updateDownload(taskId) {
                it.copy(
                    status = DownloadTaskStatus.Downloading,
                    transferredBytes = writtenBytes,
                    totalBytes = response.totalBytes ?: it.totalBytes,
                    failure = null,
                )
            }
        }

        override fun write(
            buffer: ByteArray,
            length: Int,
        ) {
            val stream = output ?: throw IOException("La descarga no tiene destino.")
            stream.write(buffer, 0, length)
            writtenBytes += length
            if (writtenBytes - reportedBytes >= PROGRESS_UPDATE_BYTES) {
                reportedBytes = writtenBytes
                updateDownload(taskId) {
                    it.copy(transferredBytes = writtenBytes)
                }
            }
        }

        fun close() {
            output?.close()
            output = null
        }
    }

    private companion object {
        const val HASH_BUFFER_BYTES = 64 * 1024
        const val SKIP_BUFFER_BYTES = 64 * 1024
        const val PROGRESS_UPDATE_BYTES = 256 * 1024
    }
}
