namespace ControlPc.DesktopAgent.Pairing;

internal sealed record PairingStartResult(
    PairingQrPayload Payload,
    string QrPayloadJson,
    DateTimeOffset ExpiresAtUtc);
