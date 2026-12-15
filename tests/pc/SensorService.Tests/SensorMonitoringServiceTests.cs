using ControlPc.SensorService.Sensors;
using Microsoft.Extensions.Logging.Abstractions;

namespace ControlPc.SensorService.Tests;

public sealed class SensorMonitoringServiceTests
{
    [Fact]
    public async Task StartPerformsTheFirstSampleAndStopCompletes()
    {
        var descriptor = TestSensors.Descriptor();
        var source = new FakeSensorSource().Enqueue(TestSensors.Ok(descriptor, 42.5f));
        var runtime = new SensorRuntime(
            source,
            new SensorServiceOptions(),
            NullLogger<SensorRuntime>.Instance);
        var service = new SensorMonitoringService(
            runtime,
            new SensorServiceOptions { SampleIntervalMilliseconds = 60000 },
            NullLogger<SensorMonitoringService>.Instance);

        try
        {
            await service.StartAsync(CancellationToken.None);

            Assert.True(runtime.GetStatus().IsInitialized);
            Assert.Equal(1, runtime.GetStatus().SensorCount);
            Assert.Equal(1, source.ReadCount);

            await service.StopAsync(CancellationToken.None).WaitAsync(TimeSpan.FromSeconds(10));
        }
        finally
        {
            service.Dispose();
        }
    }
}
