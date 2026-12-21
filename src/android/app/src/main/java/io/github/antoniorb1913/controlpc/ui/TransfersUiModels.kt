package io.github.antoniorb1913.controlpc.ui

import io.github.antoniorb1913.controlpc.files.DownloadTask
import io.github.antoniorb1913.controlpc.files.RemoteEntry
import io.github.antoniorb1913.controlpc.files.RemoteFileTransfer
import io.github.antoniorb1913.controlpc.files.TransfersAction
import io.github.antoniorb1913.controlpc.files.UploadTask

internal enum class TransferDetailKind {
    Upload,
    Download,
    Remote,
}

internal sealed interface TransferDetailTarget {
    val kind: TransferDetailKind
    val id: String

    data class Upload(
        override val id: String,
    ) : TransferDetailTarget {
        override val kind: TransferDetailKind = TransferDetailKind.Upload
    }

    data class Download(
        override val id: String,
    ) : TransferDetailTarget {
        override val kind: TransferDetailKind = TransferDetailKind.Download
    }

    data class Remote(
        override val id: String,
    ) : TransferDetailTarget {
        override val kind: TransferDetailKind = TransferDetailKind.Remote
    }

    companion object {
        fun from(
            kind: TransferDetailKind,
            id: String,
        ): TransferDetailTarget =
            when (kind) {
                TransferDetailKind.Upload -> Upload(id)
                TransferDetailKind.Download -> Download(id)
                TransferDetailKind.Remote -> Remote(id)
            }
    }
}

internal sealed interface TransferDetail {
    data class Upload(
        val task: UploadTask,
    ) : TransferDetail

    data class Download(
        val task: DownloadTask,
    ) : TransferDetail

    data class Remote(
        val transfer: RemoteFileTransfer,
    ) : TransferDetail
}

@Suppress("LongParameterList")
internal class TransfersCallbacks(
    val dispatch: (TransfersAction) -> Unit,
    val pickFiles: () -> Unit,
    val requestLocalNetwork: () -> Unit,
    val openDetail: (TransferDetailTarget) -> Unit,
    val requestOverwrite: (UploadTask) -> Unit,
    val requestDelete: (RemoteEntry) -> Unit,
    val requestClearHistory: () -> Unit,
    val requestDeleteHistory: (RemoteFileTransfer) -> Unit,
)
