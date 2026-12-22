@file:Suppress("CyclomaticComplexMethod", "LongMethod", "MagicNumber")

package io.github.antoniorb1913.controlpc.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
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
    val openHome = {
        if (resolvedDetail != null) {
            clearDetail()
        }
        if (browser != null) {
            onAction(TransfersAction.CloseBrowser)
        }
    }
    val openDownload = {
        if (resolvedDetail != null) {
            clearDetail()
        }
        if (browser?.mode != BrowserMode.Download) {
            onAction(TransfersAction.OpenDownloadBrowser)
        }
    }
    val openUpload = {
        if (resolvedDetail != null) {
            clearDetail()
        }
        if (browser?.mode != BrowserMode.UploadDestination) {
            onAction(TransfersAction.OpenUploadBrowser)
        }
    }

    Box(modifier = modifier.fillMaxSize().testTag("transfers-screen")) {
        InteriorBackdrop(
            accent = ControlPcColors.TransferAccent,
            modifier = Modifier.fillMaxSize(),
        )
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .then(progressBlur),
        ) {
            TransfersTopBar(title = title, onBack = navigateBack)
            PortraitHeaderSpacing()

            if (gate == null && state.error != null) {
                TransfersNoticeCard(
                    title = stringResource(R.string.transfers_error_title),
                    message = filesFailureText(state.error),
                    accent = ControlPcColors.Error,
                    modifier = Modifier.padding(top = 8.dp).testTag("transfers-error"),
                    action = {
                        InteriorTextButton(
                            text = stringResource(R.string.dismiss),
                            onClick = { onAction(TransfersAction.DismissError) },
                            accent = ControlPcColors.Error,
                            compact = true,
                        )
                    },
                )
            }

            BoxWithConstraints(modifier = Modifier.fillMaxWidth().weight(1f).padding(top = 6.dp)) {
                val compactLayout = maxWidth < TRANSFERS_HOME_RAIL_MIN_WIDTH
                val content: @Composable (Modifier) -> Unit = { contentModifier ->
                    Box(modifier = contentModifier) {
                        when {
                            gate != null -> {
                                TransfersGateContent(gate = gate, callbacks = callbacks)
                            }

                            browser != null -> {
                                TransfersBrowserContent(
                                    browser = browser,
                                    callbacks = callbacks,
                                    compact = compactLayout,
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
                                    compact = compactLayout,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    }
                }
                if (compactLayout) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        TransfersCompactModeBar(
                            activeTab = activeTab,
                            onHome = openHome,
                            onDownload = openDownload,
                            onUpload = openUpload,
                            enabled = gate == null,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                        content(Modifier.fillMaxWidth().weight(1f))
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        TransfersHomeRail(
                            activeTab = activeTab,
                            onHome = openHome,
                            onDownload = openDownload,
                            onUpload = openUpload,
                            compact = false,
                            enabled = gate == null,
                            modifier =
                                Modifier
                                    .width(TRANSFERS_HOME_RAIL_WIDTH)
                                    .fillMaxHeight(),
                        )
                        content(Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }
        }
        if (showProgressOverlay) {
            TransfersProgressOverlay(
                active = activeTransfer,
                queuedUploadCount = state.queuedUploadCount(),
                onHide = { hiddenProgressKey = activeTransferKey },
                onCancel = {
                    when (val transfer = activeTransfer) {
                        is ActiveTransfer.Upload -> {
                            onAction(TransfersAction.RemoveUpload(transfer.task.id))
                        }

                        is ActiveTransfer.Download -> {
                            onAction(TransfersAction.DismissDownload(transfer.task.id))
                        }
                    }
                },
                modifier = Modifier.matchParentSize(),
            )
        }
    }

    pendingOverwrite?.let { task ->
        InteriorAlertDialog(
            accent = ControlPcColors.TransferAccent,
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
                InteriorTextButton(
                    text = stringResource(R.string.transfers_action_overwrite),
                    onClick = {
                        pendingOverwrite = null
                        onAction(TransfersAction.OverwriteUpload(task.id))
                    },
                    accent = ControlPcColors.Warning,
                    compact = true,
                    modifier = Modifier.testTag("transfers-confirm-overwrite"),
                )
            },
            dismissButton = {
                InteriorTextButton(
                    text = stringResource(R.string.cancel),
                    onClick = { pendingOverwrite = null },
                    accent = ControlPcColors.TextSecondary,
                    compact = true,
                )
            },
        )
    }

    pendingDelete?.let { entry ->
        val isDirectory = entry.kind == RemoteEntryKind.Directory
        InteriorAlertDialog(
            accent = ControlPcColors.TransferAccent,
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
                InteriorTextButton(
                    text = stringResource(R.string.transfers_delete_confirm),
                    onClick = {
                        pendingDelete = null
                        onAction(TransfersAction.DeleteEntry(entry))
                    },
                    accent = ControlPcColors.Error,
                    compact = true,
                    modifier = Modifier.testTag("transfers-confirm-delete"),
                )
            },
            dismissButton = {
                InteriorTextButton(
                    text = stringResource(R.string.cancel),
                    onClick = { pendingDelete = null },
                    accent = ControlPcColors.TextSecondary,
                    compact = true,
                )
            },
        )
    }

    if (pendingClearHistory) {
        InteriorAlertDialog(
            accent = ControlPcColors.TransferAccent,
            onDismissRequest = { pendingClearHistory = false },
            title = { Text(stringResource(R.string.transfers_clear_history_title)) },
            text = { Text(stringResource(R.string.transfers_clear_history_message)) },
            confirmButton = {
                InteriorTextButton(
                    text = stringResource(R.string.transfers_clear_history),
                    onClick = {
                        pendingClearHistory = false
                        onAction(TransfersAction.ClearRecentTransfers)
                    },
                    accent = ControlPcColors.Error,
                    compact = true,
                    modifier = Modifier.testTag("transfers-confirm-clear-history"),
                )
            },
            dismissButton = {
                InteriorTextButton(
                    text = stringResource(R.string.cancel),
                    onClick = { pendingClearHistory = false },
                    accent = ControlPcColors.TextSecondary,
                    compact = true,
                )
            },
        )
    }

    pendingHistoryEntry?.let { transfer ->
        InteriorAlertDialog(
            accent = ControlPcColors.TransferAccent,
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
                InteriorTextButton(
                    text = stringResource(R.string.transfers_delete_history_confirm),
                    onClick = {
                        pendingHistoryEntry = null
                        clearDetail()
                        onAction(TransfersAction.DeleteRecentTransfer(transfer.id))
                    },
                    accent = ControlPcColors.Error,
                    compact = true,
                    modifier = Modifier.testTag("transfers-confirm-delete-history"),
                )
            },
            dismissButton = {
                InteriorTextButton(
                    text = stringResource(R.string.cancel),
                    onClick = { pendingHistoryEntry = null },
                    accent = ControlPcColors.TextSecondary,
                    compact = true,
                )
            },
        )
    }
}

@Composable
private fun TransfersCompactModeBar(
    activeTab: TransfersTab,
    onHome: () -> Unit,
    onDownload: () -> Unit,
    onUpload: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .testTag("transfers-navigation-rail")
                .interiorGlassPanel(
                    accent = ControlPcColors.TransferAccent,
                    cornerRadius = TRANSFERS_COMPACT_BAR_CORNER_RADIUS,
                    elevated = false,
                ).padding(TRANSFERS_COMPACT_BAR_PADDING),
        horizontalArrangement = Arrangement.spacedBy(TRANSFERS_COMPACT_TAB_GAP),
    ) {
        TransfersCompactModeTab(
            title = stringResource(R.string.transfers_tab_home),
            selected = activeTab == TransfersTab.Home,
            enabled = enabled,
            onClick = onHome,
            modifier = Modifier.weight(1f).testTag("transfers-tab-home"),
        )
        TransfersCompactModeTab(
            title = stringResource(R.string.transfers_tab_download),
            selected = activeTab == TransfersTab.Download,
            enabled = enabled,
            onClick = onDownload,
            modifier = Modifier.weight(1f).testTag("transfers-tab-download"),
        )
        TransfersCompactModeTab(
            title = stringResource(R.string.transfers_tab_upload),
            selected = activeTab == TransfersTab.Upload,
            enabled = enabled,
            onClick = onUpload,
            modifier = Modifier.weight(1f).testTag("transfers-tab-upload"),
        )
    }
}

@Composable
private fun TransfersCompactModeTab(
    title: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .clip(RoundedCornerShape(TRANSFERS_COMPACT_TAB_CORNER_RADIUS))
                .background(
                    if (selected) {
                        ControlPcColors.TransferAccent.copy(alpha = if (enabled) 0.20f else 0.08f)
                    } else {
                        Color.Transparent
                    },
                ).selectable(
                    selected = selected,
                    enabled = enabled,
                    onClick = onClick,
                    role = Role.Tab,
                ).padding(horizontal = 8.dp, vertical = TRANSFERS_COMPACT_TAB_VERTICAL_PADDING),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color =
                when {
                    !enabled -> ControlPcColors.TextSecondary
                    selected -> ControlPcColors.TransferAccent
                    else -> ControlPcColors.TextPrimary
                },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TransfersHomeRail(
    activeTab: TransfersTab,
    onHome: () -> Unit,
    onDownload: () -> Unit,
    onUpload: () -> Unit,
    compact: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .interiorGlassPanel(
                    accent = ControlPcColors.TransferAccent,
                    cornerRadius = TRANSFERS_RAIL_CORNER_RADIUS,
                ).padding(if (compact) 6.dp else 10.dp)
                .testTag("transfers-navigation-rail"),
        verticalArrangement =
            Arrangement.spacedBy(
                if (compact) 6.dp else 8.dp,
                Alignment.CenterVertically,
            ),
    ) {
        TransfersRailItem(
            title = stringResource(R.string.transfers_tab_home),
            description = if (compact) null else stringResource(R.string.transfers_nav_home_detail),
            selected = activeTab == TransfersTab.Home,
            onClick = onHome,
            compact = compact,
            enabled = enabled,
            modifier = Modifier.testTag("transfers-tab-home"),
        )
        TransfersRailItem(
            title = stringResource(R.string.transfers_tab_download),
            description = if (compact) null else stringResource(R.string.transfers_nav_download_detail),
            selected = activeTab == TransfersTab.Download,
            onClick = onDownload,
            compact = compact,
            enabled = enabled,
            modifier = Modifier.testTag("transfers-tab-download"),
        )
        TransfersRailItem(
            title = stringResource(R.string.transfers_tab_upload),
            description = if (compact) null else stringResource(R.string.transfers_nav_upload_detail),
            selected = activeTab == TransfersTab.Upload,
            onClick = onUpload,
            compact = compact,
            enabled = enabled,
            modifier = Modifier.testTag("transfers-tab-upload"),
        )
    }
}

@Composable
private fun TransfersRailItem(
    title: String,
    description: String?,
    selected: Boolean,
    onClick: () -> Unit,
    compact: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .interiorGlassChip(
                    accent = ControlPcColors.TransferAccent,
                    selected = selected,
                    cornerRadius = TRANSFERS_RAIL_ITEM_CORNER_RADIUS,
                ).selectable(
                    selected = selected,
                    enabled = enabled,
                    onClick = onClick,
                    role = Role.Tab,
                ).padding(
                    horizontal = if (compact) 8.dp else 14.dp,
                    vertical = 12.dp,
                ),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = title,
            style =
                if (compact) {
                    MaterialTheme.typography.labelLarge
                } else {
                    MaterialTheme.typography.titleMedium
                },
            color =
                when {
                    !enabled -> ControlPcColors.TextSecondary
                    selected -> ControlPcColors.TransferAccent
                    else -> ControlPcColors.TextPrimary
                },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        description?.let { text ->
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = ControlPcColors.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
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
        InteriorTextButton(
            text = stringResource(R.string.back),
            onClick = onBack,
            accent = ControlPcColors.TransferAccent,
            compact = true,
            modifier = Modifier.testTag("transfers-back"),
        )
        Spacer(modifier = Modifier.width(6.dp))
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
                        InteriorTextButton(
                            text = stringResource(R.string.transfers_request_local_network),
                            onClick = callbacks.requestLocalNetwork,
                            accent = ControlPcColors.TransferAccent,
                            modifier = Modifier.testTag("transfers-request-local-network"),
                        )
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
private val TRANSFERS_HOME_RAIL_WIDTH = 152.dp
private val TRANSFERS_HOME_RAIL_MIN_WIDTH = 700.dp
private val TRANSFERS_RAIL_CORNER_RADIUS = 24.dp
private val TRANSFERS_RAIL_ITEM_CORNER_RADIUS = 16.dp
private val TRANSFERS_COMPACT_BAR_CORNER_RADIUS = 20.dp
private val TRANSFERS_COMPACT_TAB_CORNER_RADIUS = 14.dp
private val TRANSFERS_COMPACT_BAR_PADDING = 2.dp
private val TRANSFERS_COMPACT_TAB_GAP = 2.dp
private val TRANSFERS_COMPACT_TAB_VERTICAL_PADDING = 15.dp
