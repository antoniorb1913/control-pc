using System.Buffers;
using System.Collections.Concurrent;
using System.Diagnostics;
using System.IO;
using System.Security.Cryptography;
using ControlPc.DesktopAgent.Storage;

namespace ControlPc.DesktopAgent.Files;

internal sealed class FileUploadService
{
    private readonly AuthorizedRootService _roots;
    private readonly FileTransferService _transfers;
    private readonly AgentStorage _storage;
    private readonly FileTransferOptions _options;
    private readonly TimeProvider _timeProvider;
    private readonly ConcurrentDictionary<string, SemaphoreSlim> _uploadGates = new(StringComparer.Ordinal);

    public FileUploadService(
        AuthorizedRootService roots,
        FileTransferService transfers,
        AgentStorage storage,
        FileTransferOptions? options = null,
        TimeProvider? timeProvider = null)
    {
        ArgumentNullException.ThrowIfNull(roots);
        ArgumentNullException.ThrowIfNull(transfers);
        ArgumentNullException.ThrowIfNull(storage);

        _roots = roots;
        _transfers = transfers;
        _storage = storage;
        _options = (options ?? FileTransferOptions.Default).Validate();
        _timeProvider = timeProvider ?? TimeProvider.System;
    }

    public async Task<FileTransferRecord> CreateAsync(
        string deviceId,
        string? rootId,
        string? requestedPath,
        long sizeBytes,
        string? sha256,
        bool overwrite,
        CancellationToken cancellationToken)
    {
        ArgumentException.ThrowIfNullOrWhiteSpace(deviceId);

        if (sizeBytes < 0)
        {
            throw FileErrors.InvalidRequest("El tamaño del archivo no es válido.");
        }

        if (sizeBytes > _options.MaxUploadBytes)
        {
            throw FileErrors.FileTooLarge();
        }

        var normalizedSha256 = NormalizeSha256(sha256);
        var normalizedPath = FileRelativePath.Normalize(
            requestedPath,
            allowEmpty: false,
            allowTrailingSeparator: false);
        var root = await _roots.RequireAsync(rootId, cancellationToken).ConfigureAwait(false);
        var (parentPath, name) = FileRelativePath.SplitLast(normalizedPath);
        var parent = AuthorizedPathResolver.ResolveDirectory(root, parentPath);
        var targetPath = AuthorizedPathResolver.CombineChildPath(parent, name);
        var conflict = GetTargetConflict(targetPath, overwrite);

        if (conflict is not null)
        {
            throw conflict;
        }

        EnsureFreeSpace(parent.FullPath, sizeBytes);
        var uploadId = FileTransferService.NewId();
        var tempPath = BuildTempPath(parent.FullPath, uploadId);
        CreateEmptyTempFile(tempPath);

        var now = _timeProvider.GetUtcNow();
        var record = new FileTransferRecord(
            uploadId,
            deviceId,
            root.Id,
            normalizedPath,
            FileTransferDirection.Upload,
            FileTransferStatus.InProgress,
            sizeBytes,
            TransferredBytes: 0,
            normalizedSha256,
            overwrite,
            ErrorCode: null,
            now,
            now,
            CompletedAtUtc: null);

        try
        {
            await _transfers.AddAsync(record, cancellationToken).ConfigureAwait(false);
        }
        catch
        {
            TryDeleteFile(tempPath);
            throw;
        }

        if (sizeBytes == 0)
        {
            return await FinalizeAsync(record, targetPath, tempPath, CancellationToken.None).ConfigureAwait(false);
        }

        return record;
    }

    public async Task<FileTransferRecord> GetAsync(
        string deviceId,
        string uploadId,
        CancellationToken cancellationToken)
    {
        return await RequireUploadAsync(deviceId, uploadId, cancellationToken).ConfigureAwait(false);
    }

    public async Task<FileTransferRecord> AppendChunkAsync(
        string deviceId,
        string uploadId,
        string? contentRangeHeader,
        Stream body,
        long? contentLength,
        CancellationToken cancellationToken)
    {
        ArgumentException.ThrowIfNullOrWhiteSpace(deviceId);
        ArgumentNullException.ThrowIfNull(body);

        if (contentLength is < 0)
        {
            throw FileErrors.InvalidContentRange("El tamaño del bloque no es válido.");
        }

        await RequireUploadAsync(deviceId, uploadId, cancellationToken).ConfigureAwait(false);
        var gate = _uploadGates.GetOrAdd(uploadId, static _ => new SemaphoreSlim(1, 1));
        await gate.WaitAsync(cancellationToken).ConfigureAwait(false);

        try
        {
            var record = await RequireUploadAsync(deviceId, uploadId, cancellationToken).ConfigureAwait(false);

            if (record.Status != FileTransferStatus.InProgress)
            {
                throw FileErrors.UploadConflict();
            }

            if (!ByteRangeHeader.TryParseUploadContentRange(contentRangeHeader, out var range, out var totalLength))
            {
                throw FileErrors.InvalidContentRange();
            }

            if (totalLength != record.TotalBytes)
            {
                throw FileErrors.InvalidContentRange("El tamaño total del bloque no coincide con la subida.");
            }

            if (range.Start != record.TransferredBytes)
            {
                throw FileErrors.UploadConflict(
                    "El bloque no empieza en la posición actual de la subida. Consulta su estado antes de continuar.");
            }

            var chunkLength = checked(range.End - range.Start + 1);

            if (chunkLength > _options.MaxChunkBytes)
            {
                throw FileErrors.InvalidContentRange("El bloque supera el tamaño máximo permitido.");
            }

            if (contentLength is { } declaredLength && declaredLength != chunkLength)
            {
                throw FileErrors.InvalidContentRange("El tamaño del bloque no coincide con la cabecera Content-Range.");
            }

            UploadPaths paths;

            try
            {
                paths = await ResolveUploadPathsAsync(record, cancellationToken).ConfigureAwait(false);
            }
            catch (FileOperationException exception)
            {
                throw await MarkFailedAsync(record, tempPath: null, exception).ConfigureAwait(false);
            }

            await WriteChunkAsync(record, paths.TempPath, body, chunkLength, cancellationToken).ConfigureAwait(false);

            var newOffset = checked(range.End + 1);
            var updated = await _transfers.UpdateProgressAsync(
                    record.Id,
                    record.DeviceId,
                    newOffset,
                    cancellationToken)
                .ConfigureAwait(false);

            if (!updated)
            {
                throw FileErrors.UploadConflict();
            }

            if (newOffset == record.TotalBytes)
            {
                var completedRecord = record with { TransferredBytes = newOffset };
                return await FinalizeAsync(completedRecord, paths.TargetPath, paths.TempPath, CancellationToken.None)
                    .ConfigureAwait(false);
            }

            return await RequireUploadAsync(deviceId, uploadId, cancellationToken).ConfigureAwait(false);
        }
        finally
        {
            gate.Release();
        }
    }

    public async Task CancelAsync(
        string deviceId,
        string uploadId,
        CancellationToken cancellationToken)
    {
        ArgumentException.ThrowIfNullOrWhiteSpace(deviceId);
        await RequireUploadAsync(deviceId, uploadId, cancellationToken).ConfigureAwait(false);
        var gate = _uploadGates.GetOrAdd(uploadId, static _ => new SemaphoreSlim(1, 1));
        await gate.WaitAsync(cancellationToken).ConfigureAwait(false);

        try
        {
            var record = await RequireUploadAsync(deviceId, uploadId, cancellationToken).ConfigureAwait(false);

            if (record.Status != FileTransferStatus.InProgress)
            {
                throw FileErrors.UploadConflict("La subida ya ha terminado.");
            }

            string? tempPath = null;

            try
            {
                tempPath = (await ResolveUploadPathsAsync(record, CancellationToken.None).ConfigureAwait(false)).TempPath;
            }
            catch (FileOperationException exception)
            {
                Trace.TraceWarning(
                    "No se pudo localizar el temporal de la subida {0}: {1}",
                    record.Id,
                    exception.ErrorCode);
            }

            var cancelled = await _transfers.CancelAsync(
                    record.Id,
                    record.DeviceId,
                    CancellationToken.None)
                .ConfigureAwait(false);

            if (!cancelled)
            {
                throw FileErrors.UploadConflict("No se pudo cancelar la subida.");
            }

            TryDeleteFile(tempPath);
        }
        finally
        {
            gate.Release();
        }
    }

    private async Task<FileTransferRecord> RequireUploadAsync(
        string deviceId,
        string uploadId,
        CancellationToken cancellationToken)
    {
        if (string.IsNullOrWhiteSpace(uploadId))
        {
            throw FileErrors.UploadNotFound();
        }

        var record = await _transfers.GetAsync(uploadId, deviceId, cancellationToken).ConfigureAwait(false);

        if (record is null || record.Direction != FileTransferDirection.Upload)
        {
            throw FileErrors.UploadNotFound();
        }

        return record;
    }

    private async Task<FileTransferRecord> FinalizeAsync(
        FileTransferRecord record,
        string targetPath,
        string tempPath,
        CancellationToken cancellationToken)
    {
        long actualLength;

        try
        {
            var tempInfo = new FileInfo(tempPath);
            actualLength = tempInfo.Exists ? tempInfo.Length : -1;
        }
        catch (Exception exception) when (exception is IOException or UnauthorizedAccessException)
        {
            throw await MarkFailedAsync(record, tempPath, FileErrors.FileOperationFailed()).ConfigureAwait(false);
        }

        if (actualLength != record.TotalBytes)
        {
            throw await MarkFailedAsync(record, tempPath, FileErrors.UploadLost()).ConfigureAwait(false);
        }

        FileOperationException? conflict;

        try
        {
            conflict = GetTargetConflict(targetPath, record.Overwrite);
        }
        catch (FileOperationException exception)
        {
            throw await MarkFailedAsync(record, tempPath, exception).ConfigureAwait(false);
        }

        if (conflict is not null)
        {
            throw await MarkFailedAsync(record, tempPath, conflict).ConfigureAwait(false);
        }

        string actualHash;

        try
        {
            actualHash = await ComputeSha256Async(tempPath, cancellationToken).ConfigureAwait(false);
        }
        catch (FileOperationException exception)
        {
            throw await MarkFailedAsync(record, tempPath, exception).ConfigureAwait(false);
        }

        if (!string.Equals(actualHash, record.Sha256, StringComparison.Ordinal))
        {
            throw await MarkFailedAsync(record, tempPath, FileErrors.HashMismatch()).ConfigureAwait(false);
        }

        try
        {
            File.Move(tempPath, targetPath, record.Overwrite);
        }
        catch (FileNotFoundException)
        {
            throw await MarkFailedAsync(record, tempPath, FileErrors.UploadLost()).ConfigureAwait(false);
        }
        catch (DirectoryNotFoundException)
        {
            throw await MarkFailedAsync(record, tempPath, FileErrors.FileOperationFailed()).ConfigureAwait(false);
        }
        catch (UnauthorizedAccessException)
        {
            throw await MarkFailedAsync(record, tempPath, FileErrors.AccessDenied()).ConfigureAwait(false);
        }
        catch (IOException)
        {
            throw await MarkFailedAsync(record, tempPath, FileErrors.FileOperationFailed()).ConfigureAwait(false);
        }

        var completed = await _transfers.CompleteAsync(
                record.Id,
                record.DeviceId,
                record.TotalBytes,
                CancellationToken.None)
            .ConfigureAwait(false);

        if (!completed)
        {
            var current = await _transfers.GetAsync(record.Id, record.DeviceId, CancellationToken.None)
                .ConfigureAwait(false);

            if (current is not null && current.Status == FileTransferStatus.Completed)
            {
                return current;
            }

            throw FileErrors.UploadConflict("No se pudo guardar el estado final de la subida.");
        }

        await FileAudit.RecordAsync(
                _storage,
                _timeProvider,
                "file_uploaded",
                record.DeviceId,
                $"{record.RootId}:{record.RelativePath}",
                CancellationToken.None)
            .ConfigureAwait(false);

        return await _transfers.GetAsync(record.Id, record.DeviceId, CancellationToken.None).ConfigureAwait(false)
            ?? throw FileErrors.UploadNotFound();
    }

    private async Task WriteChunkAsync(
        FileTransferRecord record,
        string tempPath,
        Stream body,
        long chunkLength,
        CancellationToken cancellationToken)
    {
        FileInfo tempInfo;
        long existingLength;

        try
        {
            tempInfo = new FileInfo(tempPath);
            existingLength = tempInfo.Exists ? tempInfo.Length : -1;
        }
        catch (Exception exception) when (exception is IOException or UnauthorizedAccessException)
        {
            throw FileErrors.FileOperationFailed();
        }

        if (existingLength < record.TransferredBytes)
        {
            throw await MarkFailedAsync(record, tempPath, FileErrors.UploadLost()).ConfigureAwait(false);
        }

        FileStream file;

        try
        {
            file = new FileStream(
                tempPath,
                FileMode.Open,
                FileAccess.Write,
                FileShare.None,
                bufferSize: 81920,
                FileOptions.Asynchronous);
        }
        catch (Exception exception) when (exception is FileNotFoundException or DirectoryNotFoundException)
        {
            throw await MarkFailedAsync(record, tempPath, FileErrors.UploadLost()).ConfigureAwait(false);
        }
        catch (UnauthorizedAccessException)
        {
            throw FileErrors.AccessDenied();
        }
        catch (IOException)
        {
            throw FileErrors.FileOperationFailed();
        }

        FileOperationException? lost = null;

        try
        {
            if (file.Length < record.TransferredBytes)
            {
                lost = FileErrors.UploadLost();
            }
            else
            {
                file.SetLength(record.TransferredBytes);
                file.Position = record.TransferredBytes;
                var buffer = ArrayPool<byte>.Shared.Rent(81920);

                try
                {
                    var remaining = chunkLength;

                    while (remaining > 0)
                    {
                        var bytesToRead = (int)Math.Min(buffer.Length, remaining);
                        var read = await body.ReadAsync(buffer.AsMemory(0, bytesToRead), cancellationToken)
                            .ConfigureAwait(false);

                        if (read == 0)
                        {
                            throw FileErrors.InvalidRequest("La petición no contenía todos los bytes del bloque.");
                        }

                        await file.WriteAsync(buffer.AsMemory(0, read), cancellationToken).ConfigureAwait(false);
                        remaining -= read;
                    }
                }
                finally
                {
                    ArrayPool<byte>.Shared.Return(buffer);
                }

                await file.FlushAsync(cancellationToken).ConfigureAwait(false);
            }
        }
        finally
        {
            await file.DisposeAsync().ConfigureAwait(false);
        }

        if (lost is not null)
        {
            throw await MarkFailedAsync(record, tempPath, lost).ConfigureAwait(false);
        }
    }

    private async Task<UploadPaths> ResolveUploadPathsAsync(
        FileTransferRecord record,
        CancellationToken cancellationToken)
    {
        var root = await _roots.RequireAsync(record.RootId, cancellationToken).ConfigureAwait(false);
        var (parentPath, name) = FileRelativePath.SplitLast(record.RelativePath);
        var parent = AuthorizedPathResolver.ResolveDirectory(root, parentPath);
        var targetPath = AuthorizedPathResolver.CombineChildPath(parent, name);
        var tempPath = BuildTempPath(parent.FullPath, record.Id);
        return new UploadPaths(targetPath, tempPath);
    }

    private async Task<FileOperationException> MarkFailedAsync(
        FileTransferRecord record,
        string? tempPath,
        FileOperationException error)
    {
        TryDeleteFile(tempPath);
        await _transfers.FailAsync(record.Id, record.DeviceId, error.ErrorCode, CancellationToken.None)
            .ConfigureAwait(false);
        return error;
    }

    private static FileOperationException? GetTargetConflict(string targetPath, bool overwrite)
    {
        var attributes = AuthorizedPathResolver.GetAttributesIfExists(targetPath);

        if (attributes is null)
        {
            return null;
        }

        if ((attributes.Value & FileAttributes.ReparsePoint) != 0)
        {
            return FileErrors.InvalidPath("El destino es un enlace o punto de unión no permitido.");
        }

        if ((attributes.Value & FileAttributes.Directory) != 0)
        {
            return FileErrors.FileConflict("Ya existe una carpeta con ese nombre.");
        }

        return overwrite ? null : FileErrors.FileConflict();
    }

    private static void EnsureFreeSpace(string destinationParent, long sizeBytes)
    {
        var pathRoot = Path.GetPathRoot(destinationParent);

        if (string.IsNullOrEmpty(pathRoot))
        {
            throw FileErrors.FileOperationFailed("No se pudo determinar la unidad de destino.");
        }

        DriveInfo drive;

        try
        {
            drive = new DriveInfo(pathRoot);
        }
        catch (Exception exception) when (exception is ArgumentException or NotSupportedException)
        {
            throw FileErrors.FileOperationFailed("No se pudo determinar la unidad de destino.");
        }

        bool isReady;
        long availableFreeSpace;

        try
        {
            isReady = drive.IsReady;
            availableFreeSpace = isReady ? drive.AvailableFreeSpace : 0;
        }
        catch (Exception exception) when (exception is IOException or UnauthorizedAccessException)
        {
            throw FileErrors.FileOperationFailed("No se pudo consultar el espacio libre del destino.");
        }

        if (!isReady)
        {
            throw FileErrors.FileOperationFailed("La unidad de destino no está disponible.");
        }

        if (availableFreeSpace < sizeBytes)
        {
            throw FileErrors.InsufficientSpace();
        }
    }

    private static void CreateEmptyTempFile(string tempPath)
    {
        try
        {
            using var stream = new FileStream(
                tempPath,
                FileMode.CreateNew,
                FileAccess.Write,
                FileShare.None,
                bufferSize: 1,
                FileOptions.None);
        }
        catch (UnauthorizedAccessException)
        {
            throw FileErrors.AccessDenied();
        }
        catch (IOException)
        {
            throw FileErrors.FileOperationFailed();
        }
    }

    private static async Task<string> ComputeSha256Async(string tempPath, CancellationToken cancellationToken)
    {
        FileStream stream;

        try
        {
            stream = new FileStream(
                tempPath,
                FileMode.Open,
                FileAccess.Read,
                FileShare.Read,
                bufferSize: 81920,
                FileOptions.Asynchronous | FileOptions.SequentialScan);
        }
        catch (Exception exception) when (exception is FileNotFoundException or DirectoryNotFoundException)
        {
            throw FileErrors.UploadLost();
        }
        catch (UnauthorizedAccessException)
        {
            throw FileErrors.AccessDenied();
        }
        catch (IOException)
        {
            throw FileErrors.FileOperationFailed();
        }

        await using (stream.ConfigureAwait(false))
        {
            var hash = await SHA256.HashDataAsync(stream, cancellationToken).ConfigureAwait(false);
            return Convert.ToHexStringLower(hash);
        }
    }

    private static string NormalizeSha256(string? value)
    {
        if (value is null || value.Length != 64)
        {
            throw FileErrors.InvalidSha256();
        }

        try
        {
            return Convert.ToHexStringLower(Convert.FromHexString(value));
        }
        catch (FormatException)
        {
            throw FileErrors.InvalidSha256();
        }
    }

    private static string BuildTempPath(string parentFullPath, string uploadId)
    {
        return Path.Combine(parentFullPath, $"{FileRelativePath.ReservedPrefix}upload-{uploadId}.part");
    }

    private static void TryDeleteFile(string? tempPath)
    {
        if (string.IsNullOrEmpty(tempPath))
        {
            return;
        }

        try
        {
            File.Delete(tempPath);
        }
        catch (IOException exception)
        {
            Trace.TraceWarning("No se pudo borrar el temporal de subida: {0}", exception.GetType().Name);
        }
        catch (UnauthorizedAccessException exception)
        {
            Trace.TraceWarning("No se pudo borrar el temporal de subida: {0}", exception.GetType().Name);
        }
    }

    private sealed record UploadPaths(string TargetPath, string TempPath);
}
