namespace ControlPc.DesktopAgent.Cleanup;

internal interface IRecycleBinMaintenance
{
    RecycleBinStats Query();

    RecycleBinEmptyOutcome Empty();
}

internal sealed record RecycleBinStats(
    long Files,
    long Bytes);

internal sealed record RecycleBinEmptyOutcome(
    bool Success,
    long DeletedFiles,
    long DeletedBytes,
    long SkippedFiles,
    long SkippedBytes,
    string? Message);
