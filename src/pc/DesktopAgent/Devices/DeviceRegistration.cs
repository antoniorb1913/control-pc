namespace ControlPc.DesktopAgent.Devices;

internal sealed record DeviceRegistration(
    string DeviceId,
    string Token,
    DevicePermissions Permissions);
