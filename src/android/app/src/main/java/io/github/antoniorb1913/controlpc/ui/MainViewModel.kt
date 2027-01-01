package io.github.antoniorb1913.controlpc.ui

import android.app.Application
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.alerts.AlertWatchController
import io.github.antoniorb1913.controlpc.alerts.AlertWatchError
import io.github.antoniorb1913.controlpc.alerts.AndroidAlertWatchStore
import io.github.antoniorb1913.controlpc.alerts.BatteryOptimizationAccess
import io.github.antoniorb1913.controlpc.cleanup.CleanupAction
import io.github.antoniorb1913.controlpc.cleanup.CleanupController
import io.github.antoniorb1913.controlpc.cleanup.CleanupUiState
import io.github.antoniorb1913.controlpc.cleanup.HttpCleanupApi
import io.github.antoniorb1913.controlpc.dashboard.DashboardMapper
import io.github.antoniorb1913.controlpc.discovery.DiscoveredPc
import io.github.antoniorb1913.controlpc.discovery.PairingRediscovery
import io.github.antoniorb1913.controlpc.files.AndroidTransferFileStore
import io.github.antoniorb1913.controlpc.files.AndroidTransferQueueStore
import io.github.antoniorb1913.controlpc.files.FilesController
import io.github.antoniorb1913.controlpc.files.FilesUiState
import io.github.antoniorb1913.controlpc.files.HttpFilesApi
import io.github.antoniorb1913.controlpc.files.TransferBackgroundSession
import io.github.antoniorb1913.controlpc.files.TransferForegroundService
import io.github.antoniorb1913.controlpc.files.TransfersAction
import io.github.antoniorb1913.controlpc.history.AndroidHistoryReportFileStore
import io.github.antoniorb1913.controlpc.history.CachingHistoryRepository
import io.github.antoniorb1913.controlpc.history.HistoryDatabase
import io.github.antoniorb1913.controlpc.history.HistoryReportController
import io.github.antoniorb1913.controlpc.history.HistoryReportRequest
import io.github.antoniorb1913.controlpc.history.HistoryReportUiState
import io.github.antoniorb1913.controlpc.history.HttpHistoryApi
import io.github.antoniorb1913.controlpc.history.RoomHistoryCache
import io.github.antoniorb1913.controlpc.monitoring.AndroidMonitoringProfileTransferStore
import io.github.antoniorb1913.controlpc.monitoring.AndroidMonitoringStore
import io.github.antoniorb1913.controlpc.monitoring.MonitoringAction
import io.github.antoniorb1913.controlpc.monitoring.MonitoringController
import io.github.antoniorb1913.controlpc.monitoring.MonitoringProfileImportResult
import io.github.antoniorb1913.controlpc.monitoring.MonitoringProfileTransferCodec
import io.github.antoniorb1913.controlpc.monitoring.MonitoringProfileTransferError
import io.github.antoniorb1913.controlpc.monitoring.MonitoringProfileTransferException
import io.github.antoniorb1913.controlpc.monitoring.MonitoringProfileTransferStore
import io.github.antoniorb1913.controlpc.monitoring.MonitoringUiState
import io.github.antoniorb1913.controlpc.monitoring.withMonitoringVolumeSensors
import io.github.antoniorb1913.controlpc.network.AgentTls
import io.github.antoniorb1913.controlpc.network.LocalNetworkPermission
import io.github.antoniorb1913.controlpc.network.NotificationAccess
import io.github.antoniorb1913.controlpc.pairing.AndroidPairingStore
import io.github.antoniorb1913.controlpc.pairing.DeviceNameValidator
import io.github.antoniorb1913.controlpc.pairing.HttpPairingEndpointVerifier
import io.github.antoniorb1913.controlpc.pairing.PairingApi
import io.github.antoniorb1913.controlpc.pairing.PairingException
import io.github.antoniorb1913.controlpc.pairing.PairingQr
import io.github.antoniorb1913.controlpc.pairing.PairingQrError
import io.github.antoniorb1913.controlpc.pairing.PairingQrParser
import io.github.antoniorb1913.controlpc.pairing.PairingQrResult
import io.github.antoniorb1913.controlpc.pairing.PairingRecord
import io.github.antoniorb1913.controlpc.telemetry.TelemetryConnectionState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException

@Suppress("TooManyFunctions")
internal class MainViewModel(
    application: Application,
) : AndroidViewModel(application) {
    private val appContext: Application = application
    private val store = AndroidPairingStore(application)
    private val pairingStoreMutex = Mutex()
    private val alertWatchStore = AndroidAlertWatchStore(application)
    private val displaySettingsStore = DisplaySettingsStore(application)
    private var alertWatchObserver: AutoCloseable? = null
    private val defaultDeviceName =
        DeviceNameValidator.normalize(Build.MODEL)
            ?: appContext.getString(R.string.default_device_name)
    private val _uiState =
        MutableStateFlow(
            ControlPcUiState(
                deviceName = defaultDeviceName,
                localNetworkPermissionGranted = LocalNetworkPermission.isGranted(application),
                notificationsEnabled = NotificationAccess.canNotify(application),
                alertWatchEnabled = alertWatchStore.isEnabled(),
                alertWatchError = alertWatchStore.readError(),
                batteryOptimizationIgnored = BatteryOptimizationAccess.isIgnoring(application),
                showSystemBars = displaySettingsStore.showSystemBars(),
                keepScreenOn = displaySettingsStore.keepScreenOn(),
            ),
        )
    private val monitoringProfileTransferStore: MonitoringProfileTransferStore =
        AndroidMonitoringProfileTransferStore(appContext)
    private val pairingRediscovery =
        PairingRediscovery(
            scope = viewModelScope,
            verifier = HttpPairingEndpointVerifier(),
            onVerified = ::adoptRediscoveredEndpoint,
        )
    private val discoveryController =
        DiscoveryController(appContext) { services, failed ->
            _uiState.update { it.copy(discoveredPcs = services, discoveryFailed = failed) }
            pairingRediscovery.onDiscovered(_uiState.value.pairing, services)
        }
    private val monitoringController =
        MonitoringController(
            store = AndroidMonitoringStore(application),
            scope = viewModelScope,
            onLoadError = { showMessage(appContext.uiText(R.string.monitoring_load_error)) },
            onSaveError = { showMessage(appContext.uiText(R.string.monitoring_save_error)) },
        )
    private val historyRepository =
        CachingHistoryRepository(
            apiFactory = { record ->
                HttpHistoryApi(
                    client = AgentTls.createHttpClient(record.fingerprint),
                    host = record.host,
                    port = record.port,
                    token = record.token,
                )
            },
            cache = RoomHistoryCache(HistoryDatabase.getInstance(application)),
        )
    private val historyReportController =
        HistoryReportController(
            repository = historyRepository,
            renderer = AndroidHistoryReportRenderer(application),
            fileStore = AndroidHistoryReportFileStore(application),
            scope = viewModelScope,
        )
    private val filesController =
        FilesController(
            scope = viewModelScope,
            apiFactory = { record ->
                HttpFilesApi(
                    client = AgentTls.createTransferHttpClient(record.fingerprint),
                    host = record.host,
                    port = record.port,
                    token = record.token,
                )
            },
            fileStore = AndroidTransferFileStore(application),
            queueStore = AndroidTransferQueueStore(application),
        )
    private val transferForegroundNotifier =
        TransferForegroundNotifier(
            publishContent = TransferBackgroundSession::publish,
            startService = { TransferForegroundService.start(appContext) },
            stopService = { TransferForegroundService.stop(appContext) },
        )
    private val cleanupController =
        CleanupController(
            scope = viewModelScope,
            apiFactory = { record ->
                HttpCleanupApi(
                    client = AgentTls.createCleanupHttpClient(record.fingerprint),
                    host = record.host,
                    port = record.port,
                    token = record.token,
                )
            },
        )
    private val telemetryController =
        TelemetryController(
            onUpdate = { snapshot ->
                val telemetryData = snapshot.telemetryData
                val dashboard = DashboardMapper.map(telemetryData)
                _uiState.update {
                    it.copy(
                        connection = snapshot.connection,
                        sensorCount = snapshot.sensorCount,
                        telemetryStatus = snapshot.telemetryStatus,
                        dashboardGroups = dashboard.groups,
                        dashboardVolumes = dashboard.volumes,
                        telemetryData = telemetryData?.withMonitoringVolumeSensors(),
                        lastTelemetryReceivedAtElapsedMillis = snapshot.lastTelemetryReceivedAtElapsedMillis,
                    )
                }
                if (
                    snapshot.connection is TelemetryConnectionState.Reconnecting &&
                    snapshot.connection.attempt == 1
                ) {
                    discoveryController.refresh()
                }
            },
            onSample = { data ->
                monitoringController.recordSample(data.withMonitoringVolumeSensors(), SystemClock.elapsedRealtime())
            },
        )
    private var pairingJob: Job? = null
    private var unpairJob: Job? = null
    private var monitoringTransferJob: Job? = null

    val uiState: StateFlow<ControlPcUiState> = _uiState.asStateFlow()
    val monitoringState: StateFlow<MonitoringUiState> = monitoringController.state
    val historyReportState: StateFlow<HistoryReportUiState> = historyReportController.state
    val filesState: StateFlow<FilesUiState> = filesController.state
    val cleanupState: StateFlow<CleanupUiState> = cleanupController.state

    init {
        filesController.setNetworkAvailable(LocalNetworkPermission.isGranted(appContext))
        cleanupController.setNetworkAvailable(LocalNetworkPermission.isGranted(appContext))
        alertWatchObserver = alertWatchStore.observeUiChanges { refreshAlertWatchState() }
        observeTransferForeground()
        monitoringController.load()
        viewModelScope.launch {
            val record =
                try {
                    withContext(Dispatchers.IO) { store.load() }
                } catch (exception: CancellationException) {
                    throw exception
                } catch (_: Exception) {
                    _uiState.update {
                        it.copy(
                            loaded = true,
                            message = appContext.uiText(R.string.pairing_load_error),
                        )
                    }
                    refreshLocalNetworkPermission()
                    return@launch
                }

            _uiState.update { state ->
                state.copy(
                    loaded = true,
                    pairing = record,
                    deviceName = record?.deviceName ?: state.deviceName,
                )
            }
            filesController.setPairing(record)
            cleanupController.setPairing(record)
            refreshLocalNetworkPermission()
        }
    }

    fun refreshLocalNetworkPermission() {
        val granted = LocalNetworkPermission.isGranted(appContext)
        _uiState.update { it.copy(localNetworkPermissionGranted = granted) }
        filesController.setNetworkAvailable(granted)
        cleanupController.setNetworkAvailable(granted)

        if (granted) {
            if (_uiState.value.pairing != null) {
                discoveryController.refresh()
            } else {
                discoveryController.start()
            }
            _uiState.value.pairing?.let(telemetryController::start)
        } else {
            pairingRediscovery.cancel()
            discoveryController.stop()
            telemetryController.stop(clearConnectionState = true)
            monitoringController.clearHistory()
        }
    }

    fun refreshAlertWatchState() {
        _uiState.update { state ->
            state.copy(
                notificationsEnabled = NotificationAccess.canNotify(appContext),
                alertWatchEnabled = alertWatchStore.isEnabled(),
                alertWatchError = alertWatchStore.readError(),
                batteryOptimizationIgnored = BatteryOptimizationAccess.isIgnoring(appContext),
            )
        }
    }

    fun setShowSystemBars(show: Boolean) {
        displaySettingsStore.setShowSystemBars(show)
        _uiState.update { it.copy(showSystemBars = show) }
    }

    fun setKeepScreenOn(keep: Boolean) {
        displaySettingsStore.setKeepScreenOn(keep)
        _uiState.update { it.copy(keepScreenOn = keep) }
    }

    fun ensureAlertWatchRunning() {
        if (alertWatchStore.isEnabled()) {
            AlertWatchController.ensureRunning(appContext)
        }

        refreshAlertWatchState()
    }

    fun setAlertWatchEnabled(enabled: Boolean) {
        if (enabled) {
            val state = _uiState.value
            val pairing = state.pairing
            val error =
                when {
                    pairing == null -> AlertWatchError.MissingPairing
                    "monitor" !in pairing.permissions -> AlertWatchError.MissingMonitorPermission
                    !NotificationAccess.canNotify(appContext) -> AlertWatchError.NotificationsDisabled
                    !state.localNetworkPermissionGranted -> AlertWatchError.LocalNetworkPermission
                    else -> null
                }

            if (error != null) {
                alertWatchStore.setError(error)
                refreshAlertWatchState()
                return
            }

            AlertWatchController.start(appContext)
        } else {
            AlertWatchController.stop(appContext)
        }

        refreshAlertWatchState()
    }

    fun updateDeviceName(value: String) {
        if (_uiState.value.pairing != null || _uiState.value.pairingInProgress) {
            return
        }

        _uiState.update { it.copy(deviceName = value, message = null) }
    }

    fun onQrScanned(raw: String) {
        if (pairingJob?.isActive == true || _uiState.value.pairing != null) {
            return
        }

        val parseResult = PairingQrParser.parse(raw)
        val qr = (parseResult as? PairingQrResult.Valid)?.payload
        val qrError = (parseResult as? PairingQrResult.Invalid)?.error ?: PairingQrError.Malformed
        val deviceName = DeviceNameValidator.normalize(_uiState.value.deviceName)
        val localPermission = _uiState.value.localNetworkPermissionGranted

        when {
            !localPermission -> showMessage(appContext.uiText(R.string.local_network_required))
            qr == null -> showMessage(appContext.qrErrorMessage(qrError))
            deviceName == null -> showMessage(appContext.uiText(R.string.device_name_invalid))
            else -> {
                _uiState.update {
                    it.copy(
                        pairingInProgress = true,
                        message = null,
                        deviceName = deviceName,
                    )
                }
                pairingJob =
                    viewModelScope.launch {
                        pairWith(qr, deviceName)
                    }
            }
        }
    }

    fun unpair() {
        if (unpairJob?.isActive == true) {
            return
        }

        _uiState.update { it.copy(unpairInProgress = true, message = null) }
        unpairJob =
            viewModelScope.launch {
                try {
                    pairingRediscovery.cancel()
                    AlertWatchController.stop(appContext)
                    pairingStoreMutex.withLock { store.clear() }
                    filesController.setPairing(null)
                    cleanupController.setPairing(null)
                    historyReportController.reset()
                    var historyCacheClearFailed = false
                    try {
                        withContext(Dispatchers.IO) { historyRepository.clear() }
                    } catch (exception: CancellationException) {
                        throw exception
                    } catch (_: Exception) {
                        historyCacheClearFailed = true
                    }
                    telemetryController.stop(clearConnectionState = true)
                    _uiState.update {
                        it.copy(
                            pairing = null,
                            unpairInProgress = false,
                            alertWatchEnabled = false,
                            alertWatchError = null,
                            message =
                                if (historyCacheClearFailed) {
                                    appContext.uiText(R.string.history_cache_clear_error)
                                } else {
                                    null
                                },
                        )
                    }
                } catch (exception: CancellationException) {
                    throw exception
                } catch (_: Exception) {
                    _uiState.update {
                        it.copy(
                            unpairInProgress = false,
                            message = appContext.uiText(R.string.unpair_error),
                        )
                    }
                } finally {
                    unpairJob = null
                    _uiState.update {
                        if (it.unpairInProgress) it.copy(unpairInProgress = false) else it
                    }
                }
            }
    }

    fun reportCameraUnavailable() {
        showMessage(appContext.uiText(R.string.camera_unavailable))
    }

    fun dismissMessage() {
        _uiState.update { it.copy(message = null) }
    }

    fun onMonitoringAction(action: MonitoringAction) {
        monitoringController.handle(action)
    }

    fun exportMonitoringProfiles(uri: Uri) {
        if (monitoringTransferJob?.isActive == true) {
            return
        }

        val profiles = monitoringController.profilesForExport()
        if (profiles == null) {
            showMessage(appContext.uiText(R.string.monitoring_export_error))
            return
        }

        monitoringTransferJob =
            viewModelScope.launch {
                try {
                    val contents = MonitoringProfileTransferCodec.encode(profiles)
                    monitoringProfileTransferStore.write(uri, contents)
                    showMessage(appContext.uiText(R.string.monitoring_export_success))
                } catch (exception: CancellationException) {
                    throw exception
                } catch (_: Exception) {
                    showMessage(appContext.uiText(R.string.monitoring_export_error))
                }
            }
    }

    fun importMonitoringProfiles(uri: Uri) {
        if (monitoringTransferJob?.isActive == true) {
            return
        }

        monitoringTransferJob =
            viewModelScope.launch {
                try {
                    val contents = monitoringProfileTransferStore.read(uri)
                    val profiles = MonitoringProfileTransferCodec.decode(contents)

                    when (val result = monitoringController.importProfiles(profiles)) {
                        is MonitoringProfileImportResult.Imported ->
                            showMessage(
                                appContext.getString(R.string.monitoring_import_success, result.count),
                            )

                        MonitoringProfileImportResult.LimitReached ->
                            showMessage(appContext.uiText(R.string.monitoring_import_limit))

                        MonitoringProfileImportResult.Invalid ->
                            showMessage(appContext.uiText(R.string.monitoring_import_invalid))

                        MonitoringProfileImportResult.NotReady ->
                            showMessage(appContext.uiText(R.string.monitoring_import_error))
                    }
                } catch (exception: MonitoringProfileTransferException) {
                    val messageResource =
                        when (exception.reason) {
                            MonitoringProfileTransferError.InvalidFile ->
                                R.string.monitoring_import_invalid

                            MonitoringProfileTransferError.UnsupportedVersion ->
                                R.string.monitoring_import_version
                        }
                    showMessage(appContext.uiText(messageResource))
                } catch (exception: CancellationException) {
                    throw exception
                } catch (_: Exception) {
                    showMessage(appContext.uiText(R.string.monitoring_import_error))
                }
            }
    }

    fun onTransfersAction(action: TransfersAction) {
        filesController.handle(action)
    }

    fun onCleanupAction(action: CleanupAction) {
        cleanupController.handle(action)
    }

    private fun observeTransferForeground() {
        viewModelScope.launch {
            filesState.collect { state -> transferForegroundNotifier.onState(state) }
        }
        viewModelScope.launch {
            TransferBackgroundSession.cancelRequests.collect {
                cancelActiveTransferFromNotification()
            }
        }
    }

    private fun cancelActiveTransferFromNotification() {
        when (val active = filesState.value.primaryActiveTransfer()) {
            is ActiveTransfer.Upload -> {
                filesController.handle(TransfersAction.RemoveUpload(active.task.id))
            }

            is ActiveTransfer.Download -> {
                filesController.handle(TransfersAction.DismissDownload(active.task.id))
            }

            null -> transferForegroundNotifier.stop()
        }
    }

    fun generateHistoryReport(request: HistoryReportRequest) {
        historyReportController.generate(_uiState.value.pairing, request)
    }

    fun resetHistoryReport() {
        historyReportController.reset()
    }

    override fun onCleared() {
        alertWatchObserver?.close()
        alertWatchObserver = null
        transferForegroundNotifier.stop()
        telemetryController.stop(clearConnectionState = false)
        pairingRediscovery.cancel()
        discoveryController.stop()
    }

    private suspend fun pairWith(
        qr: PairingQr,
        deviceName: String,
    ) {
        try {
            val record = createPairingRecord(qr, deviceName)

            try {
                pairingStoreMutex.withLock { store.save(record) }
            } catch (_: IOException) {
                _uiState.update {
                    it.copy(
                        pairingInProgress = false,
                        message = appContext.uiText(R.string.pairing_error_save),
                    )
                }
                return
            }

            _uiState.update {
                it.copy(
                    pairing = record,
                    pairingInProgress = false,
                    message = null,
                )
            }
            filesController.setPairing(record)
            cleanupController.setPairing(record)

            if (_uiState.value.localNetworkPermissionGranted) {
                pairingRediscovery.onDiscovered(record, _uiState.value.discoveredPcs)
                monitoringController.clearHistory()
                telemetryController.start(record)
            }
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: PairingException) {
            _uiState.update {
                it.copy(
                    pairingInProgress = false,
                    message = appContext.pairingErrorMessage(exception),
                )
            }
        } catch (_: Exception) {
            _uiState.update {
                it.copy(
                    pairingInProgress = false,
                    message = appContext.uiText(R.string.pairing_error_unexpected),
                )
            }
        } finally {
            pairingJob = null
            _uiState.update {
                if (it.pairingInProgress) it.copy(pairingInProgress = false) else it
            }
        }
    }

    private suspend fun createPairingRecord(
        qr: PairingQr,
        deviceName: String,
    ): PairingRecord {
        val credentials =
            PairingApi(
                client = AgentTls.createHttpClient(qr.fingerprint),
                host = qr.host,
                port = qr.port,
            ).completePairing(
                pairingId = qr.pairingId,
                pairingCode = qr.pairingCode,
                deviceName = deviceName,
            )

        return PairingRecord(
            host = qr.host,
            port = qr.port,
            fingerprint = qr.fingerprint,
            pcName = qr.pcName,
            deviceId = credentials.deviceId,
            deviceName = deviceName,
            token = credentials.token,
            permissions = credentials.permissions,
        )
    }

    private suspend fun adoptRediscoveredEndpoint(
        pairing: PairingRecord,
        candidate: DiscoveredPc,
    ): Boolean =
        pairingStoreMutex.withLock {
            val state = _uiState.value
            val canAdopt =
                state.pairing == pairing &&
                    state.localNetworkPermissionGranted &&
                    !state.pairingInProgress &&
                    !state.unpairInProgress

            if (!canAdopt) {
                return@withLock false
            }

            val updated = pairing.copy(host = candidate.host, port = candidate.port)

            try {
                store.save(updated)
            } catch (_: IOException) {
                showMessage(appContext.uiText(R.string.pairing_endpoint_save_error))
                return@withLock false
            }

            _uiState.update { it.copy(pairing = updated) }
            filesController.setPairing(updated)
            cleanupController.setPairing(updated)
            telemetryController.start(updated)
            true
        }

    private fun showMessage(message: String) {
        _uiState.update { it.copy(message = message) }
    }
}
