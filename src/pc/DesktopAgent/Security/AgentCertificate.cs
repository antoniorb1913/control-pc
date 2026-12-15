using System.Security.Cryptography;
using System.Security.Cryptography.X509Certificates;

namespace ControlPc.DesktopAgent.Security;

internal sealed class AgentCertificate : IDisposable
{
    public AgentCertificate(X509Certificate2 certificate)
    {
        ArgumentNullException.ThrowIfNull(certificate);

        Certificate = certificate;
        FingerprintSha256 = Convert.ToHexStringLower(SHA256.HashData(certificate.RawData));
    }

    public X509Certificate2 Certificate { get; }

    public string FingerprintSha256 { get; }

    public void Dispose()
    {
        Certificate.Dispose();
    }
}
