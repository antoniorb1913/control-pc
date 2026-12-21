@file:Suppress("MagicNumber", "TooManyFunctions")

package io.github.antoniorb1913.controlpc.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.files.DownloadTask
import io.github.antoniorb1913.controlpc.files.DownloadTaskStatus
import io.github.antoniorb1913.controlpc.files.FileTransferDirection
import io.github.antoniorb1913.controlpc.files.FileTransferStatus
import io.github.antoniorb1913.controlpc.files.FilesFailure
import io.github.antoniorb1913.controlpc.files.RemoteFileTransfer
import io.github.antoniorb1913.controlpc.files.TransfersAction
import io.github.antoniorb1913.controlpc.files.UploadTask
import io.github.antoniorb1913.controlpc.files.UploadTaskStatus
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcColors

@Composable
internal fun TransfersNoticeCard(
    title: String?,
    message: String,
    accent: Color,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = ControlPcColors.Surface),
    ) {
        Column(
            modifier = Modifier.padding(TRANSFER_CARD_PADDING),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (title != null) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = accent,
                )
            }
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = ControlPcColors.TextSecondary,
            )
            action?.invoke()
        }
    }
}

@Composable
internal fun TransfersSectionTitle(
    title: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = title,
        modifier = modifier,
        style = MaterialTheme.typography.titleLarge,
        color = ControlPcColors.TextPrimary,
    )
}

@Composable
internal fun TransferActionCard(
    title: String,
    description: String,
    glyph: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = ControlPcColors.Surface),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(TRANSFER_CARD_PADDING),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.16f))
                        .clearAndSetSemantics {},
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = glyph,
                    style = MaterialTheme.typography.titleLarge,
                    color = accent,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = ControlPcColors.TextPrimary,
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = ControlPcColors.TextSecondary,
                )
            }
        }
    }
}

@Composable
internal fun UploadTaskCard(
    task: UploadTask,
    callbacks: TransfersCallbacks,
    modifier: Modifier = Modifier,
) {
    val detailsLabel = stringResource(R.string.dashboard_details)
    Card(
        modifier = modifier.fillMaxWidth().testTag("upload-card-${task.id}"),
        colors = CardDefaults.cardColors(containerColor = ControlPcColors.Surface),
    ) {
        Column {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable(
                            onClickLabel = detailsLabel,
                            role = Role.Button,
                            onClick = { callbacks.openDetail(TransferDetailTarget.Upload(task.id)) },
                        ).padding(TRANSFER_CARD_PADDING),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                UploadTaskSummary(task)
            }
            UploadTaskActions(
                task = task,
                callbacks = callbacks,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun UploadTaskSummary(task: UploadTask) {
    TransferMetaLine(
        directionText = transferDirectionText(FileTransferDirection.Upload),
        statusText = uploadStatusText(task.status),
        statusColor = uploadStatusColor(task.status),
    )
    Text(
        text = task.displayName,
        style = MaterialTheme.typography.titleMedium,
        color = ControlPcColors.TextPrimary,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
    Text(
        text = uploadDestinationText(task),
        style = MaterialTheme.typography.bodySmall,
        color = ControlPcColors.TextSecondary,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
    UploadTaskProgress(task)
    UploadTaskFailure(task)
}

@Composable
private fun UploadTaskProgress(task: UploadTask) {
    val showProgressBar =
        task.status == UploadTaskStatus.Hashing ||
            task.status == UploadTaskStatus.Uploading ||
            (
                (task.status == UploadTaskStatus.Paused || task.status == UploadTaskStatus.Failed) &&
                    task.transferredBytes > 0
            )
    if (!showProgressBar) {
        return
    }
    if (task.status == UploadTaskStatus.Hashing) {
        TransferProgressBar(progress = null, modifier = Modifier.fillMaxWidth())
        return
    }
    TransferProgressBar(
        progress = progressFraction(task.transferredBytes, task.sizeBytes),
        modifier = Modifier.fillMaxWidth(),
    )
    Text(
        text = transferProgressText(task.transferredBytes, task.sizeBytes),
        style = MaterialTheme.typography.bodySmall,
        color = ControlPcColors.TextSecondary,
    )
}

@Composable
private fun UploadTaskFailure(task: UploadTask) {
    val failure = task.failure ?: return
    if (task.status != UploadTaskStatus.Conflict &&
        task.status != UploadTaskStatus.Paused &&
        task.status != UploadTaskStatus.Failed
    ) {
        return
    }
    Text(
        text = filesFailureText(failure),
        style = MaterialTheme.typography.bodySmall,
        color = ControlPcColors.Error,
    )
}

@Composable
internal fun UploadTaskActions(
    task: UploadTask,
    callbacks: TransfersCallbacks,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when (task.status) {
            UploadTaskStatus.Conflict -> {
                TextButton(
                    onClick = { callbacks.requestOverwrite(task) },
                    modifier = Modifier.testTag("upload-overwrite-${task.id}"),
                    colors = ButtonDefaults.textButtonColors(contentColor = ControlPcColors.Teal),
                ) {
                    Text(stringResource(R.string.transfers_action_overwrite))
                }
            }

            UploadTaskStatus.Paused,
            UploadTaskStatus.Failed,
            -> {
                TextButton(
                    onClick = { callbacks.dispatch(TransfersAction.RetryUpload(task.id)) },
                    modifier = Modifier.testTag("upload-retry-${task.id}"),
                    colors = ButtonDefaults.textButtonColors(contentColor = ControlPcColors.Teal),
                ) {
                    Text(stringResource(R.string.transfers_retry))
                }
            }

            else -> Unit
        }
        TextButton(
            onClick = { callbacks.dispatch(TransfersAction.RemoveUpload(task.id)) },
            modifier = Modifier.testTag("upload-remove-${task.id}"),
            colors = ButtonDefaults.textButtonColors(contentColor = ControlPcColors.TextSecondary),
        ) {
            Text(stringResource(R.string.transfers_action_remove))
        }
    }
}

@Composable
internal fun DownloadTaskCard(
    task: DownloadTask,
    callbacks: TransfersCallbacks,
    modifier: Modifier = Modifier,
) {
    val detailsLabel = stringResource(R.string.dashboard_details)
    Card(
        modifier = modifier.fillMaxWidth().testTag("download-card-${task.id}"),
        colors = CardDefaults.cardColors(containerColor = ControlPcColors.Surface),
    ) {
        Column {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable(
                            onClickLabel = detailsLabel,
                            role = Role.Button,
                            onClick = { callbacks.openDetail(TransferDetailTarget.Download(task.id)) },
                        ).padding(TRANSFER_CARD_PADDING),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                DownloadTaskSummary(task)
            }
            DownloadTaskActions(
                task = task,
                callbacks = callbacks,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun DownloadTaskSummary(task: DownloadTask) {
    TransferMetaLine(
        directionText = transferDirectionText(FileTransferDirection.Download),
        statusText = downloadStatusText(task.status),
        statusColor = downloadStatusColor(task.status),
    )
    Text(
        text = task.displayName,
        style = MaterialTheme.typography.titleMedium,
        color = ControlPcColors.TextPrimary,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
    Text(
        text = downloadSourceText(task),
        style = MaterialTheme.typography.bodySmall,
        color = ControlPcColors.TextSecondary,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
    DownloadTaskProgress(task)
    if (task.status == DownloadTaskStatus.Failed) {
        task.failure?.let { failure ->
            Text(
                text = filesFailureText(failure),
                style = MaterialTheme.typography.bodySmall,
                color = ControlPcColors.Error,
            )
        }
    }
    if (task.status == DownloadTaskStatus.Completed) {
        Text(
            text = downloadSavedText(task),
            style = MaterialTheme.typography.bodySmall,
            color = ControlPcColors.Teal,
        )
    }
}

@Composable
private fun DownloadTaskProgress(task: DownloadTask) {
    val showProgressBar =
        task.status == DownloadTaskStatus.Starting ||
            task.status == DownloadTaskStatus.Downloading ||
            (task.status == DownloadTaskStatus.Failed && task.transferredBytes > 0)
    if (!showProgressBar) {
        return
    }
    if (task.status == DownloadTaskStatus.Starting) {
        TransferProgressBar(progress = null, modifier = Modifier.fillMaxWidth())
        return
    }
    TransferProgressBar(
        progress = progressFraction(task.transferredBytes, task.totalBytes ?: 0L),
        modifier = Modifier.fillMaxWidth(),
    )
    Text(
        text = transferProgressText(task.transferredBytes, task.totalBytes),
        style = MaterialTheme.typography.bodySmall,
        color = ControlPcColors.TextSecondary,
    )
}

@Composable
internal fun DownloadTaskActions(
    task: DownloadTask,
    callbacks: TransfersCallbacks,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (task.status == DownloadTaskStatus.Failed) {
            TextButton(
                onClick = { callbacks.dispatch(TransfersAction.RetryDownload(task.id)) },
                modifier = Modifier.testTag("download-retry-${task.id}"),
                colors = ButtonDefaults.textButtonColors(contentColor = ControlPcColors.Teal),
            ) {
                Text(stringResource(R.string.transfers_retry))
            }
        }
        TextButton(
            onClick = { callbacks.dispatch(TransfersAction.DismissDownload(task.id)) },
            modifier = Modifier.testTag("download-remove-${task.id}"),
            colors = ButtonDefaults.textButtonColors(contentColor = ControlPcColors.TextSecondary),
        ) {
            Text(stringResource(R.string.transfers_action_remove))
        }
    }
}

@Composable
internal fun RecentTransferRow(
    transfer: RemoteFileTransfer,
    callbacks: TransfersCallbacks,
    modifier: Modifier = Modifier,
) {
    Card(
        onClick = { callbacks.openDetail(TransferDetailTarget.Remote(transfer.id)) },
        modifier = modifier.fillMaxWidth().testTag("recent-${transfer.id}"),
        colors = CardDefaults.cardColors(containerColor = ControlPcColors.Surface),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(TRANSFER_CARD_PADDING),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TransferMetaLine(
                    directionText = transferDirectionText(transfer.direction),
                    statusText = remoteTransferStatusText(transfer.status),
                    statusColor = remoteTransferStatusColor(transfer.status),
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = formatTransferDate(transfer.updatedAtUtcMillis),
                    style = MaterialTheme.typography.labelSmall,
                    color = ControlPcColors.TextSecondary,
                )
            }
            Text(
                text = transfer.name,
                style = MaterialTheme.typography.titleMedium,
                color = ControlPcColors.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = remotePathText(transfer.path),
                style = MaterialTheme.typography.bodySmall,
                color = ControlPcColors.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun TransferMetaLine(
    directionText: String,
    statusText: String,
    statusColor: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = directionText,
            style = MaterialTheme.typography.labelMedium,
            color = ControlPcColors.TextSecondary,
        )
        Text(
            text = statusText,
            style = MaterialTheme.typography.labelMedium,
            color = statusColor,
        )
    }
}

@Composable
internal fun TransferProgressBar(
    progress: Float?,
    modifier: Modifier = Modifier,
) {
    if (progress == null) {
        LinearProgressIndicator(
            modifier = modifier,
            color = ControlPcColors.Teal,
            trackColor = ControlPcColors.Track,
        )
    } else {
        LinearProgressIndicator(
            progress = { progress },
            modifier = modifier,
            color = ControlPcColors.Teal,
            trackColor = ControlPcColors.Track,
        )
    }
}

@Composable
internal fun TransfersFailureCard(
    failure: FilesFailure,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TransfersNoticeCard(
        title = null,
        message = filesFailureText(failure),
        accent = ControlPcColors.Error,
        modifier = modifier,
        action = {
            TextButton(onClick = onRetry, modifier = Modifier.testTag("transfers-failure-retry")) {
                Text(stringResource(R.string.transfers_retry))
            }
        },
    )
}

internal fun uploadStatusColor(status: UploadTaskStatus): Color =
    when (status) {
        UploadTaskStatus.Hashing,
        UploadTaskStatus.Uploading,
        -> ControlPcColors.Teal

        UploadTaskStatus.Conflict,
        UploadTaskStatus.Paused,
        -> ControlPcColors.Warning

        UploadTaskStatus.Failed -> ControlPcColors.Error
        UploadTaskStatus.Queued -> ControlPcColors.TextSecondary
    }

internal fun downloadStatusColor(status: DownloadTaskStatus): Color =
    when (status) {
        DownloadTaskStatus.Starting,
        DownloadTaskStatus.Downloading,
        -> ControlPcColors.Cyan

        DownloadTaskStatus.Failed -> ControlPcColors.Error
        DownloadTaskStatus.Completed -> ControlPcColors.Teal
    }

internal fun remoteTransferStatusColor(status: FileTransferStatus): Color =
    when (status) {
        FileTransferStatus.InProgress -> ControlPcColors.Cyan
        FileTransferStatus.Completed -> ControlPcColors.Teal
        FileTransferStatus.Failed -> ControlPcColors.Error
        FileTransferStatus.Cancelled -> ControlPcColors.Offline
    }

private val TRANSFER_CARD_PADDING = 16.dp
