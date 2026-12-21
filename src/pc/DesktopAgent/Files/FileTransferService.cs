using ControlPc.DesktopAgent.Storage;

namespace ControlPc.DesktopAgent.Files;

internal sealed class FileTransferService
{
    private readonly AgentStorage _storage;
    private readonly TimeProvider _timeProvider;

    public FileTransferService(AgentStorage storage, TimeProvider? timeProvider = null)
    {
        ArgumentNullException.ThrowIfNull(storage);

        _storage = storage;
        _timeProvider = timeProvider ?? TimeProvider.System;
    }

    public static string NewId()
    {
        return Guid.NewGuid().ToString("N");
    }

    public DateTimeOffset GetUtcNow()
    {
        return _timeProvider.GetUtcNow();
    }

    public async Task AddAsync(FileTransferRecord record, CancellationToken cancellationToken)
    {
        ArgumentNullException.ThrowIfNull(record);
        await _storage.AddFileTransferAsync(record, cancellationToken).ConfigureAwait(false);
    }

    public async Task<FileTransferRecord?> GetAsync(
        string id,
        string deviceId,
        CancellationToken cancellationToken)
    {
        ArgumentException.ThrowIfNullOrWhiteSpace(id);
        ArgumentException.ThrowIfNullOrWhiteSpace(deviceId);
        return await _storage.GetFileTransferAsync(id, deviceId, cancellationToken).ConfigureAwait(false);
    }

    public async Task<IReadOnlyList<FileTransferRecord>> ListAsync(
        string deviceId,
        int limit,
        CancellationToken cancellationToken)
    {
        ArgumentException.ThrowIfNullOrWhiteSpace(deviceId);

        if (limit < 1 || limit > FileTransferOptions.MaxHistoryLimit)
        {
            throw new ArgumentOutOfRangeException(
                nameof(limit),
                limit,
                $"El límite debe estar entre 1 y {FileTransferOptions.MaxHistoryLimit}.");
        }

        return await _storage.ListFileTransfersAsync(deviceId, limit, cancellationToken).ConfigureAwait(false);
    }

    public async Task<int> ClearFinishedAsync(
        string deviceId,
        CancellationToken cancellationToken)
    {
        ArgumentException.ThrowIfNullOrWhiteSpace(deviceId);
        return await _storage.ClearFileTransfersAsync(deviceId, cancellationToken).ConfigureAwait(false);
    }

    public async Task<bool> DeleteFinishedAsync(
        string id,
        string deviceId,
        CancellationToken cancellationToken)
    {
        ArgumentException.ThrowIfNullOrWhiteSpace(id);
        ArgumentException.ThrowIfNullOrWhiteSpace(deviceId);
        return await _storage.DeleteFileTransferAsync(id, deviceId, cancellationToken).ConfigureAwait(false);
    }

    public async Task<bool> UpdateProgressAsync(
        string id,
        string deviceId,
        long transferredBytes,
        CancellationToken cancellationToken)
    {
        return await _storage.UpdateFileTransferProgressAsync(
                id,
                deviceId,
                transferredBytes,
                _timeProvider.GetUtcNow(),
                cancellationToken)
            .ConfigureAwait(false);
    }

    public async Task<bool> CompleteAsync(
        string id,
        string deviceId,
        long transferredBytes,
        CancellationToken cancellationToken)
    {
        return await _storage.CompleteFileTransferAsync(
                id,
                deviceId,
                transferredBytes,
                _timeProvider.GetUtcNow(),
                cancellationToken)
            .ConfigureAwait(false);
    }

    public async Task<bool> FailAsync(
        string id,
        string deviceId,
        string errorCode,
        CancellationToken cancellationToken)
    {
        return await _storage.FailFileTransferAsync(
                id,
                deviceId,
                errorCode,
                _timeProvider.GetUtcNow(),
                cancellationToken)
            .ConfigureAwait(false);
    }

    public async Task<bool> CancelAsync(
        string id,
        string deviceId,
        CancellationToken cancellationToken)
    {
        return await _storage.CancelFileTransferAsync(
                id,
                deviceId,
                _timeProvider.GetUtcNow(),
                cancellationToken)
            .ConfigureAwait(false);
    }
}
