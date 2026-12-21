package io.github.antoniorb1913.controlpc.files

import kotlinx.serialization.Serializable

internal const val FILES_HISTORY_DEFAULT_LIMIT = 50
internal const val FILES_HISTORY_MAX_LIMIT = 100
internal const val FILES_DEFAULT_CHUNK_BYTES = 1024 * 1024

internal data class FileRoots(
    val roots: List<FileRoot>,
    val maxUploadBytes: Long,
    val maxChunkBytes: Int,
)

internal data class FileRoot(
    val id: String,
    val name: String,
    val path: String,
)

internal enum class RemoteEntryKind {
    File,
    Directory,
}

internal data class RemoteEntry(
    val name: String,
    val path: String,
    val kind: RemoteEntryKind,
    val sizeBytes: Long?,
    val createdAtUtcMillis: Long,
    val modifiedAtUtcMillis: Long,
)

internal data class FileListing(
    val rootId: String,
    val path: String,
    val entries: List<RemoteEntry>,
)

internal enum class FileTransferDirection {
    Download,
    Upload,
}

internal enum class FileTransferStatus {
    InProgress,
    Completed,
    Failed,
    Cancelled,
}

internal data class RemoteFileTransfer(
    val id: String,
    val rootId: String,
    val path: String,
    val name: String,
    val direction: FileTransferDirection,
    val status: FileTransferStatus,
    val totalBytes: Long,
    val transferredBytes: Long,
    val sha256: String?,
    val errorCode: String?,
    val createdAtUtcMillis: Long,
    val updatedAtUtcMillis: Long,
    val completedAtUtcMillis: Long?,
)

internal data class UploadCreate(
    val rootId: String,
    val path: String,
    val sizeBytes: Long,
    val sha256: String,
    val overwrite: Boolean,
)

internal data class FilesDownloadResponse(
    val statusCode: Int,
    val offset: Long,
    val totalBytes: Long?,
)

internal interface FilesDownloadSink {
    fun onResponse(response: FilesDownloadResponse)

    fun write(
        buffer: ByteArray,
        length: Int,
    )
}

@Serializable
internal enum class FilesFailureKind {
    MissingPairing,
    FilePermissionRequired,
    Busy,
    Network,
    SecureConnection,
    Unauthorized,
    Forbidden,
    InvalidRequest,
    NotFound,
    Conflict,
    Gone,
    TooLarge,
    RangeNotSatisfiable,
    HashMismatch,
    InsufficientSpace,
    Unavailable,
    Server,
    InvalidResponse,
    LocalFile,
    LocalStorage,
    TransferFailed,
}

@Serializable
internal data class FilesFailure(
    val kind: FilesFailureKind,
    val code: String? = null,
)

internal class FilesApiException(
    val failure: FilesFailure,
    cause: Throwable? = null,
) : Exception(cause)
