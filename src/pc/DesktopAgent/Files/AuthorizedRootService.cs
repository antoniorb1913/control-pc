using ControlPc.DesktopAgent.Storage;

namespace ControlPc.DesktopAgent.Files;

internal sealed class AuthorizedRootService
{
    private readonly AgentStorage _storage;
    private readonly TimeProvider _timeProvider;

    public AuthorizedRootService(AgentStorage storage, TimeProvider? timeProvider = null)
    {
        ArgumentNullException.ThrowIfNull(storage);

        _storage = storage;
        _timeProvider = timeProvider ?? TimeProvider.System;
    }

    public async Task<IReadOnlyList<AuthorizedRoot>> ListAsync(CancellationToken cancellationToken)
    {
        return await _storage.ListFileRootsAsync(cancellationToken).ConfigureAwait(false);
    }

    public async Task<AuthorizedRoot?> GetAsync(string id, CancellationToken cancellationToken)
    {
        ArgumentException.ThrowIfNullOrWhiteSpace(id);
        return await _storage.GetFileRootAsync(id, cancellationToken).ConfigureAwait(false);
    }

    public async Task<AuthorizedRoot> RequireAsync(string? id, CancellationToken cancellationToken)
    {
        if (string.IsNullOrWhiteSpace(id))
        {
            throw FileErrors.RootNotFound();
        }

        var root = await _storage.GetFileRootAsync(id, cancellationToken).ConfigureAwait(false);
        return root ?? throw FileErrors.RootNotFound();
    }

    public async Task<AuthorizedRoot> AddAsync(string selectedPath, CancellationToken cancellationToken)
    {
        var fullPath = AuthorizedPathResolver.NormalizeRootPath(selectedPath, out var name);

        if (await _storage.FileRootPathExistsAsync(fullPath, cancellationToken).ConfigureAwait(false))
        {
            throw FileErrors.RootExists();
        }

        var root = new AuthorizedRoot(
            Guid.NewGuid().ToString("N"),
            name,
            fullPath,
            _timeProvider.GetUtcNow());

        if (!await _storage.AddFileRootAsync(root, cancellationToken).ConfigureAwait(false))
        {
            throw FileErrors.RootExists();
        }

        await FileAudit.RecordAsync(
                _storage,
                _timeProvider,
                "file_root_added",
                deviceId: null,
                $"{root.Name} ({root.Path})",
                cancellationToken)
            .ConfigureAwait(false);

        return root;
    }

    public async Task<bool> RemoveAsync(string id, CancellationToken cancellationToken)
    {
        ArgumentException.ThrowIfNullOrWhiteSpace(id);
        var root = await _storage.GetFileRootAsync(id, cancellationToken).ConfigureAwait(false);

        if (root is null)
        {
            return false;
        }

        var removed = await _storage.RemoveFileRootAsync(id, cancellationToken).ConfigureAwait(false);

        if (removed)
        {
            await FileAudit.RecordAsync(
                    _storage,
                    _timeProvider,
                    "file_root_removed",
                    deviceId: null,
                    $"{root.Name} ({root.Path})",
                    cancellationToken)
                .ConfigureAwait(false);
        }

        return removed;
    }
}
