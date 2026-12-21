package io.github.antoniorb1913.controlpc.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ButtonDefaults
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
import io.github.antoniorb1913.controlpc.files.FileTransferStatus
import io.github.antoniorb1913.controlpc.files.FilesUiState
import io.github.antoniorb1913.controlpc.files.RecentTransfersState
import io.github.antoniorb1913.controlpc.files.TransfersAction
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcColors

@Composable
internal fun TransfersHomeContent(
    state: FilesUiState,
    callbacks: TransfersCallbacks,
    modifier: Modifier = Modifier,
) {
    val hasLocalTransfers = state.uploads.isNotEmpty() || state.downloads.isNotEmpty()

    BoxWithConstraints(modifier = modifier.fillMaxSize().testTag("transfers-home")) {
        if (hasLocalTransfers && maxWidth >= HOME_TWO_COLUMNS_MIN_WIDTH) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                LazyColumn(
                    modifier =
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("transfers-local-column"),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    localTransferItems(state, callbacks)
                }
                LazyColumn(
                    modifier =
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("transfers-recent-column"),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    recentTransferItems(state, callbacks)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().testTag("transfers-home-list"),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (hasLocalTransfers) {
                    localTransferItems(state, callbacks)
                    item(key = "local-divider") {
                        Spacer(Modifier.height(4.dp))
                    }
                }
                recentTransferItems(state, callbacks)
            }
        }
    }
}

private fun LazyListScope.localTransferItems(
    state: FilesUiState,
    callbacks: TransfersCallbacks,
) {
    item(key = "local-title") {
        TransfersSectionTitle(
            title = stringResource(R.string.transfers_section_local),
            modifier = Modifier.padding(top = 6.dp),
        )
    }
    items(state.downloads, key = { task -> "download-${task.id}" }) { download ->
        DownloadTaskCard(task = download, callbacks = callbacks)
    }
    items(state.uploads, key = { task -> "upload-${task.id}" }) { upload ->
        UploadTaskCard(task = upload, callbacks = callbacks)
    }
}

private fun LazyListScope.recentTransferItems(
    state: FilesUiState,
    callbacks: TransfersCallbacks,
) {
    val recent = state.recent
    item(key = "recent-header") {
        RecentTransferHeader(recent = recent, callbacks = callbacks)
    }
    if (recent.loading || recent.mutating) {
        item(key = "recent-progress") {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().testTag("transfers-recent-progress"),
                color = ControlPcColors.Teal,
                trackColor = ControlPcColors.Track,
            )
        }
    }
    if (recent.loading && !recent.loaded) {
        item(key = "recent-loading-label") {
            Text(
                text = stringResource(R.string.transfers_recent_loading),
                style = MaterialTheme.typography.bodySmall,
                color = ControlPcColors.TextSecondary,
                modifier = Modifier.testTag("transfers-recent-loading"),
            )
        }
    }
    recent.error?.let { failure ->
        item(key = "recent-error") {
            TransfersFailureCard(
                failure = failure,
                onRetry = { callbacks.dispatch(TransfersAction.RefreshRecent) },
                modifier = Modifier.testTag("transfers-recent-error"),
            )
        }
    }
    if (recent.showsEmptyState()) {
        item(key = "recent-empty") {
            TransfersNoticeCard(
                title = null,
                message = stringResource(R.string.transfers_recent_empty),
                accent = ControlPcColors.Teal,
                modifier = Modifier.testTag("transfers-recent-empty"),
            )
        }
    }
    items(recent.transfers, key = { transfer -> "recent-${transfer.id}" }) { transfer ->
        RecentTransferRow(transfer = transfer, callbacks = callbacks)
    }
}

private fun RecentTransfersState.showsEmptyState(): Boolean =
    when {
        error != null -> false
        !loaded -> false
        loading -> false
        mutating -> false
        else -> transfers.isEmpty()
    }

@Composable
private fun RecentTransferHeader(
    recent: RecentTransfersState,
    callbacks: TransfersCallbacks,
) {
    val busy = recent.loading || recent.mutating
    val hasFinishedTransfers = recent.transfers.any { transfer -> transfer.status != FileTransferStatus.InProgress }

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
            enabled = !busy,
            modifier = Modifier.testTag("transfers-refresh-recent"),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
        ) {
            Text(
                text = stringResource(R.string.transfers_refresh),
                style = MaterialTheme.typography.labelLarge,
            )
        }
        if (hasFinishedTransfers) {
            TextButton(
                onClick = callbacks.requestClearHistory,
                enabled = !busy,
                modifier = Modifier.testTag("transfers-clear-recent"),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                colors =
                    ButtonDefaults.textButtonColors(
                        contentColor = ControlPcColors.Error,
                    ),
            ) {
                Text(
                    text = stringResource(R.string.transfers_clear_history),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

private val HOME_TWO_COLUMNS_MIN_WIDTH = 600.dp
