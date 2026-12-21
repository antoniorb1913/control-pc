package io.github.antoniorb1913.controlpc.files

import io.github.antoniorb1913.controlpc.pairing.PairingRecord
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest

internal const val TEST_DEVICE_ID = "device-1"
internal const val TEST_ROOT_ID = "root-1"
internal const val TEST_TOKEN = "token-de-prueba"

internal fun testRoot(): FileRoot = FileRoot(id = TEST_ROOT_ID, name = "Descargas", path = "/Datos/Descargas")

internal fun testPairing(permissions: Set<String> = setOf("files")): PairingRecord =
    PairingRecord(
        host = "127.0.0.1",
        port = 54444,
        fingerprint = "a".repeat(64),
        pcName = "Control PC",
        deviceId = TEST_DEVICE_ID,
        deviceName = "Móvil de pruebas",
        token = TEST_TOKEN,
        permissions = permissions,
    )

internal fun remoteEntry(
    name: String,
    path: String,
    kind: RemoteEntryKind = RemoteEntryKind.File,
    sizeBytes: Long? = 4,
): RemoteEntry =
    RemoteEntry(
        name = name,
        path = path,
        kind = kind,
        sizeBytes = if (kind == RemoteEntryKind.File) sizeBytes else null,
        createdAtUtcMillis = 1_000L,
        modifiedAtUtcMillis = 2_000L,
    )

internal fun remoteTransfer(
    id: String = "transfer-1",
    rootId: String = TEST_ROOT_ID,
    path: String = "a.txt",
    name: String = "a.txt",
    direction: FileTransferDirection = FileTransferDirection.Upload,
    status: FileTransferStatus = FileTransferStatus.InProgress,
    totalBytes: Long = 4,
    transferredBytes: Long = 0,
    sha256: String? = null,
    errorCode: String? = null,
): RemoteFileTransfer =
    RemoteFileTransfer(
        id = id,
        rootId = rootId,
        path = path,
        name = name,
        direction = direction,
        status = status,
        totalBytes = totalBytes,
        transferredBytes = transferredBytes,
        sha256 = sha256,
        errorCode = errorCode,
        createdAtUtcMillis = 1_000L,
        updatedAtUtcMillis = 2_000L,
        completedAtUtcMillis = if (status == FileTransferStatus.Completed) 2_000L else null,
    )

internal fun sha256Hex(bytes: ByteArray): String =
    MessageDigest
        .getInstance("SHA-256")
        .digest(bytes)
        .joinToString("") { byte -> "%02x".format(byte) }

internal fun uploadStatus(
    transferred: Long,
    totalBytes: Long,
): FileTransferStatus =
    if (transferred >= totalBytes) {
        FileTransferStatus.Completed
    } else {
        FileTransferStatus.InProgress
    }

internal data class ChunkCall(
    val uploadId: String,
    val start: Long,
    val totalBytes: Long,
    val bytes: ByteArray,
)

internal data class DownloadCall(
    val rootId: String,
    val path: String,
    val offset: Long,
)

internal class FakeFilesApi : FilesApi {
    var roots: FileRoots = FileRoots(listOf(testRoot()), maxUploadBytes = 1_000, maxChunkBytes = 4)
    var rootsFailure: FilesFailure? = null
    var listings: MutableMap<String, FileListing> = mutableMapOf()
    var entriesFailure: FilesFailure? = null
    var deleteFailure: FilesFailure? = null
    var transfers: List<RemoteFileTransfer> = emptyList()
    var transfersFailure: FilesFailure? = null
    var deleteTransferFailure: FilesFailure? = null
    var clearTransfersFailure: FilesFailure? = null
    var createUploadHandler: suspend (UploadCreate) -> RemoteFileTransfer = {
        error("No se configuró la creación de subidas.")
    }
    var getUploadHandler: suspend (String) -> RemoteFileTransfer = {
        error("No se configuró la consulta de subidas.")
    }
    var uploadChunkHandler: suspend (String, Long, Long, ByteArray) -> RemoteFileTransfer = { _, _, _, _ ->
        error("No se configuró el envío de bloques.")
    }
    var cancelFailure: FilesFailure? = null
    var downloadHandler: suspend (String, String, Long, FilesDownloadSink) -> Unit = { _, _, _, _ ->
        error("No se configuró la descarga.")
    }
    val entriesCalls: MutableList<Pair<String, String>> = mutableListOf()
    val deleted: MutableList<Pair<String, String>> = mutableListOf()
    val createCalls: MutableList<UploadCreate> = mutableListOf()
    val getUploadCalls: MutableList<String> = mutableListOf()
    val chunkCalls: MutableList<ChunkCall> = mutableListOf()
    val cancelCalls: MutableList<String> = mutableListOf()
    val downloadCalls: MutableList<DownloadCall> = mutableListOf()
    val deletedTransferIds: MutableList<String> = mutableListOf()
    var clearTransfersCalls: Int = 0
    var closeCalls: Int = 0

    override suspend fun roots(): FileRoots {
        rootsFailure?.let { failure -> throw FilesApiException(failure) }
        return roots
    }

    override suspend fun entries(
        rootId: String,
        path: String,
    ): FileListing {
        entriesCalls += rootId to path
        entriesFailure?.let { failure -> throw FilesApiException(failure) }
        return listings["$rootId:$path"] ?: FileListing(rootId, path, emptyList())
    }

    override suspend fun metadata(
        rootId: String,
        path: String,
    ): RemoteEntry =
        listings.values
            .asSequence()
            .flatMap { listing -> listing.entries.asSequence() }
            .firstOrNull { entry -> entry.path == path }
            ?: throw FilesApiException(FilesFailure(FilesFailureKind.NotFound, "file_not_found"))

    override suspend fun deleteEntry(
        rootId: String,
        path: String,
    ) {
        deleteFailure?.let { failure -> throw FilesApiException(failure) }
        deleted += rootId to path
        listings.replaceAll { _, listing ->
            if (listing.rootId != rootId) {
                listing
            } else {
                listing.copy(entries = listing.entries.filterNot { entry -> entry.path == path })
            }
        }
    }

    override suspend fun transfers(limit: Int): List<RemoteFileTransfer> {
        transfersFailure?.let { failure -> throw FilesApiException(failure) }
        return transfers.take(limit)
    }

    override suspend fun deleteTransfer(id: String) {
        deleteTransferFailure?.let { failure -> throw FilesApiException(failure) }
        deletedTransferIds += id
        transfers = transfers.filterNot { transfer -> transfer.id == id }
    }

    override suspend fun clearTransfers() {
        clearTransfersFailure?.let { failure -> throw FilesApiException(failure) }
        clearTransfersCalls += 1
        transfers = transfers.filter { transfer -> transfer.status == FileTransferStatus.InProgress }
    }

    override suspend fun createUpload(request: UploadCreate): RemoteFileTransfer {
        createCalls += request
        return createUploadHandler(request)
    }

    override suspend fun getUpload(uploadId: String): RemoteFileTransfer {
        getUploadCalls += uploadId
        return getUploadHandler(uploadId)
    }

    override suspend fun uploadChunk(
        uploadId: String,
        start: Long,
        totalBytes: Long,
        data: ByteArray,
    ): RemoteFileTransfer {
        chunkCalls += ChunkCall(uploadId, start, totalBytes, data.copyOf())
        return uploadChunkHandler(uploadId, start, totalBytes, data)
    }

    override suspend fun cancelUpload(uploadId: String) {
        cancelCalls += uploadId
        cancelFailure?.let { failure -> throw FilesApiException(failure) }
    }

    override suspend fun download(
        rootId: String,
        path: String,
        offset: Long,
        sink: FilesDownloadSink,
    ) {
        downloadCalls += DownloadCall(rootId, path, offset)
        downloadHandler(rootId, path, offset, sink)
    }

    override fun close() {
        closeCalls += 1
    }
}

internal class FakeTransferFileStore(
    private val temporaryDirectory: File,
) : TransferFileStore {
    private val sources: MutableMap<String, Pair<LocalSourceFile, ByteArray>> = mutableMapOf()
    val persistedPermissions: MutableList<String> = mutableListOf()
    val deletedFiles: MutableList<File> = mutableListOf()
    var openInputFailure: Exception? = null
    var publishFailure: Exception? = null
    var published: PublishedDownload? = null
    var publishedBytes: ByteArray? = null
    var openInputCalls: Int = 0

    fun addSource(
        uri: String,
        displayName: String,
        bytes: ByteArray,
    ) {
        sources[uri] = LocalSourceFile(uri, displayName, bytes.size.toLong()) to bytes
    }

    override suspend fun describe(uri: String): LocalSourceFile =
        sources[uri]?.first ?: throw IOException("No se pudo leer el archivo.")

    override suspend fun persistReadPermission(uri: String) {
        persistedPermissions += uri
    }

    override suspend fun openInput(uri: String): InputStream {
        openInputCalls += 1
        openInputFailure?.let { failure -> throw failure }
        val source = sources[uri]?.second ?: throw IOException("No se pudo abrir el archivo.")
        return ByteArrayInputStream(source)
    }

    override suspend fun createPartialDownload(localId: String): File {
        if (!temporaryDirectory.exists() && !temporaryDirectory.mkdirs()) {
            throw IOException("No se pudo preparar la descarga.")
        }
        val file = File(temporaryDirectory, "$localId.part")
        if (file.exists() && !file.delete()) {
            throw IOException("No se pudo preparar la descarga.")
        }
        return file
    }

    override suspend fun publishDownload(
        partialFile: File,
        displayName: String,
    ): PublishedDownload {
        publishFailure?.let { failure -> throw failure }
        val result = PublishedDownload(displayName = displayName, publicDownloads = true)
        published = result
        publishedBytes = partialFile.readBytes()
        return result
    }

    override suspend fun deleteFile(file: File) {
        deletedFiles += file
        file.delete()
    }

    override suspend fun clearTemporaryDownloads() {
        temporaryDirectory.listFiles()?.forEach { file -> file.delete() }
    }
}

internal class FakeTransferQueueStore : TransferQueueStore {
    var storedDeviceId: String? = null
    var uploads: List<UploadTask> = emptyList()
    var loadFailure: Exception? = null
    var saveFailure: Exception? = null

    override suspend fun load(deviceId: String): List<UploadTask> {
        loadFailure?.let { failure -> throw failure }
        if (storedDeviceId != deviceId) {
            storedDeviceId = null
            uploads = emptyList()
            return emptyList()
        }
        return uploads
    }

    override suspend fun save(
        deviceId: String,
        uploads: List<UploadTask>,
    ) {
        saveFailure?.let { failure -> throw failure }
        if (uploads.isEmpty()) {
            storedDeviceId = null
            this.uploads = emptyList()
        } else {
            storedDeviceId = deviceId
            this.uploads = uploads
        }
    }

    override suspend fun clear(deviceId: String) {
        if (storedDeviceId == deviceId) {
            storedDeviceId = null
            uploads = emptyList()
        }
    }
}

internal fun TestScope.filesController(
    api: FakeFilesApi,
    fileStore: FakeTransferFileStore,
    queueStore: FakeTransferQueueStore,
): FilesController =
    FilesController(
        scope = this,
        apiFactory = { api },
        fileStore = fileStore,
        queueStore = queueStore,
        ioDispatcher = StandardTestDispatcher(testScheduler),
    )
