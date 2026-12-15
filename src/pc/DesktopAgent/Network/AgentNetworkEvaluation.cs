using System.Net;

namespace ControlPc.DesktopAgent.Network;

internal sealed record AgentNetworkEvaluation(
    bool CanExposeApi,
    IPAddress? Address,
    string? InterfaceId,
    int InterfaceIndex,
    string? InterfaceName,
    AgentNetworkCategory Category,
    bool FirewallEnabled,
    string Message);
