using System.IO;
using System.Text;
using ControlPc.DesktopAgent.Security;

namespace ControlPc.DesktopAgent.Tests;

public sealed class AgentCertificateStoreTests
{
    [Fact]
    public async Task LoadOrCreatePersistsDpapiProtectedCertificateAndReusesIt()
    {
        using var directory = new TemporaryDirectory();
        var path = Path.Combine(directory.Path, "agent.pfx.dpapi");
        var store = new AgentCertificateStore(path);

        string fingerprint;

        using (var first = await store.LoadOrCreateAsync(CancellationToken.None))
        {
            Assert.True(first.Certificate.HasPrivateKey);
            Assert.Matches("^[0-9a-f]{64}$", first.FingerprintSha256);
            Assert.True(first.Certificate.NotAfter > DateTime.UtcNow.AddYears(4));
            fingerprint = first.FingerprintSha256;
        }

        Assert.True(File.Exists(path));
        var storedBytes = await File.ReadAllBytesAsync(path);
        var storedText = Encoding.ASCII.GetString(storedBytes);

        Assert.NotEmpty(storedBytes);
        Assert.DoesNotContain("PRIVATE KEY", storedText, StringComparison.Ordinal);
        Assert.DoesNotContain("CERTIFICATE", storedText, StringComparison.Ordinal);

        using var second = await store.LoadOrCreateAsync(CancellationToken.None);
        Assert.Equal(fingerprint, second.FingerprintSha256);
        Assert.True(second.Certificate.HasPrivateKey);
    }
}
