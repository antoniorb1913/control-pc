package io.github.antoniorb1913.controlpc.files

internal data class TransferForegroundContent(
    val taskKey: String,
    val direction: FileTransferDirection,
    val displayName: String,
    val progressPercent: Int?,
    val queuedUploadCount: Int,
)
