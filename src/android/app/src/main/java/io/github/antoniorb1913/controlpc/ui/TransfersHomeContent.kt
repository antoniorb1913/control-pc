package io.github.antoniorb1913.controlpc.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
    compact: Boolean = false,
) {
    val hasLocalTransfers = state.uploads.isNotEmpty() || state.downloads.isNotEmpty()

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("transfers-home-list"),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (hasLocalTransfers) {
            localTransferItems(state, callbacks)
            item(key = "local-divider") {
                Spacer(Modifier.height(4.dp))
            }
        }
        recentTransferItems(state, callbacks, compact)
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
    compact: Boolean,
) {
    val recent = state.recent
    item(key = "recent-header") {
        RecentTransferHeader(recent = recent, callbacks = callbacks, compact = compact)
    }
    if (recent.loading || recent.mutating) {
        item(key = "recent-progress") {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().testTag("transfers-recent-progress"),
                color = ControlPcColors.TransferAccent,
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
                accent = ControlPcColors.TransferAccent,
                modifier = Modifier.testTag("transfers-recent-empty"),
            )
        }
    }
    items(recent.transfers, key = { transfer -> "recent-${transfer.id}" }) { transfer ->
        RecentTransferRow(transfer = transfer, callbacks = callbacks, compact = compact)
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
    compact: Boolean = false,
) {
    val busy = recent.loading || recent.mutating
    val hasFinishedTransfers = recent.transfers.any { transfer -> transfer.status != FileTransferStatus.InProgress }
    val actions: @Composable () -> Unit = {
        InteriorTextButton(
            text = stringResource(R.string.transfers_refresh),
            onClick = { callbacks.dispatch(TransfersAction.RefreshRecent) },
            accent = ControlPcColors.TransferAccent,
            enabled = !busy,
            compact = true,
            modifier = Modifier.testTag("transfers-refresh-recent"),
        )
        if (hasFinishedTransfers) {
            InteriorTextButton(
                text = stringResource(R.string.transfers_clear_history),
                onClick = callbacks.requestClearHistory,
                accent = ControlPcColors.Error,
                enabled = !busy,
                compact = true,
                modifier = Modifier.testTag("transfers-clear-recent"),
            )
        }
    }

    if (compact) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            TransfersSectionTitle(title = stringResource(R.string.transfers_section_recent))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                actions()
            }
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TransfersSectionTitle(
                title = stringResource(R.string.transfers_section_recent),
                modifier = Modifier.weight(1f),
            )
            actions()
        }
    }
}
