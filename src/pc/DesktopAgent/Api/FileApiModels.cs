namespace ControlPc.DesktopAgent.Api;

internal sealed record AgentFileRootsResponse(
    IReadOnlyList<AgentFileRoot> Roots,
    long MaxUploadBytes,
    int MaxChunkBytes);

internal sealed record AgentFileRoot(
    string Id,
    string Name,
    string Path);

internal sealed record AgentFileListingResponse(
    string RootId,
    string Path,
    IReadOnlyList<AgentFileEntry> Entries);

internal sealed record AgentFileMetadataResponse(
    string RootId,
    AgentFileEntry Entry);

internal sealed record AgentFileEntry(
    string Name,
    string Path,
    string Kind,
    long? SizeBytes,
    DateTimeOffset CreatedAtUtc,
    DateTimeOffset ModifiedAtUtc);

internal sealed record AgentUploadCreateRequest(
    string? RootId,
    string? Path,
    long SizeBytes,
    string? Sha256,
    bool Overwrite);

internal sealed record AgentFileTransfersResponse(
    IReadOnlyList<AgentFileTransfer> Transfers);

internal sealed record AgentFileTransfer(
    string Id,
    string RootId,
    string Path,
    string Name,
    string Direction,
    string Status,
    long TotalBytes,
    long TransferredBytes,
    string? Sha256,
    string? Error,
    DateTimeOffset CreatedAtUtc,
    DateTimeOffset UpdatedAtUtc,
    DateTimeOffset? CompletedAtUtc);
