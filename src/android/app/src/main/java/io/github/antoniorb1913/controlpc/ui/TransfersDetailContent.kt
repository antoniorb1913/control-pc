@file:Suppress("LongMethod", "MagicNumber")

package io.github.antoniorb1913.controlpc.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.files.DownloadTask
import io.github.antoniorb1913.controlpc.files.DownloadTaskStatus
import io.github.antoniorb1913.controlpc.files.FileTransferDirection
import io.github.antoniorb1913.controlpc.files.FileTransferStatus
import io.github.antoniorb1913.controlpc.files.RemoteFileTransfer
import io.github.antoniorb1913.controlpc.files.UploadTask
import io.github.antoniorb1913.controlpc.files.UploadTaskStatus
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcColors

@Composable
internal fun TransfersDetailContent(
    detail: TransferDetail,
    callbacks: TransfersCallbacks,
    modifier: Modifier = Modifier,
    historyDeleteEnabled: Boolean = true,
) {
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp)
                .testTag("transfers-detail"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        when (detail) {
            is TransferDetail.Upload -> UploadDetail(detail.task, callbacks)
            is TransferDetail.Download -> DownloadDetail(detail.task, callbacks)
            is TransferDetail.Remote -> {
                RemoteDetail(detail.transfer)
                if (detail.transfer.status != FileTransferStatus.InProgress) {
                    InteriorTextButton(
                        text = stringResource(R.string.transfers_delete_history_entry),
                        onClick = { callbacks.requestDeleteHistory(detail.transfer) },
                        accent = ControlPcColors.Error,
                        compact = true,
                        enabled = historyDeleteEnabled,
                        modifier = Modifier.testTag("transfers-detail-delete-history"),
                    )
                }
            }
        }
    }
}

@Composable
private fun UploadDetail(
    task: UploadTask,
    callbacks: TransfersCallbacks,
) {
    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .interiorGlassPanel(
                    accent = ControlPcColors.TransferAccent,
                    cornerRadius = TRANSFER_DETAIL_CORNER_RADIUS,
                ),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = RoundedCornerShape(TRANSFER_DETAIL_CORNER_RADIUS),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TransferMetaLine(
                directionText = transferDirectionText(FileTransferDirection.Upload),
                statusText = uploadStatusText(task.status),
                statusColor = uploadStatusColor(task.status),
            )
            Text(
                text = task.displayName,
                style = MaterialTheme.typography.headlineSmall,
                color = ControlPcColors.TextPrimary,
            )
            UploadDetailProgress(task)
            DetailRow(
                label = stringResource(R.string.transfers_detail_size),
                value = formatTransferSize(task.sizeBytes),
            )
            DetailRow(
                label = stringResource(R.string.transfers_detail_source),
                value = stringResource(R.string.transfers_source_mobile),
            )
            DetailRow(
                label = stringResource(R.string.transfers_detail_destination),
                value = uploadDestinationText(task),
            )
            task.failure?.let { failure ->
                DetailRow(
                    label = stringResource(R.string.transfers_detail_error),
                    value = filesFailureText(failure),
                    valueColor = ControlPcColors.Error,
                )
            }
            UploadTaskActions(
                task = task,
                callbacks = callbacks,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun UploadDetailProgress(task: UploadTask) {
    TransferProgressBar(
        progress =
            if (task.status == UploadTaskStatus.Hashing) {
                null
            } else {
                progressFraction(task.transferredBytes, task.sizeBytes)
            },
        modifier = Modifier.fillMaxWidth(),
    )
    Text(
        text = transferProgressText(task.transferredBytes, task.sizeBytes),
        style = MaterialTheme.typography.bodySmall,
        color = ControlPcColors.TextSecondary,
    )
}

@Composable
private fun DownloadDetail(
    task: DownloadTask,
    callbacks: TransfersCallbacks,
) {
    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .interiorGlassPanel(
                    accent = ControlPcColors.TransferAccent,
                    cornerRadius = TRANSFER_DETAIL_CORNER_RADIUS,
                ),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = RoundedCornerShape(TRANSFER_DETAIL_CORNER_RADIUS),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TransferMetaLine(
                directionText = transferDirectionText(FileTransferDirection.Download),
                statusText = downloadStatusText(task.status),
                statusColor = downloadStatusColor(task.status),
            )
            Text(
                text = task.displayName,
                style = MaterialTheme.typography.headlineSmall,
                color = ControlPcColors.TextPrimary,
            )
            DownloadDetailProgress(task)
            DetailRow(
                label = stringResource(R.string.transfers_detail_size),
                value = formatTransferSize(task.totalBytes ?: task.transferredBytes),
            )
            DetailRow(
                label = stringResource(R.string.transfers_detail_source),
                value = downloadSourceText(task),
            )
            DetailRow(
                label = stringResource(R.string.transfers_detail_destination),
                value = stringResource(R.string.transfers_source_mobile),
            )
            if (task.status == DownloadTaskStatus.Completed) {
                Text(
                    text = downloadSavedText(task),
                    style = MaterialTheme.typography.bodyMedium,
                    color = ControlPcColors.Teal,
                )
            }
            task.failure?.let { failure ->
                DetailRow(
                    label = stringResource(R.string.transfers_detail_error),
                    value = filesFailureText(failure),
                    valueColor = ControlPcColors.Error,
                )
            }
            DownloadTaskActions(
                task = task,
                callbacks = callbacks,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun DownloadDetailProgress(task: DownloadTask) {
    TransferProgressBar(
        progress =
            if (task.status == DownloadTaskStatus.Starting) {
                null
            } else {
                progressFraction(task.transferredBytes, task.totalBytes ?: 0L)
            },
        modifier = Modifier.fillMaxWidth(),
    )
    Text(
        text = transferProgressText(task.transferredBytes, task.totalBytes),
        style = MaterialTheme.typography.bodySmall,
        color = ControlPcColors.TextSecondary,
    )
}

@Composable
private fun RemoteDetail(transfer: RemoteFileTransfer) {
    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .interiorGlassPanel(
                    accent = ControlPcColors.TransferAccent,
                    cornerRadius = TRANSFER_DETAIL_CORNER_RADIUS,
                ),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = RoundedCornerShape(TRANSFER_DETAIL_CORNER_RADIUS),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TransferMetaLine(
                directionText = transferDirectionText(transfer.direction),
                statusText = remoteTransferStatusText(transfer.status),
                statusColor = remoteTransferStatusColor(transfer.status),
            )
            Text(
                text = transfer.name,
                style = MaterialTheme.typography.headlineSmall,
                color = ControlPcColors.TextPrimary,
            )
            TransferProgressBar(
                progress = progressFraction(transfer.transferredBytes, transfer.totalBytes),
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = transferProgressText(transfer.transferredBytes, transfer.totalBytes),
                style = MaterialTheme.typography.bodySmall,
                color = ControlPcColors.TextSecondary,
            )
            DetailRow(
                label = stringResource(R.string.transfers_detail_size),
                value = formatTransferSize(transfer.totalBytes),
            )
            DetailRow(
                label = stringResource(R.string.transfers_detail_path),
                value = remotePathText(transfer.path),
            )
            DetailRow(
                label = stringResource(R.string.transfers_detail_created),
                value = formatTransferDate(transfer.createdAtUtcMillis),
            )
            DetailRow(
                label = stringResource(R.string.transfers_detail_updated),
                value = formatTransferDate(transfer.updatedAtUtcMillis),
            )
            transfer.completedAtUtcMillis?.let { completedAt ->
                DetailRow(
                    label = stringResource(R.string.transfers_detail_finished),
                    value = formatTransferDate(completedAt),
                )
            }
            transfer.errorCode?.let { errorCode ->
                DetailRow(
                    label = stringResource(R.string.transfers_detail_error),
                    value = remoteTransferErrorText(errorCode),
                    valueColor = ControlPcColors.Error,
                )
            }
        }
    }
}

@Composable
private fun DetailRow(
    label: String,
    value: String,
    valueColor: Color = ControlPcColors.TextPrimary,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = label,
            modifier = Modifier.width(96.dp),
            style = MaterialTheme.typography.labelMedium,
            color = ControlPcColors.TextSecondary,
        )
        Text(
            text = value,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = valueColor,
        )
    }
}

private val TRANSFER_DETAIL_CORNER_RADIUS = 22.dp
