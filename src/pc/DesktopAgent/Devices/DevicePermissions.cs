namespace ControlPc.DesktopAgent.Devices;

[Flags]
internal enum DevicePermissions
{
    None = 0,
    Monitor = 1 << 0,
    Files = 1 << 1,
    Cleanup = 1 << 2,
    All = Monitor | Files | Cleanup
}
