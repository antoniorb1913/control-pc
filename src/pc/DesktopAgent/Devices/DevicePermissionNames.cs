namespace ControlPc.DesktopAgent.Devices;

internal static class DevicePermissionNames
{
    public static IReadOnlyList<string> ToApiNames(DevicePermissions permissions)
    {
        var names = new List<string>(3);

        if ((permissions & DevicePermissions.Monitor) == DevicePermissions.Monitor)
        {
            names.Add("monitor");
        }

        if ((permissions & DevicePermissions.Files) == DevicePermissions.Files)
        {
            names.Add("files");
        }

        if ((permissions & DevicePermissions.Cleanup) == DevicePermissions.Cleanup)
        {
            names.Add("cleanup");
        }

        return names;
    }
}
