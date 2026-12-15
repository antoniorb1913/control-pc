namespace ControlPc.DesktopAgent.Devices;

internal sealed record DeviceRecord(
    string Id,
    string Name,
    string TokenHash,
    DevicePermissions Permissions,
    DateTimeOffset CreatedAtUtc,
    DateTimeOffset? RevokedAtUtc);
