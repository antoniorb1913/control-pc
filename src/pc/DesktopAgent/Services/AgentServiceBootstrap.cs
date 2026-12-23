using ControlPc.Core;

namespace ControlPc.DesktopAgent.Services;

internal interface IAgentServiceControl
{
    void EnsureRunning(string serviceName, TimeSpan timeout);
}

internal sealed record AgentServiceStartupFailure(string ServiceName, string Message);

internal sealed class AgentServiceBootstrap
{
    private static readonly string[] DefaultServiceNames =
    [
        ProductInfo.ServiceName,
        ProductInfo.CleanupHelperServiceName,
    ];

    private static readonly TimeSpan ServiceStartTimeout = TimeSpan.FromSeconds(10);

    private readonly IAgentServiceControl _serviceControl;

    public AgentServiceBootstrap(IAgentServiceControl serviceControl)
    {
        ArgumentNullException.ThrowIfNull(serviceControl);
        _serviceControl = serviceControl;
    }

    public IReadOnlyList<AgentServiceStartupFailure> EnsureServicesRunning()
    {
        List<AgentServiceStartupFailure> failures = [];

        foreach (var serviceName in DefaultServiceNames)
        {
            try
            {
                _serviceControl.EnsureRunning(serviceName, ServiceStartTimeout);
            }
            catch (Exception exception)
            {
                failures.Add(new AgentServiceStartupFailure(serviceName, exception.Message));
            }
        }

        return failures;
    }
}
