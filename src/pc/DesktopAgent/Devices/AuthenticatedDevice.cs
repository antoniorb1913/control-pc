namespace ControlPc.DesktopAgent.Devices;

internal sealed record AuthenticatedDevice(
    string Id,
    string Name,
    DevicePermissions Permissions)
{
    public bool HasPermission(DevicePermissions permission)
    {
        return (Permissions & permission) == permission;
    }
}
