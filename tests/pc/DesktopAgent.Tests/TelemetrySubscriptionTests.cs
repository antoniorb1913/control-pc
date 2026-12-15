using ControlPc.DesktopAgent.Telemetry;
using ControlPc.Protocol.V1;

namespace ControlPc.DesktopAgent.Tests;

public sealed class TelemetrySubscriptionTests
{
    [Fact]
    public void AllSensorsClearsSelectionLists()
    {
        var request = new Subscription
        {
            AllSensors = true,
            IncludeVolumes = false
        };
        request.HardwareGroups.Add("cpu");
        request.SensorIds.Add(TelemetrySamples.CpuTemperatureId);

        Assert.True(TelemetrySubscription.TryCreate(request, out var subscription, out var error));
        Assert.Null(error);
        Assert.True(subscription.AllSensors);
        Assert.Empty(subscription.HardwareGroups);
        Assert.Empty(subscription.SensorIds);
        Assert.False(subscription.IncludeVolumes);
    }

    [Fact]
    public void RejectsTooManyHardwareGroups()
    {
        var request = new Subscription();

        for (var index = 0; index < 33; index++)
        {
            request.HardwareGroups.Add($"group-{index}");
        }

        Assert.False(TelemetrySubscription.TryCreate(request, out _, out var error));
        Assert.NotNull(error);
        Assert.Contains("32", error, StringComparison.Ordinal);
    }

    [Fact]
    public void RejectsTooLongSensorId()
    {
        var request = new Subscription();
        request.SensorIds.Add(new string('a', 129));

        Assert.False(TelemetrySubscription.TryCreate(request, out _, out var error));
        Assert.NotNull(error);
        Assert.Contains("128", error, StringComparison.Ordinal);
    }

    [Fact]
    public void NormalizesAndDeduplicatesSelection()
    {
        var request = new Subscription
        {
            IncludeVolumes = true
        };
        request.HardwareGroups.Add(" CPU ");
        request.HardwareGroups.Add("cpu");
        request.HardwareGroups.Add("gpu");
        request.SensorIds.Add(" sensor-b ");
        request.SensorIds.Add("sensor-a");
        request.SensorIds.Add("sensor-a");

        Assert.True(TelemetrySubscription.TryCreate(request, out var subscription, out var error));
        Assert.Null(error);
        Assert.Equal(["CPU", "gpu"], subscription.HardwareGroups);
        Assert.Equal(["sensor-a", "sensor-b"], subscription.SensorIds);
        Assert.True(subscription.IncludeVolumes);
    }
}
