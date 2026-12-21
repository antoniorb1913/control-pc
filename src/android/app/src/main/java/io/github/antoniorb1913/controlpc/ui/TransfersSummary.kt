@file:Suppress("MagicNumber")

package io.github.antoniorb1913.controlpc.ui

import io.github.antoniorb1913.controlpc.files.DownloadTask
import io.github.antoniorb1913.controlpc.files.DownloadTaskStatus
import io.github.antoniorb1913.controlpc.files.FilesUiState
import io.github.antoniorb1913.controlpc.files.RemoteFileTransfer
import io.github.antoniorb1913.controlpc.files.UploadTask
import io.github.antoniorb1913.controlpc.files.UploadTaskStatus
import kotlin.math.roundToInt

internal sealed interface ActiveTransfer {
    val displayName: String
    val transferredBytes: Long
    val totalBytes: Long?

    data class Upload(
        val task: UploadTask,
    ) : ActiveTransfer {
        override val displayName: String
            get() = task.displayName
        override val transferredBytes: Long
            get() = task.transferredBytes
        override val totalBytes: Long
            get() = task.sizeBytes
    }

    data class Download(
        val task: DownloadTask,
    ) : ActiveTransfer {
        override val displayName: String
            get() = task.displayName
        override val transferredBytes: Long
            get() = task.transferredBytes
        override val totalBytes: Long?
            get() = task.totalBytes
    }
}

internal sealed interface DashboardTransferStatus {
    data object PermissionRequired : DashboardTransferStatus

    data class NeedsAttention(
        val count: Int,
    ) : DashboardTransferStatus

    data class Active(
        val transfer: ActiveTransfer,
    ) : DashboardTransferStatus

    data object Unavailable : DashboardTransferStatus

    data object Loading : DashboardTransferStatus

    data class Latest(
        val transfer: RemoteFileTransfer,
    ) : DashboardTransferStatus

    data object Empty : DashboardTransferStatus
}

internal fun FilesUiState.primaryActiveTransfer(): ActiveTransfer? {
    val upload =
        uploads.firstOrNull {
            it.status == UploadTaskStatus.Hashing || it.status == UploadTaskStatus.Uploading
        }
    if (upload != null) {
        return ActiveTransfer.Upload(upload)
    }
    val activeDownload =
        downloads.firstOrNull {
            it.status == DownloadTaskStatus.Starting || it.status == DownloadTaskStatus.Downloading
        }
    return activeDownload?.let(ActiveTransfer::Download)
}

internal fun FilesUiState.attentionTaskCount(): Int {
    val failedDownloads = downloads.count { task -> task.status == DownloadTaskStatus.Failed }
    return uploads.count { task ->
        task.status == UploadTaskStatus.Conflict ||
            task.status == UploadTaskStatus.Paused ||
            task.status == UploadTaskStatus.Failed
    } + failedDownloads
}

internal fun FilesUiState.queuedUploadCount(): Int = uploads.count { task -> task.status == UploadTaskStatus.Queued }

internal fun FilesUiState.latestRecentTransfer(): RemoteFileTransfer? =
    recent.transfers.maxByOrNull { transfer -> transfer.updatedAtUtcMillis }

internal fun FilesUiState.dashboardTransferStatus(): DashboardTransferStatus {
    val attention = attentionTaskCount()
    val active = primaryActiveTransfer()
    return when {
        !hasFilesPermission -> DashboardTransferStatus.PermissionRequired
        attention > 0 -> DashboardTransferStatus.NeedsAttention(attention)
        active != null -> DashboardTransferStatus.Active(active)
        recent.error != null -> DashboardTransferStatus.Unavailable
        !recent.loaded -> DashboardTransferStatus.Loading
        else ->
            latestRecentTransfer()?.let(DashboardTransferStatus::Latest)
                ?: DashboardTransferStatus.Empty
    }
}

internal fun ActiveTransfer.progressFractionOrNull(): Float? =
    when (this) {
        is ActiveTransfer.Upload ->
            if (task.status == UploadTaskStatus.Uploading) {
                progressFraction(task.transferredBytes, task.sizeBytes)
            } else {
                null
            }

        is ActiveTransfer.Download ->
            if (task.status == DownloadTaskStatus.Downloading) {
                task.totalBytes
                    ?.takeIf { total -> total > 0 }
                    ?.let { total -> progressFraction(task.transferredBytes, total) }
            } else {
                null
            }
    }

internal fun ActiveTransfer.progressPercentOrNull(): Int? =
    progressFractionOrNull()?.let { fraction ->
        (fraction * 100f).roundToInt().coerceIn(0, 100)
    }

internal fun ActiveTransfer.stableKey(): String =
    when (this) {
        is ActiveTransfer.Upload -> "upload:${task.id}"
        is ActiveTransfer.Download -> "download:${task.id}"
    }
