@file:Suppress("CyclomaticComplexMethod", "LongMethod", "MagicNumber")

package io.github.antoniorb1913.controlpc.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.files.BrowserMode
import io.github.antoniorb1913.controlpc.files.FileBrowserState
import io.github.antoniorb1913.controlpc.files.FileRoot
import io.github.antoniorb1913.controlpc.files.RemoteEntry
import io.github.antoniorb1913.controlpc.files.RemoteEntryKind
import io.github.antoniorb1913.controlpc.files.TransfersAction
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcColors

@Composable
internal fun TransfersBrowserContent(
    browser: FileBrowserState,
    callbacks: TransfersCallbacks,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val root = browser.currentRoot
    val actionsEnabled =
        !browser.loading &&
            browser.deletingPath == null &&
            browser.error == null
    var selectionMode by rememberSaveable { mutableStateOf(false) }
    var selectedPaths by remember { mutableStateOf(emptySet<String>()) }
    val directoryKey =
        "${browser.mode}:${browser.currentRoot?.id.orEmpty()}:${browser.path}"
    val selectedEntries =
        browser.entries.filter { entry ->
            entry.kind == RemoteEntryKind.File && entry.path in selectedPaths
        }
    val canSelectFiles =
        browser.mode == BrowserMode.Download &&
            browser.currentRoot != null &&
            browser.entries.any { entry -> entry.kind == RemoteEntryKind.File }
    val toggleSelection: (RemoteEntry) -> Unit = { entry ->
        selectedPaths =
            if (entry.path in selectedPaths) {
                selectedPaths - entry.path
            } else {
                selectedPaths + entry.path
            }
    }

    LaunchedEffect(directoryKey) {
        selectionMode = false
        selectedPaths = emptySet()
    }
    BackHandler(enabled = selectionMode) {
        selectionMode = false
        selectedPaths = emptySet()
    }

    Column(
        modifier = modifier.fillMaxSize().testTag("transfers-browser"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        BrowserHeader(
            browser = browser,
            root = root,
            callbacks = callbacks,
            actionsEnabled = actionsEnabled,
            selectionMode = selectionMode,
            canSelectFiles = canSelectFiles,
            compact = compact,
            onStartSelection = { selectionMode = true },
            onCancelSelection = {
                selectionMode = false
                selectedPaths = emptySet()
            },
        )

        if (browser.loading) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = ControlPcColors.TransferAccent,
                trackColor = ControlPcColors.Track,
            )
        }

        if (browser.deletingPath != null) {
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = ControlPcColors.Warning,
                    trackColor = ControlPcColors.Track,
                )
                Text(
                    text = stringResource(R.string.transfers_delete_in_progress),
                    style = MaterialTheme.typography.bodySmall,
                    color = ControlPcColors.Warning,
                )
            }
        }

        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            when {
                browser.error != null -> {
                    TransfersFailureCard(
                        failure = browser.error,
                        onRetry = { callbacks.dispatch(TransfersAction.RefreshBrowser) },
                        modifier = Modifier.testTag("transfers-browser-error"),
                    )
                }

                root == null -> {
                    if (browser.loaded && browser.roots.isEmpty() && !browser.loading) {
                        TransfersNoticeCard(
                            title = null,
                            message = stringResource(R.string.transfers_browser_roots_empty),
                            accent = ControlPcColors.Warning,
                            modifier = Modifier.testTag("transfers-browser-roots-empty"),
                        )
                    }
                    if (browser.roots.isNotEmpty()) {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize().testTag("transfers-browser-list"),
                            contentPadding = PaddingValues(bottom = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            items(browser.roots, key = { item -> "root-${item.id}" }) { item ->
                                BrowserRootRow(
                                    root = item,
                                    actionsEnabled = actionsEnabled,
                                    callbacks = callbacks,
                                )
                            }
                        }
                    }
                }

                else -> {
                    if (browser.loaded && browser.entries.isEmpty() && !browser.loading) {
                        TransfersNoticeCard(
                            title = null,
                            message = stringResource(R.string.transfers_browser_empty),
                            accent = ControlPcColors.TransferAccent,
                            modifier = Modifier.testTag("transfers-browser-empty"),
                        )
                    }
                    if (browser.entries.isNotEmpty()) {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize().testTag("transfers-browser-list"),
                            contentPadding = PaddingValues(bottom = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            items(browser.entries, key = { entry -> "entry-${entry.path}" }) { entry ->
                                BrowserEntryRow(
                                    entry = entry,
                                    mode = browser.mode,
                                    actionsEnabled = actionsEnabled,
                                    selectionMode = selectionMode,
                                    selected = entry.path in selectedPaths,
                                    onToggleSelection = { toggleSelection(entry) },
                                    callbacks = callbacks,
                                )
                            }
                        }
                    }
                }
            }
        }

        if (browser.mode == BrowserMode.Download && selectionMode) {
            BrowserSelectionBar(
                selectedCount = selectedEntries.size,
                enabled = actionsEnabled && selectedEntries.isNotEmpty(),
                onDownloadSelected = {
                    callbacks.dispatch(TransfersAction.StartDownloads(selectedEntries))
                },
            )
        }

        if (browser.mode == BrowserMode.UploadDestination) {
            BrowserUploadBar(
                pendingCount = browser.pendingUploads.size,
                enabled = actionsEnabled && root != null && browser.pendingUploads.isNotEmpty(),
                onUpload = { callbacks.dispatch(TransfersAction.EnqueueUploads) },
            )
        }
    }
}

@Composable
private fun BrowserHeader(
    browser: FileBrowserState,
    root: FileRoot?,
    callbacks: TransfersCallbacks,
    actionsEnabled: Boolean,
    selectionMode: Boolean,
    canSelectFiles: Boolean,
    compact: Boolean,
    onStartSelection: () -> Unit,
    onCancelSelection: () -> Unit,
) {
    val leftText =
        if (root == null) {
            stringResource(R.string.transfers_browser_roots_hint)
        } else if (browser.path.isEmpty()) {
            root.name
        } else {
            stringResource(R.string.transfers_browser_path_nested, root.name, browser.path)
        }
    val actions: @Composable () -> Unit = {
        if (selectionMode) {
            CompactTextAction(
                text = stringResource(R.string.cancel),
                onClick = onCancelSelection,
                modifier = Modifier.testTag("transfers-browser-cancel-selection"),
            )
        } else {
            CompactTextAction(
                text = stringResource(R.string.transfers_refresh),
                onClick = { callbacks.dispatch(TransfersAction.RefreshBrowser) },
                enabled = !browser.loading && browser.deletingPath == null,
                modifier = Modifier.testTag("transfers-browser-refresh"),
            )
            when (browser.mode) {
                BrowserMode.Download -> {
                    if (root != null) {
                        CompactTextAction(
                            text = stringResource(R.string.transfers_browser_select),
                            onClick = onStartSelection,
                            enabled = actionsEnabled && canSelectFiles,
                            modifier = Modifier.testTag("transfers-browser-select"),
                        )
                    }
                }

                BrowserMode.UploadDestination -> {
                    CompactTextAction(
                        text = stringResource(R.string.transfers_browser_pick_files),
                        onClick = callbacks.pickFiles,
                        enabled = actionsEnabled,
                        modifier = Modifier.testTag("transfers-browser-pick-files"),
                    )
                }
            }
        }
    }

    if (compact) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = leftText,
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.titleMedium,
                color = ControlPcColors.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                actions()
            }
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = leftText,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                color = ControlPcColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            actions()
        }
    }
}

@Composable
private fun BrowserSelectionBar(
    selectedCount: Int,
    enabled: Boolean,
    onDownloadSelected: () -> Unit,
) {
    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag("transfers-browser-selection-bar")
                .interiorGlassPanel(
                    accent = ControlPcColors.TransferAccent,
                    cornerRadius = BROWSER_CARD_CORNER_RADIUS,
                ),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = RoundedCornerShape(BROWSER_CARD_CORNER_RADIUS),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text =
                    pluralStringResource(
                        R.plurals.transfers_pending_files,
                        selectedCount,
                        selectedCount,
                    ),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                color = ControlPcColors.TransferAccent,
            )
            InteriorTextButton(
                text =
                    if (selectedCount > 0) {
                        pluralStringResource(
                            R.plurals.transfers_browser_download_selected,
                            selectedCount,
                            selectedCount,
                        )
                    } else {
                        stringResource(R.string.transfers_action_download)
                    },
                onClick = onDownloadSelected,
                accent = ControlPcColors.TransferAccent,
                enabled = enabled,
                modifier = Modifier.heightIn(min = 40.dp).testTag("transfers-browser-download-selected"),
            )
        }
    }
}

@Composable
private fun BrowserUploadBar(
    pendingCount: Int,
    enabled: Boolean,
    onUpload: () -> Unit,
) {
    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag("transfers-browser-upload-bar")
                .interiorGlassPanel(
                    accent = ControlPcColors.TransferAccent,
                    cornerRadius = BROWSER_CARD_CORNER_RADIUS,
                ),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = RoundedCornerShape(BROWSER_CARD_CORNER_RADIUS),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text =
                    pluralStringResource(
                        R.plurals.transfers_pending_files,
                        pendingCount,
                        pendingCount,
                    ),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                color = ControlPcColors.TransferAccent,
            )
            InteriorTextButton(
                text = stringResource(R.string.transfers_upload_here),
                onClick = onUpload,
                accent = ControlPcColors.TransferAccent,
                enabled = enabled,
                modifier = Modifier.heightIn(min = 40.dp).testTag("transfers-browser-upload-here"),
            )
        }
    }
}

@Composable
private fun BrowserRootRow(
    root: FileRoot,
    actionsEnabled: Boolean,
    callbacks: TransfersCallbacks,
) {
    val openLabel = stringResource(R.string.transfers_action_open)
    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag("root-${root.id}")
                .interiorGlassPanel(
                    accent = ControlPcColors.TransferAccent,
                    cornerRadius = BROWSER_ROOT_CORNER_RADIUS,
                ).clickable(
                    enabled = actionsEnabled,
                    onClickLabel = openLabel,
                    role = Role.Button,
                    onClick = { callbacks.dispatch(TransfersAction.OpenRoot(root)) },
                ),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = RoundedCornerShape(BROWSER_ROOT_CORNER_RADIUS),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = root.name,
                style = MaterialTheme.typography.titleSmall,
                color = ControlPcColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(R.string.transfers_browser_root_kind),
                style = MaterialTheme.typography.labelSmall,
                color = ControlPcColors.TransferAccent,
            )
            Text(
                text = root.path,
                style = MaterialTheme.typography.bodySmall,
                color = ControlPcColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun BrowserEntryRow(
    entry: RemoteEntry,
    mode: BrowserMode,
    actionsEnabled: Boolean,
    selectionMode: Boolean,
    selected: Boolean,
    onToggleSelection: () -> Unit,
    callbacks: TransfersCallbacks,
) {
    val selectable = selectionMode && entry.kind == RemoteEntryKind.File
    val cardModifier =
        Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .testTag("entry-${entry.path}")
            .interiorGlassPanel(
                accent =
                    if (selected) {
                        ControlPcColors.TransferAccent
                    } else {
                        ControlPcColors.TransferDeep
                    },
                cornerRadius = BROWSER_ENTRY_CORNER_RADIUS,
                elevated = selected,
            ).then(
                if (selectable) {
                    Modifier.toggleable(
                        value = selected,
                        role = Role.Checkbox,
                        onValueChange = { onToggleSelection() },
                    )
                } else {
                    Modifier
                },
            )
    Card(
        modifier = cardModifier,
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = RoundedCornerShape(BROWSER_ENTRY_CORNER_RADIUS),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (selectable) {
                Checkbox(
                    checked = selected,
                    onCheckedChange = null,
                    colors =
                        CheckboxDefaults.colors(
                            checkedColor = ControlPcColors.TransferAccent,
                            checkmarkColor = Color(0xFF190528),
                            uncheckedColor = ControlPcColors.TextSecondary,
                        ),
                )
            }
            Text(
                text = entry.name,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                color = ControlPcColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = browserEntryMeta(entry),
                style = MaterialTheme.typography.labelSmall,
                color = ControlPcColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!selectionMode) {
                when {
                    entry.kind == RemoteEntryKind.Directory -> {
                        CompactTextAction(
                            text = stringResource(R.string.transfers_action_open),
                            onClick = { callbacks.dispatch(TransfersAction.OpenDirectory(entry)) },
                            enabled = actionsEnabled,
                            modifier = Modifier.testTag("entry-open-${entry.path}"),
                        )
                    }

                    mode == BrowserMode.Download -> {
                        CompactTextAction(
                            text = stringResource(R.string.transfers_action_download),
                            onClick = {
                                callbacks.dispatch(
                                    TransfersAction.StartDownloads(listOf(entry)),
                                )
                            },
                            enabled = actionsEnabled,
                            modifier = Modifier.testTag("entry-download-${entry.path}"),
                        )
                    }

                    else -> Unit
                }
                CompactTextAction(
                    text = stringResource(R.string.transfers_action_delete),
                    onClick = { callbacks.requestDelete(entry) },
                    enabled = actionsEnabled,
                    modifier = Modifier.testTag("entry-delete-${entry.path}"),
                    contentColor = ControlPcColors.Error,
                )
            }
        }
    }
}

@Composable
private fun CompactTextAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentColor: Color = ControlPcColors.TransferAccent,
) {
    InteriorTextButton(
        text = text,
        onClick = onClick,
        accent = contentColor,
        enabled = enabled,
        compact = true,
        modifier = modifier,
    )
}

@Composable
private fun browserEntryMeta(entry: RemoteEntry): String {
    val kind =
        stringResource(
            when (entry.kind) {
                RemoteEntryKind.Directory -> R.string.transfers_browser_folder_kind
                RemoteEntryKind.File -> R.string.transfers_browser_file_kind
            },
        )
    val size = entry.sizeBytes?.let(::formatTransferSize)
    val date = formatTransferDate(entry.modifiedAtUtcMillis)
    return listOfNotNull(kind, size, date).joinToString(" · ")
}

private val BROWSER_CARD_CORNER_RADIUS = 20.dp
private val BROWSER_ROOT_CORNER_RADIUS = 18.dp
private val BROWSER_ENTRY_CORNER_RADIUS = 16.dp
