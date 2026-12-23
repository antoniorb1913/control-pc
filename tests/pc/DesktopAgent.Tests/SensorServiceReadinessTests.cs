using ControlPc.Core.Sensors;
using ControlPc.DesktopAgent.Ui.Services;

namespace ControlPc.DesktopAgent.Tests;

public sealed class SensorServiceReadinessTests
{
    [Fact]
    public async Task WaitUntilAvailableAsyncReturnsTrueWhenServiceIsAvailable()
    {
        var service = new FakeSensorStatusService(Available());
        var readiness = new SensorServiceReadiness(service);

        Assert.True(await readiness.WaitUntilAvailableAsync(TimeSpan.FromSeconds(1)));
        Assert.Equal(1, service.CallCount);
    }

    [Fact]
    public async Task WaitUntilAvailableAsyncRetriesUntilServiceBecomesAvailable()
    {
        var service = new FakeSensorStatusService(
            Unavailable(),
            Unavailable(),
            Available());
        var readiness = new SensorServiceReadiness(service);

        Assert.True(await readiness.WaitUntilAvailableAsync(TimeSpan.FromSeconds(2)));
        Assert.Equal(3, service.CallCount);
    }

    [Fact]
    public async Task WaitUntilAvailableAsyncReturnsFalseWhenTimeoutIsReached()
    {
        var service = new FakeSensorStatusService(Unavailable());
        var readiness = new SensorServiceReadiness(service);

        Assert.False(await readiness.WaitUntilAvailableAsync(TimeSpan.FromMilliseconds(100)));
        Assert.True(service.CallCount >= 1);
    }

    private static SensorStatusResult Available()
    {
        return new SensorStatusResult(
            new SensorServiceStatus(
                "ControlPcSensorService",
                "LibreHardwareMonitor",
                true,
                true,
                "2.2.0.0",
                1000,
                true,
                221,
                null,
                null,
                null),
            null);
    }

    private static SensorStatusResult Unavailable()
    {
        return new SensorStatusResult(null, "El servicio de sensores no respondió a tiempo.");
    }

    private sealed class FakeSensorStatusService : ISensorStatusService
    {
        private readonly Queue<SensorStatusResult> _results;

        public FakeSensorStatusService(params SensorStatusResult[] results)
        {
            _results = new Queue<SensorStatusResult>(results);
        }

        public int CallCount { get; private set; }

        public Task<SensorStatusResult> GetStatusAsync(CancellationToken cancellationToken)
        {
            CallCount++;
            var result = _results.Count > 0 ? _results.Dequeue() : Unavailable();
            return Task.FromResult(result);
        }
    }
}
