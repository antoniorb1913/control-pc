using System.Security.Cryptography;
using System.Text;

namespace ControlPc.DesktopAgent.Security;

internal static class SecretHash
{
    public static string CreateHex(string secret)
    {
        ArgumentNullException.ThrowIfNull(secret);

        var hash = SHA256.HashData(Encoding.UTF8.GetBytes(secret));
        return Convert.ToHexStringLower(hash);
    }

    public static bool FixedTimeEquals(string firstHex, string secondHex)
    {
        var first = Convert.FromHexString(firstHex);
        var second = Convert.FromHexString(secondHex);
        return CryptographicOperations.FixedTimeEquals(first, second);
    }
}
