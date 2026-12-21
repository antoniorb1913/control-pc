@file:Suppress("CyclomaticComplexMethod", "LongMethod")

package io.github.antoniorb1913.controlpc.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        BrowserHeader(
            browser = browser,
            root = root,
            callbacks = callbacks,
            actionsEnabled = actionsEnabled,
            selectionMode = selectionMode,
            selectedCount = selectedEntries.size,
            canSelectFiles = canSelectFiles,
            onStartSelection = { selectionMode = true },
            onCancelSelection = {
                selectionMode = false
                selectedPaths = emptySet()
            },
            onDownloadSelected = {
                callbacks.dispatch(TransfersAction.StartDownloads(selectedEntries))
            },
        )

        if (browser.loading) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = ControlPcColors.Teal,
                trackColor = ControlPcColors.Track,
            )
        }

        if (browser.deletingPath != null) {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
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

        browser.error?.let { failure ->
            TransfersFailureCard(
                failure = failure,
                onRetry = { callbacks.dispatch(TransfersAction.RefreshBrowser) },
                modifier = Modifier.testTag("transfers-browser-error"),
            )
        }

        if (browser.error == null) {
            if (root == null) {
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
                        modifier = Modifier.fillMaxWidth().weight(1f).testTag("transfers-browser-list"),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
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
            } else {
                if (browser.loaded && browser.entries.isEmpty() && !browser.loading) {
                    TransfersNoticeCard(
                        title = null,
                        message = stringResource(R.string.transfers_browser_empty),
                        accent = ControlPcColors.Teal,
                        modifier = Modifier.testTag("transfers-browser-empty"),
                    )
                }
                if (browser.entries.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().weight(1f).testTag("transfers-browser-list"),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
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
}

@Composable
private fun BrowserHeader(
    browser: FileBrowserState,
    root: FileRoot?,
    callbacks: TransfersCallbacks,
    actionsEnabled: Boolean,
    selectionMode: Boolean,
    selectedCount: Int,
    canSelectFiles: Boolean,
    onStartSelection: () -> Unit,
    onCancelSelection: () -> Unit,
    onDownloadSelected: () -> Unit,
) {
    val leftText =
        if (root == null) {
            stringResource(R.string.transfers_browser_roots_hint)
        } else if (browser.path.isEmpty()) {
            root.name
        } else {
            stringResource(R.string.transfers_browser_path_nested, root.name, browser.path)
        }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = leftText,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                color = ControlPcColors.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (selectionMode) {
                TextButton(
                    onClick = onCancelSelection,
                    modifier = Modifier.testTag("transfers-browser-cancel-selection"),
                ) {
                    Text(stringResource(R.string.cancel))
                }
            } else {
                TextButton(
                    onClick = { callbacks.dispatch(TransfersAction.RefreshBrowser) },
                    enabled = !browser.loading && browser.deletingPath == null,
                    modifier = Modifier.testTag("transfers-browser-refresh"),
                ) {
                    Text(stringResource(R.string.transfers_refresh))
                }
            }
        }

        if (browser.mode == BrowserMode.UploadDestination) {
            if (root == null) {
                Text(
                    text =
                        pluralStringResource(
                            R.plurals.transfers_pending_files,
                            browser.pendingUploads.size,
                            browser.pendingUploads.size,
                        ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = ControlPcColors.Teal,
                )
                Text(
                    text = stringResource(R.string.transfers_browser_upload_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = ControlPcColors.TextSecondary,
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text =
                            pluralStringResource(
                                R.plurals.transfers_pending_files,
                                browser.pendingUploads.size,
                                browser.pendingUploads.size,
                            ),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                        color = ControlPcColors.Teal,
                    )
                    Button(
                        onClick = { callbacks.dispatch(TransfersAction.EnqueueUploads) },
                        enabled = actionsEnabled && browser.pendingUploads.isNotEmpty(),
                        modifier = Modifier.testTag("transfers-browser-upload-here"),
                    ) {
                        Text(stringResource(R.string.transfers_upload_here))
                    }
                }
            }
        } else if (root != null) {
            if (selectionMode) {
                Text(
                    text = stringResource(R.string.transfers_browser_select_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = ControlPcColors.TextSecondary,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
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
                        color = ControlPcColors.Teal,
                    )
                    Button(
                        onClick = onDownloadSelected,
                        enabled = actionsEnabled && selectedCount > 0,
                        modifier = Modifier.testTag("transfers-browser-download-selected"),
                    ) {
                        Text(
                            if (selectedCount > 0) {
                                pluralStringResource(
                                    R.plurals.transfers_browser_download_selected,
                                    selectedCount,
                                    selectedCount,
                                )
                            } else {
                                stringResource(R.string.transfers_action_download)
                            },
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.transfers_browser_download_hint),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        color = ControlPcColors.TextSecondary,
                    )
                    TextButton(
                        onClick = onStartSelection,
                        enabled = actionsEnabled && canSelectFiles,
                        modifier = Modifier.testTag("transfers-browser-select"),
                    ) {
                        Text(stringResource(R.string.transfers_browser_select))
                    }
                }
            }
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
                .clickable(
                    enabled = actionsEnabled,
                    onClickLabel = openLabel,
                    role = Role.Button,
                    onClick = { callbacks.dispatch(TransfersAction.OpenRoot(root)) },
                ),
        colors = CardDefaults.cardColors(containerColor = ControlPcColors.Surface),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = root.name,
                style = MaterialTheme.typography.titleMedium,
                color = ControlPcColors.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(R.string.transfers_browser_root_kind),
                style = MaterialTheme.typography.labelMedium,
                color = ControlPcColors.Teal,
            )
            Text(
                text = root.path,
                style = MaterialTheme.typography.bodySmall,
                color = ControlPcColors.TextSecondary,
                maxLines = 2,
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
            .testTag("entry-${entry.path}")
            .then(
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
        colors = CardDefaults.cardColors(containerColor = ControlPcColors.Surface),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (selectable) {
                Checkbox(
                    checked = selected,
                    onCheckedChange = null,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = entry.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = ControlPcColors.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = browserEntryMeta(entry),
                    style = MaterialTheme.typography.bodySmall,
                    color = ControlPcColors.TextSecondary,
                )
                if (!selectionMode) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        when {
                            entry.kind == RemoteEntryKind.Directory -> {
                                TextButton(
                                    onClick = {
                                        callbacks.dispatch(TransfersAction.OpenDirectory(entry))
                                    },
                                    enabled = actionsEnabled,
                                    modifier = Modifier.testTag("entry-open-${entry.path}"),
                                    colors =
                                        ButtonDefaults.textButtonColors(
                                            contentColor = ControlPcColors.Teal,
                                        ),
                                ) {
                                    Text(stringResource(R.string.transfers_action_open))
                                }
                            }

                            mode == BrowserMode.Download -> {
                                TextButton(
                                    onClick = {
                                        callbacks.dispatch(
                                            TransfersAction.StartDownloads(listOf(entry)),
                                        )
                                    },
                                    enabled = actionsEnabled,
                                    modifier = Modifier.testTag("entry-download-${entry.path}"),
                                    colors =
                                        ButtonDefaults.textButtonColors(
                                            contentColor = ControlPcColors.Teal,
                                        ),
                                ) {
                                    Text(stringResource(R.string.transfers_action_download))
                                }
                            }

                            else -> Unit
                        }
                        TextButton(
                            onClick = { callbacks.requestDelete(entry) },
                            enabled = actionsEnabled,
                            modifier = Modifier.testTag("entry-delete-${entry.path}"),
                            colors =
                                ButtonDefaults.textButtonColors(
                                    contentColor = ControlPcColors.Error,
                                ),
                        ) {
                            Text(stringResource(R.string.transfers_action_delete))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun browserEntryMeta(entry: RemoteEntry): String {
    val kindText =
        if (entry.kind == RemoteEntryKind.Directory) {
            stringResource(R.string.transfers_browser_folder_kind)
        } else {
            stringResource(R.string.transfers_browser_file_kind)
        }
    val sizeText = entry.sizeBytes?.let(::formatTransferSize)
    val kindAndSize =
        if (sizeText == null) {
            kindText
        } else {
            stringResource(R.string.transfers_meta_format, kindText, sizeText)
        }
    return stringResource(
        R.string.transfers_meta_format,
        kindAndSize,
        formatTransferDate(entry.modifiedAtUtcMillis),
    )
}
