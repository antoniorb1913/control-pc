@file:Suppress("MagicNumber", "TooManyFunctions")

package io.github.antoniorb1913.controlpc.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.files.DownloadTask
import io.github.antoniorb1913.controlpc.files.DownloadTaskStatus
import io.github.antoniorb1913.controlpc.files.FileTransferDirection
import io.github.antoniorb1913.controlpc.files.FileTransferStatus
import io.github.antoniorb1913.controlpc.files.FilesFailure
import io.github.antoniorb1913.controlpc.files.FilesFailureKind
import io.github.antoniorb1913.controlpc.files.UploadTask
import io.github.antoniorb1913.controlpc.files.UploadTaskStatus
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val BYTES_PER_UNIT = 1024L
private const val MINUTES_PER_HOUR = 60
private const val MINUTES_PER_DAY = 24 * MINUTES_PER_HOUR
private const val MINUTES_PER_WEEK = 7 * MINUTES_PER_DAY
private const val MILLIS_PER_MINUTE = 60_000L

private val SIZE_UNITS = listOf("KB", "MB", "GB", "TB")

private val TRANSFER_DATE_FORMATTER: DateTimeFormatter =
    DateTimeFormatter
        .ofPattern("dd/MM/yyyy HH:mm", Locale.ROOT)
        .withZone(ZoneId.systemDefault())

internal fun formatTransferSize(bytes: Long): String =
    when {
        bytes <= 0 -> "0 B"
        bytes < BYTES_PER_UNIT -> "$bytes B"
        else -> formatScaledTransferSize(bytes)
    }

private fun formatScaledTransferSize(bytes: Long): String {
    var value = bytes.toDouble()
    var unitIndex = -1
    while (value >= BYTES_PER_UNIT && unitIndex < SIZE_UNITS.lastIndex) {
        value /= BYTES_PER_UNIT
        unitIndex += 1
    }
    return if (value % 1.0 == 0.0) {
        "${value.toLong()} ${SIZE_UNITS[unitIndex]}"
    } else {
        String.format(Locale.getDefault(), "%.1f %s", value, SIZE_UNITS[unitIndex])
    }
}

internal fun formatTransferDate(utcMillis: Long): String =
    TRANSFER_DATE_FORMATTER.format(Instant.ofEpochMilli(utcMillis))

@Composable
internal fun transferRelativeTimeText(utcMillis: Long): String {
    val elapsedMinutes =
        ((System.currentTimeMillis() - utcMillis).coerceAtLeast(0L)) / MILLIS_PER_MINUTE
    return when {
        elapsedMinutes < 1 -> stringResource(R.string.transfers_relative_just_now)
        elapsedMinutes < MINUTES_PER_HOUR ->
            stringResource(R.string.transfers_relative_minutes, elapsedMinutes)

        elapsedMinutes < MINUTES_PER_DAY ->
            stringResource(R.string.transfers_relative_hours, elapsedMinutes / MINUTES_PER_HOUR)

        elapsedMinutes < MINUTES_PER_WEEK -> {
            val days = (elapsedMinutes / MINUTES_PER_DAY).toInt()
            pluralStringResource(R.plurals.transfers_relative_days, days, days)
        }

        else -> formatTransferDate(utcMillis)
    }
}

@Composable
internal fun latestTransferLabel(direction: FileTransferDirection): String =
    when (direction) {
        FileTransferDirection.Upload -> stringResource(R.string.transfers_dashboard_latest_upload)
        FileTransferDirection.Download -> stringResource(R.string.transfers_dashboard_latest_download)
    }

internal fun progressFraction(
    transferredBytes: Long,
    totalBytes: Long,
): Float {
    if (totalBytes <= 0) {
        return 0f
    }
    return (transferredBytes.toDouble() / totalBytes.toDouble())
        .coerceIn(0.0, 1.0)
        .toFloat()
}

@Composable
internal fun transferProgressText(
    transferredBytes: Long,
    totalBytes: Long?,
): String =
    if (totalBytes != null && totalBytes > 0) {
        stringResource(
            R.string.transfers_progress_format,
            formatTransferSize(transferredBytes),
            formatTransferSize(totalBytes),
        )
    } else {
        stringResource(R.string.transfers_progress_unknown, formatTransferSize(transferredBytes))
    }

@Composable
internal fun uploadDestinationText(task: UploadTask): String =
    if (task.directoryPath.isEmpty()) {
        stringResource(R.string.transfers_pc_path_format, task.rootName)
    } else {
        stringResource(
            R.string.transfers_pc_path_nested_format,
            task.rootName,
            task.directoryPath,
        )
    }

@Composable
internal fun downloadSourceText(task: DownloadTask): String =
    stringResource(
        R.string.transfers_pc_path_nested_format,
        task.rootName,
        task.remotePath,
    )

@Composable
internal fun remotePathText(path: String): String = stringResource(R.string.transfers_pc_path_format, path)

@Composable
internal fun downloadSavedText(task: DownloadTask): String {
    val savedName = task.savedName
    return when {
        savedName == null -> stringResource(R.string.transfers_saved_unknown)
        task.publicDownloads == true -> stringResource(R.string.transfers_saved_public, savedName)
        task.publicDownloads == false -> stringResource(R.string.transfers_saved_private, savedName)
        else -> stringResource(R.string.transfers_saved_unknown)
    }
}

@Composable
internal fun filesFailureText(failure: FilesFailure): String = stringResource(failureMessageResource(failure))

@Composable
internal fun remoteTransferErrorText(errorCode: String?): String =
    stringResource(remoteTransferErrorResource(errorCode))

private fun failureMessageResource(failure: FilesFailure): Int =
    when (failure.kind) {
        FilesFailureKind.NotFound ->
            if (failure.code == "file_root_not_found") {
                R.string.transfers_failure_root_not_found
            } else {
                R.string.transfers_failure_not_found
            }

        FilesFailureKind.Conflict ->
            if (failure.code == "file_conflict") {
                R.string.transfers_failure_file_conflict
            } else {
                R.string.transfers_failure_conflict
            }

        FilesFailureKind.Gone ->
            if (failure.code == "upload_lost") {
                R.string.transfers_remote_upload_lost
            } else {
                R.string.transfers_failure_gone
            }

        FilesFailureKind.TransferFailed -> remoteTransferErrorResource(failure.code)
        else -> FAILURE_MESSAGE_RESOURCES[failure.kind] ?: R.string.transfers_failure_invalid_response
    }

private fun remoteTransferErrorResource(errorCode: String?): Int =
    when (errorCode) {
        "file_conflict" -> R.string.transfers_failure_file_conflict
        "hash_mismatch" -> R.string.transfers_failure_hash
        "upload_lost", "upload_not_found" -> R.string.transfers_remote_upload_lost
        "file_not_found" -> R.string.transfers_failure_not_found
        "directory_not_found" -> R.string.transfers_remote_directory_not_found
        "file_root_not_found" -> R.string.transfers_failure_root_not_found
        "files_unavailable" -> R.string.transfers_remote_files_unavailable
        "invalid_path" -> R.string.transfers_failure_invalid_request
        else -> R.string.transfers_failure_transfer
    }

private val FAILURE_MESSAGE_RESOURCES: Map<FilesFailureKind, Int> =
    mapOf(
        FilesFailureKind.MissingPairing to R.string.transfers_failure_pairing,
        FilesFailureKind.FilePermissionRequired to R.string.transfers_failure_permission,
        FilesFailureKind.Busy to R.string.transfers_failure_busy,
        FilesFailureKind.Network to R.string.transfers_failure_network,
        FilesFailureKind.SecureConnection to R.string.transfers_failure_secure,
        FilesFailureKind.Unauthorized to R.string.transfers_failure_unauthorized,
        FilesFailureKind.Forbidden to R.string.transfers_failure_forbidden,
        FilesFailureKind.InvalidRequest to R.string.transfers_failure_invalid_request,
        FilesFailureKind.TooLarge to R.string.transfers_failure_too_large,
        FilesFailureKind.RangeNotSatisfiable to R.string.transfers_failure_range,
        FilesFailureKind.HashMismatch to R.string.transfers_failure_hash,
        FilesFailureKind.InsufficientSpace to R.string.transfers_failure_space,
        FilesFailureKind.Unavailable to R.string.transfers_failure_unavailable,
        FilesFailureKind.Server to R.string.transfers_failure_server,
        FilesFailureKind.InvalidResponse to R.string.transfers_failure_invalid_response,
        FilesFailureKind.LocalFile to R.string.transfers_failure_local_file,
        FilesFailureKind.LocalStorage to R.string.transfers_failure_local_storage,
    )

@Composable
internal fun uploadStatusText(status: UploadTaskStatus): String =
    when (status) {
        UploadTaskStatus.Queued -> stringResource(R.string.transfers_status_queued)
        UploadTaskStatus.Hashing -> stringResource(R.string.transfers_status_hashing)
        UploadTaskStatus.Uploading -> stringResource(R.string.transfers_status_uploading)
        UploadTaskStatus.Conflict -> stringResource(R.string.transfers_status_conflict)
        UploadTaskStatus.Paused -> stringResource(R.string.transfers_status_paused)
        UploadTaskStatus.Failed -> stringResource(R.string.transfers_status_failed)
    }

@Composable
internal fun downloadStatusText(status: DownloadTaskStatus): String =
    when (status) {
        DownloadTaskStatus.Starting -> stringResource(R.string.transfers_status_starting)
        DownloadTaskStatus.Downloading -> stringResource(R.string.transfers_status_downloading)
        DownloadTaskStatus.Failed -> stringResource(R.string.transfers_status_failed)
        DownloadTaskStatus.Completed -> stringResource(R.string.transfers_status_completed)
    }

@Composable
internal fun remoteTransferStatusText(status: FileTransferStatus): String =
    when (status) {
        FileTransferStatus.InProgress -> stringResource(R.string.transfers_status_in_progress)
        FileTransferStatus.Completed -> stringResource(R.string.transfers_status_completed)
        FileTransferStatus.Failed -> stringResource(R.string.transfers_status_failed)
        FileTransferStatus.Cancelled -> stringResource(R.string.transfers_status_cancelled)
    }

@Composable
internal fun transferDirectionText(direction: FileTransferDirection): String =
    when (direction) {
        FileTransferDirection.Download -> stringResource(R.string.transfers_direction_download)
        FileTransferDirection.Upload -> stringResource(R.string.transfers_direction_upload)
    }
