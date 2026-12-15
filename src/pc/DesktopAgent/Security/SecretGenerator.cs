using System.Security.Cryptography;

namespace ControlPc.DesktopAgent.Security;

internal static class SecretGenerator
{
    public static string CreateBase64Url(int byteCount)
    {
        ArgumentOutOfRangeException.ThrowIfLessThan(byteCount, 1);

        var bytes = RandomNumberGenerator.GetBytes(byteCount);
        return Convert.ToBase64String(bytes)
            .TrimEnd('=')
            .Replace('+', '-')
            .Replace('/', '_');
    }
}
