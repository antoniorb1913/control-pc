namespace ControlPc.DesktopAgent.Storage;

internal sealed record AuditEntry(
    long Id,
    DateTimeOffset TimestampUtc,
    string EventType,
    string? DeviceId,
    string? Detail);
