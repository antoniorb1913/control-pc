using System.Buffers;
using System.IO;

namespace ControlPc.DesktopAgent.Files;

internal static class FileRelativePath
{
    public const string ReservedPrefix = ".controlpc-";
    public const int MaxSegmentLength = 255;
    public const int MaxPathLength = 1024;

    private static readonly SearchValues<char> InvalidSegmentChars = SearchValues.Create("<>:\"|?*");

    private static readonly HashSet<string> ReservedDeviceNames = new(
        ["CON", "PRN", "AUX", "NUL", "COM1", "COM2", "COM3", "COM4", "COM5", "COM6", "COM7", "COM8", "COM9",
            "LPT1", "LPT2", "LPT3", "LPT4", "LPT5", "LPT6", "LPT7", "LPT8", "LPT9"],
        StringComparer.OrdinalIgnoreCase);

    public static string Normalize(
        string? value,
        bool allowEmpty,
        bool allowTrailingSeparator)
    {
        if (string.IsNullOrEmpty(value))
        {
            if (allowEmpty)
            {
                return string.Empty;
            }

            throw FileErrors.InvalidPath("Indica una ruta.");
        }

        if (value.Contains('\0'))
        {
            throw FileErrors.InvalidPath();
        }

        var candidate = value.Replace('\\', '/');

        if (candidate.StartsWith('/'))
        {
            throw FileErrors.InvalidPath();
        }

        if (allowTrailingSeparator)
        {
            candidate = candidate.TrimEnd('/');
        }
        else if (candidate.EndsWith('/'))
        {
            throw FileErrors.InvalidPath();
        }

        if (candidate.Length == 0)
        {
            if (allowEmpty)
            {
                return string.Empty;
            }

            throw FileErrors.InvalidPath("Indica una ruta.");
        }

        if (candidate.Length > MaxPathLength)
        {
            throw FileErrors.InvalidPath("La ruta es demasiado larga.");
        }

        var segments = candidate.Split('/');

        foreach (var segment in segments)
        {
            ValidateSegment(segment);
        }

        return string.Join('/', segments);
    }

    public static bool IsValidSegment(string segment)
    {
        if (string.IsNullOrEmpty(segment)
            || segment.Length > MaxSegmentLength
            || string.IsNullOrWhiteSpace(segment)
            || segment is "." or ".."
            || segment[^1] is '.' or ' '
            || segment.StartsWith(ReservedPrefix, StringComparison.OrdinalIgnoreCase)
            || segment.AsSpan().IndexOfAny(InvalidSegmentChars) >= 0)
        {
            return false;
        }

        foreach (var character in segment)
        {
            if (char.IsControl(character))
            {
                return false;
            }
        }

        var stem = segment;
        var dotIndex = segment.IndexOf('.');

        if (dotIndex >= 0)
        {
            stem = segment[..dotIndex];
            stem = stem.TrimEnd(' ', '.');
        }

        return !ReservedDeviceNames.Contains(stem);
    }

    public static (string Parent, string Name) SplitLast(string normalizedPath)
    {
        ArgumentException.ThrowIfNullOrEmpty(normalizedPath);

        var separatorIndex = normalizedPath.LastIndexOf('/');

        return separatorIndex < 0
            ? (string.Empty, normalizedPath)
            : (normalizedPath[..separatorIndex], normalizedPath[(separatorIndex + 1)..]);
    }

    public static string GetName(string normalizedPath)
    {
        ArgumentException.ThrowIfNullOrEmpty(normalizedPath);
        var separatorIndex = normalizedPath.LastIndexOf('/');
        return separatorIndex < 0 ? normalizedPath : normalizedPath[(separatorIndex + 1)..];
    }

    public static string Combine(string parentPath, string name)
    {
        ArgumentNullException.ThrowIfNull(parentPath);
        ArgumentException.ThrowIfNullOrEmpty(name);

        return parentPath.Length == 0 ? name : $"{parentPath}/{name}";
    }

    private static void ValidateSegment(string segment)
    {
        if (!IsValidSegment(segment))
        {
            throw FileErrors.InvalidPath();
        }
    }
}
