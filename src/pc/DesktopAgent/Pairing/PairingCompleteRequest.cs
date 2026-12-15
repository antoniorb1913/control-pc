namespace ControlPc.DesktopAgent.Pairing;

internal sealed record PairingCompleteRequest(
    string? PairingId,
    string? PairingCode,
    string? DeviceName);
