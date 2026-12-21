@file:Suppress("ComplexCondition", "CyclomaticComplexMethod", "LongMethod")

package io.github.antoniorb1913.controlpc.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.files.FilesUiState
import io.github.antoniorb1913.controlpc.files.TransfersAction
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcColors

@Composable
internal fun TransfersHomeContent(
    state: FilesUiState,
    callbacks: TransfersCallbacks,
    modifier: Modifier = Modifier,
) {
    val hasLocalTransfers = state.uploads.isNotEmpty() || state.downloads.isNotEmpty()

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("transfers-home"),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                text = stringResource(R.string.dashboard_transfers_body),
                style = MaterialTheme.typography.bodyMedium,
                color = ControlPcColors.TextSecondary,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TransferActionCard(
                    title = stringResource(R.string.transfers_download_action),
                    description = stringResource(R.string.transfers_download_action_description),
                    glyph = "↓",
                    accent = ControlPcColors.Cyan,
                    onClick = { callbacks.dispatch(TransfersAction.OpenDownloadBrowser) },
                    modifier = Modifier.testTag("transfers-download-action"),
                )
                TransferActionCard(
                    title = stringResource(R.string.transfers_upload_action),
                    description = stringResource(R.string.transfers_upload_action_description),
                    glyph = "↑",
                    accent = ControlPcColors.Teal,
                    onClick = callbacks.pickFiles,
                    modifier = Modifier.testTag("transfers-upload-action"),
                )
            }
        }

        if (hasLocalTransfers) {
            item {
                TransfersSectionTitle(
                    title = stringResource(R.string.transfers_section_local),
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            items(state.downloads, key = { task -> "download-${task.id}" }) { download ->
                DownloadTaskCard(task = download, callbacks = callbacks)
            }
            items(state.uploads, key = { task -> "upload-${task.id}" }) { task ->
                UploadTaskCard(task = task, callbacks = callbacks)
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TransfersSectionTitle(
                    title = stringResource(R.string.transfers_section_recent),
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = { callbacks.dispatch(TransfersAction.RefreshRecent) },
                    enabled = !state.recent.loading,
                    modifier = Modifier.testTag("transfers-refresh-recent"),
                ) {
                    Text(stringResource(R.string.transfers_refresh))
                }
            }
        }

        if (state.recent.loading) {
            item {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth().testTag("transfers-recent-loading"),
                ) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = ControlPcColors.Teal,
                        trackColor = ControlPcColors.Track,
                    )
                    if (!state.recent.loaded) {
                        Text(
                            text = stringResource(R.string.transfers_recent_loading),
                            style = MaterialTheme.typography.bodySmall,
                            color = ControlPcColors.TextSecondary,
                        )
                    }
                }
            }
        }

        state.recent.error?.let { failure ->
            item {
                TransfersFailureCard(
                    failure = failure,
                    onRetry = { callbacks.dispatch(TransfersAction.RefreshRecent) },
                    modifier = Modifier.testTag("transfers-recent-error"),
                )
            }
        }

        if (state.recent.error == null &&
            state.recent.loaded &&
            state.recent.transfers.isEmpty() &&
            !state.recent.loading
        ) {
            item {
                TransfersNoticeCard(
                    title = null,
                    message = stringResource(R.string.transfers_recent_empty),
                    accent = ControlPcColors.Teal,
                    modifier = Modifier.testTag("transfers-recent-empty"),
                )
            }
        }

        items(state.recent.transfers, key = { transfer -> "recent-${transfer.id}" }) { transfer ->
            RecentTransferRow(transfer = transfer, callbacks = callbacks)
        }
    }
}
