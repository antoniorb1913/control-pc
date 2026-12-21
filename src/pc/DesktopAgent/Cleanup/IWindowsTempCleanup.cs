namespace ControlPc.DesktopAgent.Cleanup;

internal interface IWindowsTempCleanup
{
    Task<WindowsTempPreview> PreviewAsync(CancellationToken cancellationToken);

    Task<WindowsTempCleanupOutcome> CleanAsync(CancellationToken cancellationToken);
}

internal sealed record WindowsTempPreview(
    bool Available,
    long Files,
    long Bytes,
    string? Message);

internal sealed record WindowsTempCleanupOutcome(
    bool Success,
    bool Available,
    long DeletedFiles,
    long DeletedBytes,
    long SkippedFiles,
    long SkippedBytes,
    string? Message);
