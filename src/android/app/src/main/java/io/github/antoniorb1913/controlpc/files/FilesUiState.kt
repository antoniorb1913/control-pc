package io.github.antoniorb1913.controlpc.files

internal enum class BrowserMode {
    Download,
    UploadDestination,
}

internal data class PendingUpload(
    val uri: String,
    val displayName: String,
    val sizeBytes: Long,
)

internal data class FileBrowserState(
    val mode: BrowserMode,
    val pendingUploads: List<PendingUpload> = emptyList(),
    val roots: List<FileRoot> = emptyList(),
    val maxUploadBytes: Long = 0,
    val maxChunkBytes: Int = 0,
    val currentRoot: FileRoot? = null,
    val path: String = "",
    val entries: List<RemoteEntry> = emptyList(),
    val loading: Boolean = true,
    val loaded: Boolean = false,
    val error: FilesFailure? = null,
    val deletingPath: String? = null,
)

internal data class RecentTransfersState(
    val loading: Boolean = false,
    val loaded: Boolean = false,
    val transfers: List<RemoteFileTransfer> = emptyList(),
    val error: FilesFailure? = null,
    val mutating: Boolean = false,
)

internal enum class DownloadTaskStatus {
    Starting,
    Downloading,
    Failed,
    Completed,
}

internal data class DownloadTask(
    val id: String,
    val rootId: String,
    val rootName: String,
    val remotePath: String,
    val displayName: String,
    val transferredBytes: Long = 0,
    val totalBytes: Long? = null,
    val status: DownloadTaskStatus = DownloadTaskStatus.Starting,
    val failure: FilesFailure? = null,
    val savedName: String? = null,
    val publicDownloads: Boolean? = null,
)

internal data class FilesUiState(
    val hasFilesPermission: Boolean = false,
    val networkAvailable: Boolean = true,
    val recent: RecentTransfersState = RecentTransfersState(),
    val uploads: List<UploadTask> = emptyList(),
    val downloads: List<DownloadTask> = emptyList(),
    val browser: FileBrowserState? = null,
    val error: FilesFailure? = null,
)

internal sealed interface TransfersAction {
    data object RefreshRecent : TransfersAction

    data object OpenDownloadBrowser : TransfersAction

    data object OpenUploadBrowser : TransfersAction

    data class PrepareUpload(
        val uris: List<String>,
    ) : TransfersAction

    data class OpenRoot(
        val root: FileRoot,
    ) : TransfersAction

    data class OpenDirectory(
        val entry: RemoteEntry,
    ) : TransfersAction

    data object NavigateBrowserBack : TransfersAction

    data object CloseBrowser : TransfersAction

    data object RefreshBrowser : TransfersAction

    data class DeleteEntry(
        val entry: RemoteEntry,
    ) : TransfersAction

    data class StartDownloads(
        val entries: List<RemoteEntry>,
    ) : TransfersAction

    data class RetryDownload(
        val id: String,
    ) : TransfersAction

    data class DismissDownload(
        val id: String,
    ) : TransfersAction

    data object EnqueueUploads : TransfersAction

    data class RetryUpload(
        val id: String,
    ) : TransfersAction

    data class OverwriteUpload(
        val id: String,
    ) : TransfersAction

    data class RemoveUpload(
        val id: String,
    ) : TransfersAction

    data class DeleteRecentTransfer(
        val id: String,
    ) : TransfersAction

    data object ClearRecentTransfers : TransfersAction

    data object DismissError : TransfersAction
}
