package io.github.antoniorb1913.controlpc.ui

import android.Manifest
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
import io.github.antoniorb1913.controlpc.network.LocalNetworkPermission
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

    ObserveAppResume {
        viewModel.refreshLocalNetworkPermission()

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
        )
    }
}

@Composable
private fun PairedNavigation(
    viewModel: MainViewModel,
    state: ControlPcUiState,
    cameraPermissionDenied: Boolean,
    requestQrScan: () -> Unit,
    requestLocalNetwork: () -> Unit,
) {
    var destinationName by rememberSaveable { mutableStateOf(PairedDestination.Dashboard.name) }
    val destination =
        PairedDestination.entries.firstOrNull { it.name == destinationName }
            ?: PairedDestination.Dashboard
    val context = LocalContext.current

    LaunchedEffect(state.pairing?.deviceId) {
        destinationName = PairedDestination.Dashboard.name
    }

    BackHandler(enabled = destination != PairedDestination.Dashboard) {
        destinationName = PairedDestination.Dashboard.name
    }

    when (destination) {
        PairedDestination.Dashboard -> {
            DashboardScreen(
                state = state,
                onOpenConnection = { destinationName = PairedDestination.Connection.name },
                onOpenCustomize = { destinationName = PairedDestination.Customize.name },
                onRequestLocalNetwork = requestLocalNetwork,
                onOpenSettings = { openAppSettings(context) },
                onDismissMessage = viewModel::dismissMessage,
            )
        }

        PairedDestination.Connection -> {
            ControlPcHomeScreen(
                viewModel = viewModel,
                state = state,
                cameraPermissionDenied = cameraPermissionDenied,
                requestQrScan = requestQrScan,
                requestLocalNetwork = requestLocalNetwork,
                onBack = { destinationName = PairedDestination.Dashboard.name },
            )
        }

        PairedDestination.Customize -> {
            DashboardEditorScreen(
                state = state,
                onBack = { destinationName = PairedDestination.Dashboard.name },
                onAction = viewModel::onDashboardAction,
                onDismissMessage = viewModel::dismissMessage,
            )
        }
    }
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
    Connection,
    Customize,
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
