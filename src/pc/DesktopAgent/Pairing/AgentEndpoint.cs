using System.Net;

namespace ControlPc.DesktopAgent.Pairing;

internal sealed record AgentEndpoint(
    IPAddress Address,
    int Port,
    string CertificateFingerprintSha256);
