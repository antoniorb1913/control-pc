using System.IO;

namespace ControlPc.DesktopAgent.Files;

internal sealed class FileCatalogService
{
    private readonly AuthorizedRootService _roots;

    public FileCatalogService(AuthorizedRootService roots)
    {
        ArgumentNullException.ThrowIfNull(roots);
        _roots = roots;
    }

    public async Task<FileListing> ListAsync(
        string rootId,
        string? requestedPath,
        CancellationToken cancellationToken)
    {
        var root = await _roots.RequireAsync(rootId, cancellationToken).ConfigureAwait(false);
        var normalizedPath = FileRelativePath.Normalize(requestedPath, allowEmpty: true, allowTrailingSeparator: true);
        var directory = AuthorizedPathResolver.ResolveDirectory(root, normalizedPath);
        var entries = EnumerateEntries(normalizedPath, directory.FullPath);
        var ordered = entries
            .OrderByDescending(entry => entry.IsDirectory)
            .ThenBy(entry => entry.Name, StringComparer.OrdinalIgnoreCase)
            .ThenBy(entry => entry.Name, StringComparer.Ordinal)
            .ToArray();
        return new FileListing(root.Id, normalizedPath, ordered);
    }

    public async Task<ResolvedEntry> GetMetadataAsync(
        string rootId,
        string? requestedPath,
        CancellationToken cancellationToken)
    {
        var root = await _roots.RequireAsync(rootId, cancellationToken).ConfigureAwait(false);
        var normalizedPath = FileRelativePath.Normalize(requestedPath, allowEmpty: true, allowTrailingSeparator: true);
        return AuthorizedPathResolver.ResolveEntry(root, normalizedPath);
    }

    private static List<FileEntry> EnumerateEntries(string parentPath, string fullPath)
    {
        var entries = new List<FileEntry>();

        try
        {
            var options = new EnumerationOptions
            {
                IgnoreInaccessible = true,
                AttributesToSkip = 0,
                RecurseSubdirectories = false,
                ReturnSpecialDirectories = false,
            };
            var directory = new DirectoryInfo(fullPath);

            foreach (var fileSystemInfo in directory.EnumerateFileSystemInfos("*", options))
            {
                var entry = TryCreateEntry(parentPath, fileSystemInfo);

                if (entry is not null)
                {
                    entries.Add(entry);
                }
            }
        }
        catch (DirectoryNotFoundException)
        {
            throw FileErrors.DirectoryNotFound();
        }
        catch (UnauthorizedAccessException)
        {
            throw FileErrors.AccessDenied();
        }
        catch (IOException)
        {
            throw FileErrors.FileOperationFailed();
        }

        return entries;
    }

    private static FileEntry? TryCreateEntry(string parentPath, FileSystemInfo fileSystemInfo)
    {
        if (!FileRelativePath.IsValidSegment(fileSystemInfo.Name))
        {
            return null;
        }

        try
        {
            var attributes = fileSystemInfo.Attributes;

            if ((attributes & FileAttributes.ReparsePoint) != 0)
            {
                return null;
            }

            var isDirectory = (attributes & FileAttributes.Directory) != 0;
            long? sizeBytes = isDirectory || fileSystemInfo is not FileInfo fileInfo ? null : fileInfo.Length;
            var createdAtUtc = AuthorizedPathResolver.ToUtcOffset(fileSystemInfo.CreationTimeUtc);
            var modifiedAtUtc = AuthorizedPathResolver.ToUtcOffset(fileSystemInfo.LastWriteTimeUtc);
            return new FileEntry(
                fileSystemInfo.Name,
                FileRelativePath.Combine(parentPath, fileSystemInfo.Name),
                isDirectory,
                sizeBytes,
                createdAtUtc,
                modifiedAtUtc);
        }
        catch (Exception exception) when (exception is FileNotFoundException or DirectoryNotFoundException or IOException or UnauthorizedAccessException)
        {
            return null;
        }
    }
}
