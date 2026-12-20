using System.Diagnostics;
using System.IO;
using ControlPc.DesktopAgent.Storage;

namespace ControlPc.DesktopAgent.Files;

internal sealed class FileDownloadService
{
    private readonly AuthorizedRootService _roots;
    private readonly FileTransferService _transfers;
    private readonly AgentStorage _storage;
    private readonly TimeProvider _timeProvider;

    public FileDownloadService(
        AuthorizedRootService roots,
        FileTransferService transfers,
        AgentStorage storage,
        TimeProvider? timeProvider = null)
    {
        ArgumentNullException.ThrowIfNull(roots);
        ArgumentNullException.ThrowIfNull(transfers);
        ArgumentNullException.ThrowIfNull(storage);

        _roots = roots;
        _transfers = transfers;
        _storage = storage;
        _timeProvider = timeProvider ?? TimeProvider.System;
    }

    public async Task<FileDownloadPlan> PrepareAsync(
        string deviceId,
        string rootId,
        string? requestedPath,
        string? rangeHeader,
        CancellationToken cancellationToken)
    {
        ArgumentException.ThrowIfNullOrWhiteSpace(deviceId);

        if (string.IsNullOrWhiteSpace(requestedPath))
        {
            throw FileErrors.InvalidPath("Indica el archivo que quieres descargar.");
        }

        var normalizedPath = FileRelativePath.Normalize(
            requestedPath,
            allowEmpty: false,
            allowTrailingSeparator: false);
        var root = await _roots.RequireAsync(rootId, cancellationToken).ConfigureAwait(false);
        var resolved = AuthorizedPathResolver.ResolveEntry(root, normalizedPath);

        if (resolved.Entry.IsDirectory)
        {
            throw FileErrors.NotAFile();
        }

        var stream = OpenRead(resolved.FullPath);

        try
        {
            var totalLength = stream.Length;
            var parseResult = ByteRangeHeader.TryParseDownload(rangeHeader, totalLength, out var range);

            if (parseResult == ByteRangeParseResult.Invalid)
            {
                throw FileErrors.RangeNotSatisfiable(totalLength);
            }

            var start = 0L;
            var length = totalLength;
            var rangeRequested = false;

            if (parseResult == ByteRangeParseResult.Valid && range is { } parsedRange)
            {
                start = parsedRange.Start;
                length = parsedRange.End - parsedRange.Start + 1;
                rangeRequested = true;
                stream.Seek(start, SeekOrigin.Begin);
            }

            var now = _timeProvider.GetUtcNow();
            var transfer = new FileTransferRecord(
                FileTransferService.NewId(),
                deviceId,
                root.Id,
                normalizedPath,
                FileTransferDirection.Download,
                FileTransferStatus.InProgress,
                length,
                TransferredBytes: 0,
                Sha256: null,
                Overwrite: false,
                ErrorCode: null,
                now,
                now,
                CompletedAtUtc: null);
            await _transfers.AddAsync(transfer, cancellationToken).ConfigureAwait(false);
            return new FileDownloadPlan(
                transfer.Id,
                deviceId,
                root.Id,
                normalizedPath,
                stream,
                start,
                length,
                totalLength,
                rangeRequested);
        }
        catch
        {
            stream.Dispose();
            throw;
        }
    }

    public async Task CompleteAsync(
        FileDownloadPlan plan,
        long bytesSent,
        CancellationToken cancellationToken)
    {
        ArgumentNullException.ThrowIfNull(plan);

        if (bytesSent < 0 || bytesSent > plan.Length)
        {
            throw new ArgumentOutOfRangeException(nameof(bytesSent), bytesSent, "La descarga envió más bytes de los esperados.");
        }

        var completed = await _transfers.CompleteAsync(
                plan.TransferId,
                plan.DeviceId,
                bytesSent,
                cancellationToken)
            .ConfigureAwait(false);

        if (!completed)
        {
            Trace.TraceWarning("La descarga {0} ya no estaba en curso al completarse.", plan.TransferId);
            return;
        }

        await FileAudit.RecordAsync(
                _storage,
                _timeProvider,
                "file_downloaded",
                plan.DeviceId,
                $"{plan.RootId}:{plan.RelativePath}",
                CancellationToken.None)
            .ConfigureAwait(false);
    }

    public async Task FailAsync(
        FileDownloadPlan plan,
        long bytesSent,
        CancellationToken cancellationToken)
    {
        ArgumentNullException.ThrowIfNull(plan);

        if (bytesSent < 0)
        {
            bytesSent = 0;
        }

        if (bytesSent > plan.Length)
        {
            bytesSent = plan.Length;
        }

        if (bytesSent > 0)
        {
            await _transfers.UpdateProgressAsync(
                    plan.TransferId,
                    plan.DeviceId,
                    bytesSent,
                    cancellationToken)
                .ConfigureAwait(false);
        }

        await _transfers.FailAsync(
                plan.TransferId,
                plan.DeviceId,
                FileErrorCodes.FileOperationFailed,
                cancellationToken)
            .ConfigureAwait(false);
    }

    private static FileStream OpenRead(string fullPath)
    {
        try
        {
            return new FileStream(
                fullPath,
                FileMode.Open,
                FileAccess.Read,
                FileShare.Read,
                bufferSize: 81920,
                FileOptions.Asynchronous | FileOptions.SequentialScan);
        }
        catch (UnauthorizedAccessException)
        {
            throw FileErrors.AccessDenied();
        }
        catch (FileNotFoundException)
        {
            throw FileErrors.FileNotFound();
        }
        catch (DirectoryNotFoundException)
        {
            throw FileErrors.FileNotFound();
        }
        catch (IOException)
        {
            throw FileErrors.FileOperationFailed();
        }
    }
}
