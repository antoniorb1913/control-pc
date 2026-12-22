@file:Suppress("MagicNumber")

package io.github.antoniorb1913.controlpc.ui

import io.github.antoniorb1913.controlpc.files.DownloadTask
import io.github.antoniorb1913.controlpc.files.DownloadTaskStatus
import io.github.antoniorb1913.controlpc.files.FileTransferDirection
import io.github.antoniorb1913.controlpc.files.FilesUiState
import io.github.antoniorb1913.controlpc.files.TransferForegroundContent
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

internal fun FilesUiState.queuedUploadCount(): Int = uploads.count { task -> task.status == UploadTaskStatus.Queued }

internal fun FilesUiState.transferForegroundContent(): TransferForegroundContent? {
    val active = primaryActiveTransfer() ?: return null
    return TransferForegroundContent(
        taskKey = active.stableKey(),
        direction =
            when (active) {
                is ActiveTransfer.Upload -> FileTransferDirection.Upload
                is ActiveTransfer.Download -> FileTransferDirection.Download
            },
        displayName = active.displayName,
        progressPercent = active.progressPercentOrNull(),
        queuedUploadCount = if (active is ActiveTransfer.Upload) queuedUploadCount() else 0,
    )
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
