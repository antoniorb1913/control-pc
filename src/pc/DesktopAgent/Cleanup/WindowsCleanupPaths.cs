using System.IO;
using System.Runtime.InteropServices;

namespace ControlPc.DesktopAgent.Cleanup;

internal sealed record CleanupPaths(
    string DownloadsPath,
    string UserTempPath);

internal static class WindowsCleanupPaths
{
    private static readonly Guid DownloadsFolderId = new("374DE290-123F-4565-9164-39C4925E467B");

    public static CleanupPaths Resolve()
    {
        var downloads = TryGetKnownFolderPath(DownloadsFolderId);

        if (string.IsNullOrWhiteSpace(downloads))
        {
            downloads = Path.Combine(
                Environment.GetFolderPath(Environment.SpecialFolder.UserProfile),
                "Downloads");
        }

        var userTemp = Path.TrimEndingDirectorySeparator(Path.GetTempPath());
        return new CleanupPaths(downloads, userTemp);
    }

    private static string? TryGetKnownFolderPath(Guid folderId)
    {
        var result = SHGetKnownFolderPath(ref folderId, 0, IntPtr.Zero, out var pathPointer);

        if (result < 0 || pathPointer == IntPtr.Zero)
        {
            return null;
        }

        try
        {
            return Marshal.PtrToStringUni(pathPointer);
        }
        finally
        {
            Marshal.FreeCoTaskMem(pathPointer);
        }
    }

    [DllImport("shell32.dll", CharSet = CharSet.Unicode, ExactSpelling = true, PreserveSig = true)]
    private static extern int SHGetKnownFolderPath(
        ref Guid folderId,
        uint flags,
        IntPtr token,
        out IntPtr path);
}
