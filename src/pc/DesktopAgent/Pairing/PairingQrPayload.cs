using System.Text.Json.Serialization;

namespace ControlPc.DesktopAgent.Pairing;

internal sealed record PairingQrPayload(
    [property: JsonPropertyName("v")] string Version,
    [property: JsonPropertyName("api")] string ApiVersion,
    [property: JsonPropertyName("host")] string Host,
    [property: JsonPropertyName("port")] int Port,
    [property: JsonPropertyName("fingerprint")] string CertificateFingerprintSha256,
    [property: JsonPropertyName("pairingId")] string PairingId,
    [property: JsonPropertyName("code")] string PairingCode,
    [property: JsonPropertyName("name")] string Name);
