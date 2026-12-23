using ControlPc.Core;
using ControlPc.DesktopAgent.Services;

namespace ControlPc.DesktopAgent.Tests;

public sealed class AgentServiceBootstrapTests
{
    [Fact]
    public void EnsureServicesRunningStartsSensorAndCleanupServices()
    {
        var control = new RecordingServiceControl();
        var bootstrap = new AgentServiceBootstrap(control);

        var failures = bootstrap.EnsureServicesRunning();

        Assert.Empty(failures);
        Assert.Equal(
            new[] { ProductInfo.ServiceName, ProductInfo.CleanupHelperServiceName },
            control.RequestedServices);
    }

    [Fact]
    public void EnsureServicesRunningContinuesWhenAServiceFails()
    {
        var control = new RecordingServiceControl
        {
            FailureServiceName = ProductInfo.ServiceName,
            FailureMessage = "Acceso denegado.",
        };
        var bootstrap = new AgentServiceBootstrap(control);

        var failures = bootstrap.EnsureServicesRunning();

        var failure = Assert.Single(failures);
        Assert.Equal(ProductInfo.ServiceName, failure.ServiceName);
        Assert.Equal("Acceso denegado.", failure.Message);
        Assert.Equal(
            new[] { ProductInfo.ServiceName, ProductInfo.CleanupHelperServiceName },
            control.RequestedServices);
    }

    private sealed class RecordingServiceControl : IAgentServiceControl
    {
        public string? FailureServiceName { get; init; }

        public string FailureMessage { get; init; } = string.Empty;

        public List<string> RequestedServices { get; } = [];

        public void EnsureRunning(string serviceName, TimeSpan timeout)
        {
            RequestedServices.Add(serviceName);

            if (serviceName == FailureServiceName)
            {
                throw new InvalidOperationException(FailureMessage);
            }
        }
    }
}
