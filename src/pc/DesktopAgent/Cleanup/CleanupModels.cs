using System.Security.Cryptography;

namespace ControlPc.DesktopAgent.Cleanup;

internal enum CleanupCategory
{
    RecycleBin,
    Downloads,
    UserTemp,
    WindowsTemp,
}

internal static class CleanupCategories
{
    public const string RecycleBinId = "recycle_bin";
    public const string DownloadsId = "downloads";
    public const string UserTempId = "user_temp";
    public const string WindowsTempId = "windows_temp";

    public static IReadOnlyList<CleanupCategory> All { get; } =
    [
        CleanupCategory.RecycleBin,
        CleanupCategory.Downloads,
        CleanupCategory.UserTemp,
        CleanupCategory.WindowsTemp,
    ];

    public static string Id(CleanupCategory category)
    {
        return category switch
        {
            CleanupCategory.RecycleBin => RecycleBinId,
            CleanupCategory.Downloads => DownloadsId,
            CleanupCategory.UserTemp => UserTempId,
            CleanupCategory.WindowsTemp => WindowsTempId,
            _ => throw new ArgumentOutOfRangeException(nameof(category), category, "Categoría de limpieza no válida."),
        };
    }

    public static string Name(CleanupCategory category)
    {
        return category switch
        {
            CleanupCategory.RecycleBin => "Papelera de reciclaje",
            CleanupCategory.Downloads => "Descargas",
            CleanupCategory.UserTemp => "Temporales del usuario",
            CleanupCategory.WindowsTemp => "Temporales de Windows",
            _ => throw new ArgumentOutOfRangeException(nameof(category), category, "Categoría de limpieza no válida."),
        };
    }

    public static bool TryParse(string? value, out CleanupCategory category)
    {
        foreach (var candidate in All)
        {
            if (string.Equals(value, Id(candidate), StringComparison.Ordinal))
            {
                category = candidate;
                return true;
            }
        }

        category = default;
        return false;
    }
}

internal sealed record CleanupCategoryPreview(
    CleanupCategory Category,
    bool Available,
    long Files,
    long Bytes,
    string? UnavailableReason);

internal sealed record CleanupPreview(
    string ConfirmationToken,
    DateTimeOffset ExpiresAtUtc,
    IReadOnlyList<CleanupCategoryPreview> Categories);

internal sealed record CleanupExecutionRequest(
    string? ConfirmationToken,
    IReadOnlyList<CleanupCategory> Categories);

internal sealed record CleanupCategoryResult(
    CleanupCategory Category,
    bool Success,
    long DeletedFiles,
    long DeletedBytes,
    long SkippedFiles,
    long SkippedBytes,
    string? Message);

internal sealed record CleanupExecutionResult(
    DateTimeOffset CompletedAtUtc,
    IReadOnlyList<CleanupCategoryResult> Categories);

internal static class CleanupConfirmationTokens
{
    private const int TokenBytes = 32;

    public static string Create()
    {
        return Convert.ToBase64String(RandomNumberGenerator.GetBytes(TokenBytes))
            .TrimEnd('=')
            .Replace('+', '-')
            .Replace('/', '_');
    }
}
