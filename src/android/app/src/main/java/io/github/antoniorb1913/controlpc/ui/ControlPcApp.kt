@file:Suppress("TooManyFunctions")

package io.github.antoniorb1913.controlpc.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.antoniorb1913.controlpc.alerts.BatteryOptimizationAccess
import io.github.antoniorb1913.controlpc.cleanup.CleanupAction
import io.github.antoniorb1913.controlpc.cleanup.CleanupUiState
import io.github.antoniorb1913.controlpc.files.FilesUiState
import io.github.antoniorb1913.controlpc.files.TransfersAction
import io.github.antoniorb1913.controlpc.monitoring.MONITORING_PROFILE_TRANSFER_FILE_NAME
import io.github.antoniorb1913.controlpc.monitoring.MONITORING_PROFILE_TRANSFER_MIME_TYPE
import io.github.antoniorb1913.controlpc.monitoring.MonitoringUiState
import io.github.antoniorb1913.controlpc.network.LocalNetworkPermission
import io.github.antoniorb1913.controlpc.network.NotificationAccess
import io.github.antoniorb1913.controlpc.network.hasCameraPermission

@Composable
internal fun ControlPcApp(viewModel: MainViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showScanner by rememberSaveable { mutableStateOf(false) }
    var cameraPermissionDenied by rememberSaveable { mutableStateOf(false) }
    val requestQrScan =
        rememberQrScanRequest(
            onReady = {
                cameraPermissionDenied = false
                showScanner = true
            },
            onDenied = { cameraPermissionDenied = true },
        )
    val requestLocalNetwork =
        rememberLocalNetworkPermissionRequest(
            onResult = viewModel::refreshLocalNetworkPermission,
        )
    val requestNotifications =
        rememberNotificationAccessRequest(
            onResult = viewModel::refreshAlertWatchState,
        )

    ObserveAppResume {
        viewModel.refreshLocalNetworkPermission()
        viewModel.refreshAlertWatchState()
        viewModel.ensureAlertWatchRunning()

        if (hasCameraPermission(context)) {
            cameraPermissionDenied = false
        }
    }

    BackHandler(enabled = showScanner) {
        showScanner = false
    }

    if (showScanner) {
        QrScannerContent(
            viewModel = viewModel,
            onClose = { showScanner = false },
        )
        return
    }

    if (state.pairing == null) {
        ControlPcHomeScreen(
            viewModel = viewModel,
            state = state,
            cameraPermissionDenied = cameraPermissionDenied,
            requestQrScan = requestQrScan,
            requestLocalNetwork = requestLocalNetwork,
        )
    } else {
        PairedNavigation(
            viewModel = viewModel,
            state = state,
            cameraPermissionDenied = cameraPermissionDenied,
            requestQrScan = requestQrScan,
            requestLocalNetwork = requestLocalNetwork,
            requestNotifications = requestNotifications,
        )
    }
}

@Suppress("LongMethod")
@Composable
private fun PairedNavigation(
    viewModel: MainViewModel,
    state: ControlPcUiState,
    cameraPermissionDenied: Boolean,
    requestQrScan: () -> Unit,
    requestLocalNetwork: () -> Unit,
    requestNotifications: () -> Unit,
) {
    var destinationName by rememberSaveable { mutableStateOf(PairedDestination.Dashboard.name) }
    val destination =
        PairedDestination.entries.firstOrNull { it.name == destinationName }
            ?: PairedDestination.Dashboard
    val context = LocalContext.current
    val monitoringState by viewModel.monitoringState.collectAsStateWithLifecycle()
    val filesState by viewModel.filesState.collectAsStateWithLifecycle()
    val cleanupState by viewModel.cleanupState.collectAsStateWithLifecycle()

    LaunchedEffect(state.pairing?.deviceId) {
        destinationName = PairedDestination.Dashboard.name
    }

    BackHandler(enabled = destination != PairedDestination.Dashboard) {
        destinationName = destination.parent().name
    }

    when (destination) {
        PairedDestination.Dashboard -> {
            PairedDashboardDestination(
                state = state,
                viewModel = viewModel,
                onNavigate = { target -> destinationName = target.name },
                onRequestLocalNetwork = requestLocalNetwork,
                onOpenAppSettings = { openAppSettings(context) },
            )
        }

        PairedDestination.Monitoring -> {
            PairedMonitoringDestination(
                state = state,
                monitoringState = monitoringState,
                viewModel = viewModel,
                onBack = { destinationName = PairedDestination.Dashboard.name },
                onOpenHistory = { destinationName = PairedDestination.History.name },
            )
        }

        PairedDestination.History -> {
            PairedHistoryDestination(
                state = state,
                viewModel = viewModel,
                onBack = { destinationName = PairedDestination.Monitoring.name },
            )
        }

        PairedDestination.Transfers -> {
            PairedTransfersDestination(
                filesState = filesState,
                viewModel = viewModel,
                onRequestLocalNetwork = requestLocalNetwork,
                onBack = { destinationName = PairedDestination.Dashboard.name },
            )
        }

        PairedDestination.Cleanup -> {
            PairedCleanupDestination(
                cleanupState = cleanupState,
                viewModel = viewModel,
                onRequestLocalNetwork = requestLocalNetwork,
                onBack = { destinationName = PairedDestination.Dashboard.name },
            )
        }

        PairedDestination.Settings -> {
            SettingsScreen(
                state = state,
                onBack = { destinationName = PairedDestination.Dashboard.name },
                onOpenConnection = { destinationName = PairedDestination.Connection.name },
                onOpenAndroidSettings = { openAppSettings(context) },
                onOpenBatterySettings = { openBatteryOptimizationSettings(context) },
                onAlertWatchToggle = viewModel::setAlertWatchEnabled,
                onRequestNotifications = requestNotifications,
                onShowSystemBarsToggle = viewModel::setShowSystemBars,
                onKeepScreenOnToggle = viewModel::setKeepScreenOn,
            )
        }

        PairedDestination.Connection -> {
            ControlPcHomeScreen(
                viewModel = viewModel,
                state = state,
                cameraPermissionDenied = cameraPermissionDenied,
                requestQrScan = requestQrScan,
                requestLocalNetwork = requestLocalNetwork,
                onBack = { destinationName = PairedDestination.Settings.name },
            )
        }
    }
}

@Composable
private fun PairedHistoryDestination(
    state: ControlPcUiState,
    viewModel: MainViewModel,
    onBack: () -> Unit,
) {
    val reportState by viewModel.historyReportState.collectAsStateWithLifecycle()
    HistoryReportScreen(
        sensors = state.telemetryData?.sensors.orEmpty(),
        reportState = reportState,
        onBack = onBack,
        onGenerate = viewModel::generateHistoryReport,
        onResetReport = viewModel::resetHistoryReport,
    )
}

@Composable
private fun PairedDashboardDestination(
    state: ControlPcUiState,
    viewModel: MainViewModel,
    onNavigate: (PairedDestination) -> Unit,
    onRequestLocalNetwork: () -> Unit,
    onOpenAppSettings: () -> Unit,
) {
    DashboardScreen(
        state = state,
        onOpenMonitoring = { onNavigate(PairedDestination.Monitoring) },
        onOpenTransfers = { onNavigate(PairedDestination.Transfers) },
        onOpenCleanup = { onNavigate(PairedDestination.Cleanup) },
        onOpenSettings = { onNavigate(PairedDestination.Settings) },
        onRequestLocalNetwork = onRequestLocalNetwork,
        onOpenAppSettings = onOpenAppSettings,
        onDismissMessage = viewModel::dismissMessage,
    )
}

@Composable
private fun PairedCleanupDestination(
    cleanupState: CleanupUiState,
    viewModel: MainViewModel,
    onRequestLocalNetwork: () -> Unit,
    onBack: () -> Unit,
) {
    LaunchedEffect(
        cleanupState.hasCleanupPermission,
        cleanupState.networkAvailable,
    ) {
        if (cleanupState.hasCleanupPermission && cleanupState.networkAvailable) {
            viewModel.onCleanupAction(CleanupAction.Refresh)
        }
    }

    CleanupScreen(
        state = cleanupState,
        onAction = viewModel::onCleanupAction,
        onRequestLocalNetwork = onRequestLocalNetwork,
        onBack = onBack,
    )
}

@Composable
private fun PairedTransfersDestination(
    filesState: FilesUiState,
    viewModel: MainViewModel,
    onRequestLocalNetwork: () -> Unit,
    onBack: () -> Unit,
) {
    val filePicker =
        rememberLauncherForActivityResult(
            ActivityResultContracts.OpenMultipleDocuments(),
        ) { uris ->
            if (uris.isNotEmpty()) {
                viewModel.onTransfersAction(
                    TransfersAction.PrepareUpload(uris.map { uri -> uri.toString() }),
                )
            }
        }

    TransfersScreen(
        state = filesState,
        onAction = viewModel::onTransfersAction,
        onPickFiles = {
            if (filesState.hasFilesPermission && filesState.networkAvailable) {
                filePicker.launch(arrayOf("*/*"))
            }
        },
        onRequestLocalNetwork = onRequestLocalNetwork,
        onBack = onBack,
    )
}

@Composable
private fun PairedMonitoringDestination(
    state: ControlPcUiState,
    monitoringState: MonitoringUiState,
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onOpenHistory: () -> Unit,
) {
    val exportProfiles =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument(MONITORING_PROFILE_TRANSFER_MIME_TYPE),
        ) { uri ->
            if (uri != null) {
                viewModel.exportMonitoringProfiles(uri)
            }
        }
    val importProfiles =
        rememberLauncherForActivityResult(
            ActivityResultContracts.OpenDocument(),
        ) { uri ->
            if (uri != null) {
                viewModel.importMonitoringProfiles(uri)
            }
        }

    MonitoringScreen(
        state = state,
        monitoringState = monitoringState,
        onAction = viewModel::onMonitoringAction,
        onBack = onBack,
        onDismissMessage = viewModel::dismissMessage,
        onOpenHistory = onOpenHistory,
        onExportProfiles = {
            exportProfiles.launch(MONITORING_PROFILE_TRANSFER_FILE_NAME)
        },
        onImportProfiles = {
            importProfiles.launch(
                arrayOf(MONITORING_PROFILE_TRANSFER_MIME_TYPE, "text/plain"),
            )
        },
    )
}

@Composable
private fun ControlPcHomeScreen(
    viewModel: MainViewModel,
    state: ControlPcUiState,
    cameraPermissionDenied: Boolean,
    requestQrScan: () -> Unit,
    requestLocalNetwork: () -> Unit,
    onBack: (() -> Unit)? = null,
) {
    val context = LocalContext.current

    ControlPcHome(
        state = state,
        cameraPermissionDenied = cameraPermissionDenied,
        onDeviceNameChange = viewModel::updateDeviceName,
        onScanQr = requestQrScan,
        onRequestLocalNetwork = requestLocalNetwork,
        onOpenSettings = { openAppSettings(context) },
        onUnpair = viewModel::unpair,
        onDismissMessage = viewModel::dismissMessage,
        onBack = onBack,
    )
}

@Composable
private fun QrScannerContent(
    viewModel: MainViewModel,
    onClose: () -> Unit,
) {
    QrScannerScreen(
        onQrScanned = { content ->
            onClose()
            viewModel.onQrScanned(content)
        },
        onCancel = onClose,
        onCameraError = {
            onClose()
            viewModel.reportCameraUnavailable()
        },
    )
}

private enum class PairedDestination {
    Dashboard,
    Monitoring,
    History,
    Transfers,
    Cleanup,
    Settings,
    Connection,
    ;

    fun parent(): PairedDestination =
        when (this) {
            History -> Monitoring
            Connection -> Settings
            else -> Dashboard
        }
}

@Composable
private fun rememberQrScanRequest(
    onReady: () -> Unit,
    onDenied: () -> Unit,
): () -> Unit {
    val context = LocalContext.current
    val currentOnReady by rememberUpdatedState(onReady)
    val currentOnDenied by rememberUpdatedState(onDenied)
    val launcher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission(),
        ) { granted ->
            if (granted) {
                currentOnReady()
            } else {
                currentOnDenied()
            }
        }

    return {
        if (hasCameraPermission(context)) {
            currentOnReady()
        } else {
            launcher.launch(Manifest.permission.CAMERA)
        }
    }
}

@Composable
private fun rememberLocalNetworkPermissionRequest(onResult: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val currentOnResult by rememberUpdatedState(onResult)
    val launcher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission(),
        ) {
            currentOnResult()
        }

    return {
        if (LocalNetworkPermission.requiresRuntimePermission &&
            !LocalNetworkPermission.isGranted(context)
        ) {
            launcher.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
        } else {
            currentOnResult()
        }
    }
}

@Composable
private fun rememberNotificationAccessRequest(onResult: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val currentOnResult by rememberUpdatedState(onResult)
    val launcher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission(),
        ) {
            currentOnResult()
        }

    return {
        if (NotificationAccess.requiresRuntimePermission &&
            !NotificationAccess.hasRuntimePermission(context)
        ) {
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            openNotificationSettings(context)
            currentOnResult()
        }
    }
}

@Composable
private fun ObserveAppResume(onResume: () -> Unit) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnResume by rememberUpdatedState(onResume)

    DisposableEffect(lifecycleOwner) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    currentOnResume()
                }
            }

        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
}

private fun openAppSettings(context: Context) {
    val intent =
        Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            "package:${context.packageName}".toUri(),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    context.startActivity(intent)
}

private fun openNotificationSettings(context: Context) {
    val intent =
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    context.startActivity(intent)
}

private fun openBatteryOptimizationSettings(context: Context) {
    try {
        context.startActivity(BatteryOptimizationAccess.requestIntent(context))
    } catch (_: ActivityNotFoundException) {
        openAppSettings(context)
    }
}
