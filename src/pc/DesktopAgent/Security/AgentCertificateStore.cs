using System.IO;
using System.Net;
using System.Net.NetworkInformation;
using System.Net.Sockets;
using System.Security.Cryptography;
using System.Security.Cryptography.X509Certificates;

namespace ControlPc.DesktopAgent.Security;

internal sealed class AgentCertificateStore
{
    private const string CertificateSubject = "CN=Control PC Agent";

    public AgentCertificateStore(string certificatePath)
    {
        ArgumentException.ThrowIfNullOrWhiteSpace(certificatePath);
        CertificatePath = certificatePath;
    }

    public string CertificatePath { get; }

    public void DeleteCertificate()
    {
        if (File.Exists(CertificatePath))
        {
            File.Delete(CertificatePath);
        }
    }

    public async Task<AgentCertificate> LoadOrCreateAsync(CancellationToken cancellationToken)
    {
        if (File.Exists(CertificatePath))
        {
            return await LoadExistingAsync(cancellationToken).ConfigureAwait(false);
        }

        var certificate = CreateSelfSigned();
        await SaveAsync(certificate, cancellationToken).ConfigureAwait(false);
        certificate.Dispose();
        return await LoadExistingAsync(cancellationToken).ConfigureAwait(false);
    }

    private async Task<AgentCertificate> LoadExistingAsync(CancellationToken cancellationToken)
    {
        byte[] protectedPfx;

        try
        {
            protectedPfx = await File.ReadAllBytesAsync(CertificatePath, cancellationToken).ConfigureAwait(false);
        }
        catch (IOException exception)
        {
            throw new InvalidOperationException(
                "No se pudo leer el certificado local del agente.",
                exception);
        }

        byte[] pfx;

        try
        {
            pfx = ProtectedData.Unprotect(protectedPfx, optionalEntropy: null, DataProtectionScope.CurrentUser);
        }
        catch (CryptographicException exception)
        {
            throw new InvalidOperationException(
                "No se pudo desproteger el certificado local. Solo puede usarlo la cuenta de Windows que lo creó.",
                exception);
        }

        X509Certificate2 certificate;

        try
        {
            certificate = X509CertificateLoader.LoadPkcs12(
                pfx,
                password: null,
                X509KeyStorageFlags.UserKeySet);
        }
        catch (CryptographicException exception)
        {
            throw new InvalidOperationException(
                "El certificado local del agente está dañado o no se puede cargar.",
                exception);
        }

        if (!certificate.HasPrivateKey)
        {
            certificate.Dispose();
            throw new InvalidOperationException(
                "El certificado local del agente no contiene su clave privada.");
        }

        var now = DateTimeOffset.UtcNow;
        var notBefore = new DateTimeOffset(certificate.NotBefore);
        var notAfter = new DateTimeOffset(certificate.NotAfter);

        if (now < notBefore || now > notAfter)
        {
            certificate.Dispose();
            throw new InvalidOperationException(
                "El certificado local del agente ha caducado o todavía no es válido. Hay que generarlo de nuevo y emparejar los móviles otra vez.");
        }

        return new AgentCertificate(certificate);
    }

    private async Task SaveAsync(X509Certificate2 certificate, CancellationToken cancellationToken)
    {
        var pfx = certificate.Export(X509ContentType.Pfx);

        try
        {
            var protectedPfx = ProtectedData.Protect(pfx, optionalEntropy: null, DataProtectionScope.CurrentUser);
            var directory = Path.GetDirectoryName(CertificatePath);

            if (!string.IsNullOrEmpty(directory))
            {
                Directory.CreateDirectory(directory);
            }

            var temporaryPath = CertificatePath + ".tmp";

            try
            {
                await File.WriteAllBytesAsync(temporaryPath, protectedPfx, cancellationToken).ConfigureAwait(false);
                File.Move(temporaryPath, CertificatePath);
            }
            finally
            {
                if (File.Exists(temporaryPath))
                {
                    File.Delete(temporaryPath);
                }
            }
        }
        finally
        {
            CryptographicOperations.ZeroMemory(pfx);
        }
    }

    private static X509Certificate2 CreateSelfSigned()
    {
        using var rsa = RSA.Create(3072);
        var request = new CertificateRequest(
            CertificateSubject,
            rsa,
            HashAlgorithmName.SHA256,
            RSASignaturePadding.Pkcs1);

        request.CertificateExtensions.Add(
            new X509BasicConstraintsExtension(certificateAuthority: false, hasPathLengthConstraint: false, pathLengthConstraint: 0, critical: false));
        request.CertificateExtensions.Add(
            new X509KeyUsageExtension(
                X509KeyUsageFlags.DigitalSignature | X509KeyUsageFlags.KeyEncipherment,
                critical: true));
        request.CertificateExtensions.Add(
            new X509EnhancedKeyUsageExtension(
                new OidCollection { new Oid("1.3.6.1.5.5.7.3.1") },
                critical: false));

        var alternativeNames = new SubjectAlternativeNameBuilder();
        alternativeNames.AddDnsName("localhost");
        alternativeNames.AddIpAddress(IPAddress.Loopback);
        alternativeNames.AddIpAddress(IPAddress.IPv6Loopback);

        foreach (var address in GetLocalAddresses())
        {
            alternativeNames.AddIpAddress(address);
        }

        request.CertificateExtensions.Add(alternativeNames.Build());

        var now = DateTimeOffset.UtcNow;
        return request.CreateSelfSigned(
            now.AddDays(-1),
            now.AddYears(5));
    }

    private static IEnumerable<IPAddress> GetLocalAddresses()
    {
        foreach (var networkInterface in NetworkInterface.GetAllNetworkInterfaces())
        {
            if (networkInterface.OperationalStatus != OperationalStatus.Up)
            {
                continue;
            }

            foreach (var unicastAddress in networkInterface.GetIPProperties().UnicastAddresses)
            {
                var address = unicastAddress.Address;

                if (address.AddressFamily is not (AddressFamily.InterNetwork or AddressFamily.InterNetworkV6))
                {
                    continue;
                }

                if (IPAddress.Any.Equals(address) || IPAddress.IPv6Any.Equals(address) || IPAddress.IsLoopback(address))
                {
                    continue;
                }

                yield return address;
            }
        }
    }
}
