package io.github.antoniorb1913.controlpc.ui

import android.app.Application
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.dashboard.AndroidDashboardLayoutStore
import io.github.antoniorb1913.controlpc.dashboard.DashboardLayoutAction
import io.github.antoniorb1913.controlpc.dashboard.DashboardLayoutManager
import io.github.antoniorb1913.controlpc.dashboard.DashboardMapper
import io.github.antoniorb1913.controlpc.network.AgentTls
import io.github.antoniorb1913.controlpc.network.LocalNetworkPermission
import io.github.antoniorb1913.controlpc.pairing.AndroidPairingStore
import io.github.antoniorb1913.controlpc.pairing.DeviceNameValidator
import io.github.antoniorb1913.controlpc.pairing.PairingApi
import io.github.antoniorb1913.controlpc.pairing.PairingException
import io.github.antoniorb1913.controlpc.pairing.PairingQr
import io.github.antoniorb1913.controlpc.pairing.PairingQrError
import io.github.antoniorb1913.controlpc.pairing.PairingQrParser
import io.github.antoniorb1913.controlpc.pairing.PairingQrResult
import io.github.antoniorb1913.controlpc.pairing.PairingRecord
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

internal class MainViewModel(
    application: Application,
) : AndroidViewModel(application) {
    private val appContext: Application = application
    private val store = AndroidPairingStore(application)
    private val defaultDeviceName =
        DeviceNameValidator.normalize(Build.MODEL)
            ?: appContext.getString(R.string.default_device_name)
    private val _uiState =
        MutableStateFlow(
            ControlPcUiState(
                deviceName = defaultDeviceName,
                localNetworkPermissionGranted = LocalNetworkPermission.isGranted(application),
            ),
        )
    private val dashboardLayoutManager =
        DashboardLayoutManager(
            store = AndroidDashboardLayoutStore(application),
            scope = viewModelScope,
            onLayoutChanged = { layout -> _uiState.update { it.copy(dashboardLayout = layout) } },
            onLoaded = { _uiState.update { it.copy(dashboardLayoutLoaded = true) } },
            onLoadError = { showMessage(appContext.uiText(R.string.dashboard_load_error)) },
            onSaveError = { showMessage(appContext.uiText(R.string.dashboard_save_error)) },
        )
    private val discoveryController =
        DiscoveryController(appContext) { services, failed ->
            _uiState.update { it.copy(discoveredPcs = services, discoveryFailed = failed) }
        }
    private val telemetryController =
        TelemetryController { snapshot ->
            val dashboard = DashboardMapper.map(snapshot.telemetryData)
            val layout = dashboardLayoutManager.updateData(dashboard.groups, dashboard.volumes)
            _uiState.update {
                it.copy(
                    connection = snapshot.connection,
                    sensorCount = snapshot.sensorCount,
                    telemetryStatus = snapshot.telemetryStatus,
                    dashboardGroups = dashboard.groups,
                    dashboardVolumes = dashboard.volumes,
                    dashboardLayout = layout,
                )
            }
        }
    private var pairingJob: Job? = null
    private var unpairJob: Job? = null

    val uiState: StateFlow<ControlPcUiState> = _uiState.asStateFlow()

    init {
        dashboardLayoutManager.load()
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
            refreshLocalNetworkPermission()
        }
    }

    fun refreshLocalNetworkPermission() {
        val granted = LocalNetworkPermission.isGranted(appContext)
        _uiState.update { it.copy(localNetworkPermissionGranted = granted) }

        if (granted) {
            discoveryController.start()
            _uiState.value.pairing?.let(telemetryController::start)
        } else {
            discoveryController.stop()
            telemetryController.stop(clearConnectionState = true)
        }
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
                    withContext(Dispatchers.IO) { store.clear() }
                    telemetryController.stop(clearConnectionState = true)
                    _uiState.update {
                        it.copy(
                            pairing = null,
                            unpairInProgress = false,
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

    fun onDashboardAction(action: DashboardLayoutAction) {
        dashboardLayoutManager.handle(action)
    }

    override fun onCleared() {
        telemetryController.stop(clearConnectionState = false)
        discoveryController.stop()
    }

    private suspend fun pairWith(
        qr: PairingQr,
        deviceName: String,
    ) {
        try {
            val record = createPairingRecord(qr, deviceName)

            try {
                withContext(Dispatchers.IO) { store.save(record) }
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

            if (_uiState.value.localNetworkPermissionGranted) {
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

    private fun showMessage(message: String) {
        _uiState.update { it.copy(message = message) }
    }
}
