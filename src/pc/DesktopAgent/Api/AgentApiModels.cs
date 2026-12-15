namespace ControlPc.DesktopAgent.Api;

internal sealed record AgentApiError(string Error, string Message);

internal sealed record AgentHealthResponse(string Status, string ApiVersion);

internal sealed record AgentMeResponse(
    string DeviceId,
    string DeviceName,
    IReadOnlyList<string> Permissions);

internal sealed record AgentPairingResponse(
    string DeviceId,
    string Token,
    IReadOnlyList<string> Permissions);
