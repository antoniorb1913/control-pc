namespace ControlPc.DesktopAgent.Files;

internal sealed record AuthorizedRoot(
    string Id,
    string Name,
    string Path,
    DateTimeOffset CreatedAtUtc);

internal enum FileTransferDirection
{
    Download = 0,
    Upload = 1,
}

internal enum FileTransferStatus
{
    InProgress = 0,
    Completed = 1,
    Failed = 2,
    Cancelled = 3,
}

internal sealed record FileTransferRecord(
    string Id,
    string DeviceId,
    string RootId,
    string RelativePath,
    FileTransferDirection Direction,
    FileTransferStatus Status,
    long TotalBytes,
    long TransferredBytes,
    string? Sha256,
    bool Overwrite,
    string? ErrorCode,
    DateTimeOffset CreatedAtUtc,
    DateTimeOffset UpdatedAtUtc,
    DateTimeOffset? CompletedAtUtc);

internal sealed record FileEntry(
    string Name,
    string Path,
    bool IsDirectory,
    long? SizeBytes,
    DateTimeOffset CreatedAtUtc,
    DateTimeOffset ModifiedAtUtc);

internal sealed record FileListing(
    string RootId,
    string Path,
    IReadOnlyList<FileEntry> Entries);

internal sealed record ResolvedEntry(
    FileEntry Entry,
    string FullPath);
