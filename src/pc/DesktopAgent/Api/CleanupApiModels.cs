namespace ControlPc.DesktopAgent.Api;

internal sealed record AgentCleanupPreviewResponse(
    string ConfirmationToken,
    DateTimeOffset ExpiresAtUtc,
    IReadOnlyList<AgentCleanupCategoryPreview> Categories);

internal sealed record AgentCleanupCategoryPreview(
    string Id,
    string Name,
    bool Available,
    long Files,
    long Bytes,
    string? UnavailableReason);

internal sealed record AgentCleanupExecuteRequest(
    string? ConfirmationToken,
    IReadOnlyList<string>? Categories);

internal sealed record AgentCleanupExecuteResponse(
    DateTimeOffset CompletedAtUtc,
    IReadOnlyList<AgentCleanupCategoryCleanup> Categories);

internal sealed record AgentCleanupCategoryCleanup(
    string Id,
    string Name,
    bool Success,
    long DeletedFiles,
    long DeletedBytes,
    long SkippedFiles,
    long SkippedBytes,
    string? Message);
