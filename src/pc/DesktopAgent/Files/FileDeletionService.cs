using ControlPc.DesktopAgent.Storage;

namespace ControlPc.DesktopAgent.Files;

internal sealed class FileDeletionService
{
    private readonly AuthorizedRootService _roots;
    private readonly IRecycleBin _recycleBin;
    private readonly AgentStorage _storage;
    private readonly TimeProvider _timeProvider;

    public FileDeletionService(
        AuthorizedRootService roots,
        IRecycleBin recycleBin,
        AgentStorage storage,
        TimeProvider? timeProvider = null)
    {
        ArgumentNullException.ThrowIfNull(roots);
        ArgumentNullException.ThrowIfNull(recycleBin);
        ArgumentNullException.ThrowIfNull(storage);

        _roots = roots;
        _recycleBin = recycleBin;
        _storage = storage;
        _timeProvider = timeProvider ?? TimeProvider.System;
    }

    public async Task DeleteAsync(
        string deviceId,
        string rootId,
        string? requestedPath,
        CancellationToken cancellationToken)
    {
        ArgumentException.ThrowIfNullOrWhiteSpace(deviceId);

        if (string.IsNullOrWhiteSpace(requestedPath))
        {
            throw FileErrors.InvalidPath("Indica qué quieres borrar.");
        }

        var normalizedPath = FileRelativePath.Normalize(
            requestedPath,
            allowEmpty: false,
            allowTrailingSeparator: true);
        var root = await _roots.RequireAsync(rootId, cancellationToken).ConfigureAwait(false);
        var resolved = AuthorizedPathResolver.ResolveEntry(root, normalizedPath);
        var deleted = await Task.Run(
                () => _recycleBin.DeleteToRecycleBin(resolved.FullPath),
                CancellationToken.None)
            .ConfigureAwait(false);

        if (!deleted)
        {
            throw FileErrors.DeleteFailed();
        }

        await FileAudit.RecordAsync(
                _storage,
                _timeProvider,
                "file_deleted",
                deviceId,
                $"{root.Id}:{normalizedPath}",
                CancellationToken.None)
            .ConfigureAwait(false);
    }
}
