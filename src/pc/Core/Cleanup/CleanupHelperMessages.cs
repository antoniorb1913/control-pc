namespace ControlPc.Core.Cleanup;

public sealed record CleanupHelperRequest(
    string? ProtocolVersion,
    string? Command);

public sealed record CleanupHelperResponse
{
    public required string ProtocolVersion { get; init; }

    public required string Kind { get; init; }

    public bool Success { get; init; }

    public bool Available { get; init; }

    public long Files { get; init; }

    public long Bytes { get; init; }

    public long DeletedFiles { get; init; }

    public long DeletedBytes { get; init; }

    public long SkippedFiles { get; init; }

    public long SkippedBytes { get; init; }

    public string? Error { get; init; }

    public string? Message { get; init; }
}
