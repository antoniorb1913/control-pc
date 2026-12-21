@file:Suppress("CyclomaticComplexMethod", "LongMethod", "MagicNumber")

package io.github.antoniorb1913.controlpc.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.files.BrowserMode
import io.github.antoniorb1913.controlpc.files.FilesUiState
import io.github.antoniorb1913.controlpc.files.RemoteEntry
import io.github.antoniorb1913.controlpc.files.RemoteEntryKind
import io.github.antoniorb1913.controlpc.files.RemoteFileTransfer
import io.github.antoniorb1913.controlpc.files.TransfersAction
import io.github.antoniorb1913.controlpc.files.UploadTask
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcColors

@Composable
internal fun TransfersScreen(
    state: FilesUiState,
    onAction: (TransfersAction) -> Unit,
    onPickFiles: () -> Unit,
    onRequestLocalNetwork: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var detailKindName by rememberSaveable { mutableStateOf("") }
    var detailId by rememberSaveable { mutableStateOf("") }
    var pendingOverwrite by remember { mutableStateOf<UploadTask?>(null) }
    var pendingDelete by remember { mutableStateOf<RemoteEntry?>(null) }
    var pendingClearHistory by remember { mutableStateOf(false) }
    var pendingHistoryEntry by remember { mutableStateOf<RemoteFileTransfer?>(null) }
    var hiddenProgressKey by rememberSaveable { mutableStateOf<String?>(null) }
    val activeTransfer = state.primaryActiveTransfer()
    val activeTransferKey = activeTransfer?.stableKey()
    val latestOnAction by rememberUpdatedState(onAction)

    val detailKind = TransferDetailKind.entries.firstOrNull { kind -> kind.name == detailKindName }
    val detailTarget =
        if (detailKind != null && detailId.isNotEmpty()) {
            TransferDetailTarget.from(detailKind, detailId)
        } else {
            null
        }
    val resolvedDetail =
        when (detailTarget) {
            is TransferDetailTarget.Upload ->
                state.uploads.firstOrNull { task -> task.id == detailTarget.id }?.let(TransferDetail::Upload)

            is TransferDetailTarget.Download ->
                state.downloads
                    .firstOrNull { task -> task.id == detailTarget.id }
                    ?.let(TransferDetail::Download)

            is TransferDetailTarget.Remote ->
                state.recent.transfers
                    .firstOrNull { transfer -> transfer.id == detailTarget.id }
                    ?.let(TransferDetail::Remote)

            null -> null
        }
    val clearDetail = {
        detailKindName = ""
        detailId = ""
    }
    val callbacks =
        TransfersCallbacks(
            dispatch = onAction,
            pickFiles = onPickFiles,
            requestLocalNetwork = onRequestLocalNetwork,
            openDetail = { target ->
                detailKindName = target.kind.name
                detailId = target.id
            },
            requestOverwrite = { task -> pendingOverwrite = task },
            requestDelete = { entry -> pendingDelete = entry },
            requestClearHistory = { pendingClearHistory = true },
            requestDeleteHistory = { transfer -> pendingHistoryEntry = transfer },
        )

    LaunchedEffect(state.hasFilesPermission, state.networkAvailable) {
        if (state.hasFilesPermission && state.networkAvailable) {
            latestOnAction(TransfersAction.RefreshRecent)
        }
    }
    LaunchedEffect(state.browser != null) {
        if (state.browser != null) {
            clearDetail()
        }
    }
    if (detailTarget != null && resolvedDetail == null) {
        LaunchedEffect(detailTarget) {
            clearDetail()
        }
    }
    LaunchedEffect(state.browser) {
        if (state.browser == null) {
            pendingDelete = null
        }
    }
    LaunchedEffect(activeTransferKey) {
        if (activeTransferKey == null) {
            hiddenProgressKey = null
        }
    }

    val browser = state.browser
    val activeTab =
        when (browser?.mode) {
            BrowserMode.Download -> TransfersTab.Download
            BrowserMode.UploadDestination -> TransfersTab.Upload
            null -> TransfersTab.Home
        }
    val historyActionsEnabled = !state.recent.loading && !state.recent.mutating
    val gate =
        when {
            !state.hasFilesPermission -> TransfersGate.Permission
            !state.networkAvailable -> TransfersGate.Network
            else -> null
        }
    val showProgressOverlay =
        gate == null &&
            activeTransferKey != null &&
            hiddenProgressKey != activeTransferKey
    val title =
        stringResource(
            if (resolvedDetail != null) {
                R.string.transfers_detail_title
            } else {
                R.string.dashboard_section_transfers
            },
        )
    val navigateBack = {
        when {
            browser != null -> onAction(TransfersAction.NavigateBrowserBack)
            resolvedDetail != null -> clearDetail()
            else -> onBack()
        }
    }

    BackHandler(enabled = browser != null || resolvedDetail != null) {
        navigateBack()
    }
    val progressBlur =
        if (showProgressOverlay) {
            Modifier.blur(PROGRESS_OVERLAY_BLUR)
        } else {
            Modifier
        }
    val showModeTabs = gate == null && resolvedDetail == null

    Box(modifier = modifier.fillMaxSize().testTag("transfers-screen")) {
        DashboardBackdrop(Modifier.fillMaxSize())
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .then(progressBlur),
        ) {
            if (showModeTabs) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = navigateBack,
                        modifier = Modifier.testTag("transfers-back"),
                    ) {
                        Text(stringResource(R.string.back))
                    }
                    TransfersModeTabs(
                        activeTab = activeTab,
                        onHome = {
                            if (browser != null) {
                                onAction(TransfersAction.CloseBrowser)
                            }
                        },
                        onDownload = {
                            if (browser?.mode != BrowserMode.Download) {
                                onAction(TransfersAction.OpenDownloadBrowser)
                            }
                        },
                        onUpload = {
                            if (browser?.mode != BrowserMode.UploadDestination) {
                                onAction(TransfersAction.OpenUploadBrowser)
                            }
                        },
                        modifier = Modifier.weight(1f).padding(start = 4.dp),
                    )
                }
            } else {
                TransfersTopBar(title = title, onBack = navigateBack)
            }

            if (gate == null && state.error != null) {
                TransfersNoticeCard(
                    title = stringResource(R.string.transfers_error_title),
                    message = filesFailureText(state.error),
                    accent = ControlPcColors.Error,
                    modifier = Modifier.padding(top = 8.dp).testTag("transfers-error"),
                    action = {
                        TextButton(onClick = { onAction(TransfersAction.DismissError) }) {
                            Text(stringResource(R.string.dismiss))
                        }
                    },
                )
            }

            Box(modifier = Modifier.fillMaxWidth().weight(1f).padding(top = 6.dp)) {
                when {
                    gate == TransfersGate.Permission -> {
                        TransfersGateContent(gate = gate, callbacks = callbacks)
                    }

                    gate == TransfersGate.Network -> {
                        TransfersGateContent(gate = gate, callbacks = callbacks)
                    }

                    browser != null -> {
                        TransfersBrowserContent(
                            browser = browser,
                            callbacks = callbacks,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    resolvedDetail != null -> {
                        TransfersDetailContent(
                            detail = resolvedDetail,
                            callbacks = callbacks,
                            historyDeleteEnabled = historyActionsEnabled,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    else -> {
                        TransfersHomeContent(
                            state = state,
                            callbacks = callbacks,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
        if (showProgressOverlay) {
            TransfersProgressOverlay(
                active = activeTransfer,
                queuedUploadCount = state.queuedUploadCount(),
                onHide = { hiddenProgressKey = activeTransferKey },
                modifier = Modifier.matchParentSize(),
            )
        }
    }

    pendingOverwrite?.let { task ->
        AlertDialog(
            onDismissRequest = { pendingOverwrite = null },
            title = { Text(stringResource(R.string.transfers_conflict_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.transfers_conflict_message,
                        task.displayName,
                        uploadDestinationText(task),
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingOverwrite = null
                        onAction(TransfersAction.OverwriteUpload(task.id))
                    },
                    modifier = Modifier.testTag("transfers-confirm-overwrite"),
                ) {
                    Text(stringResource(R.string.transfers_action_overwrite))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingOverwrite = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    pendingDelete?.let { entry ->
        val isDirectory = entry.kind == RemoteEntryKind.Directory
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.transfers_delete_title)) },
            text = {
                Text(
                    stringResource(
                        if (isDirectory) {
                            R.string.transfers_delete_directory_message
                        } else {
                            R.string.transfers_delete_file_message
                        },
                        entry.name,
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDelete = null
                        onAction(TransfersAction.DeleteEntry(entry))
                    },
                    modifier = Modifier.testTag("transfers-confirm-delete"),
                ) {
                    Text(stringResource(R.string.transfers_delete_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (pendingClearHistory) {
        AlertDialog(
            onDismissRequest = { pendingClearHistory = false },
            title = { Text(stringResource(R.string.transfers_clear_history_title)) },
            text = { Text(stringResource(R.string.transfers_clear_history_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingClearHistory = false
                        onAction(TransfersAction.ClearRecentTransfers)
                    },
                    modifier = Modifier.testTag("transfers-confirm-clear-history"),
                    colors =
                        ButtonDefaults.textButtonColors(
                            contentColor = ControlPcColors.Error,
                        ),
                ) {
                    Text(stringResource(R.string.transfers_clear_history))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingClearHistory = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    pendingHistoryEntry?.let { transfer ->
        AlertDialog(
            onDismissRequest = { pendingHistoryEntry = null },
            title = { Text(stringResource(R.string.transfers_delete_history_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.transfers_delete_history_message,
                        transfer.name,
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingHistoryEntry = null
                        clearDetail()
                        onAction(TransfersAction.DeleteRecentTransfer(transfer.id))
                    },
                    modifier = Modifier.testTag("transfers-confirm-delete-history"),
                    colors =
                        ButtonDefaults.textButtonColors(
                            contentColor = ControlPcColors.Error,
                        ),
                ) {
                    Text(stringResource(R.string.transfers_delete_history_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingHistoryEntry = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun TransfersModeTabs(
    activeTab: TransfersTab,
    onHome: () -> Unit,
    onDownload: () -> Unit,
    onUpload: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(ControlPcColors.Surface)
                .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        TransfersModeTab(
            label = stringResource(R.string.transfers_tab_home),
            selected = activeTab == TransfersTab.Home,
            onClick = onHome,
            modifier = Modifier.testTag("transfers-tab-home"),
        )
        TransfersModeTab(
            label = stringResource(R.string.transfers_tab_download),
            selected = activeTab == TransfersTab.Download,
            onClick = onDownload,
            modifier = Modifier.testTag("transfers-tab-download"),
        )
        TransfersModeTab(
            label = stringResource(R.string.transfers_tab_upload),
            selected = activeTab == TransfersTab.Upload,
            onClick = onUpload,
            modifier = Modifier.testTag("transfers-tab-upload"),
        )
    }
}

@Composable
private fun RowScope.TransfersModeTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .weight(1f)
                .height(38.dp)
                .clip(RoundedCornerShape(9.dp))
                .then(
                    if (selected) {
                        Modifier.background(ControlPcColors.Teal.copy(alpha = 0.18f))
                    } else {
                        Modifier
                    },
                ).selectable(
                    selected = selected,
                    onClick = onClick,
                    role = Role.Tab,
                ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) ControlPcColors.Teal else ControlPcColors.TextSecondary,
        )
    }
}

@Composable
private fun TransfersTopBar(
    title: String,
    onBack: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(
            onClick = onBack,
            modifier = Modifier.testTag("transfers-back"),
        ) {
            Text(stringResource(R.string.back))
        }
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleLarge,
            color = ControlPcColors.TextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TransfersGateContent(
    gate: TransfersGate,
    callbacks: TransfersCallbacks,
) {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        when (gate) {
            TransfersGate.Permission -> {
                TransfersNoticeCard(
                    title = stringResource(R.string.transfers_permission_missing_title),
                    message = stringResource(R.string.transfers_permission_missing_body),
                    accent = ControlPcColors.Warning,
                    modifier = Modifier.testTag("transfers-permission-missing"),
                )
            }

            TransfersGate.Network -> {
                TransfersNoticeCard(
                    title = stringResource(R.string.transfers_network_missing_title),
                    message = stringResource(R.string.transfers_network_missing_body),
                    accent = ControlPcColors.Warning,
                    modifier = Modifier.testTag("transfers-network-missing"),
                    action = {
                        Button(
                            onClick = callbacks.requestLocalNetwork,
                            modifier = Modifier.testTag("transfers-request-local-network"),
                        ) {
                            Text(stringResource(R.string.transfers_request_local_network))
                        }
                    },
                )
            }
        }
    }
}

private enum class TransfersGate {
    Permission,
    Network,
}

private enum class TransfersTab {
    Home,
    Download,
    Upload,
}

private val PROGRESS_OVERLAY_BLUR = 20.dp
