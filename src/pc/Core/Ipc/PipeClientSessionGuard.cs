using System.Runtime.InteropServices;
using System.Runtime.Versioning;
using Microsoft.Win32.SafeHandles;

namespace ControlPc.Core.Ipc;

[SupportedOSPlatform("windows")]
public static class PipeClientSessionGuard
{
    private const uint NoActiveConsoleSession = uint.MaxValue;

    public static bool IsActiveConsoleSessionClient(SafePipeHandle pipe)
    {
        ArgumentNullException.ThrowIfNull(pipe);

        return TryGetClientSessionId(pipe, out var clientSessionId)
            && IsAllowed(clientSessionId, WTSGetActiveConsoleSessionId());
    }

    internal static bool TryGetClientSessionId(SafePipeHandle pipe, out uint clientSessionId)
    {
        ArgumentNullException.ThrowIfNull(pipe);
        return GetNamedPipeClientSessionId(pipe, out clientSessionId);
    }

    internal static bool IsAllowed(uint clientSessionId, uint activeConsoleSessionId)
    {
        return activeConsoleSessionId != NoActiveConsoleSession
            && clientSessionId == activeConsoleSessionId;
    }

    [DllImport("kernel32.dll", SetLastError = true)]
    [return: MarshalAs(UnmanagedType.Bool)]
    private static extern bool GetNamedPipeClientSessionId(
        SafePipeHandle pipe,
        out uint clientSessionId);

    [DllImport("kernel32.dll")]
    private static extern uint WTSGetActiveConsoleSessionId();
}
