using ControlPc.Core.Sensors;
using ControlPc.SensorService.Sensors;
using Microsoft.Extensions.Logging.Abstractions;

namespace ControlPc.SensorService.Tests;

public sealed class SensorRuntimeTests
{
    private static readonly SensorServiceOptions DefaultOptions = new();

    [Fact]
    public async Task PublishesValuesAndStatus()
    {
        var descriptor = TestSensors.Descriptor();
        var source = new FakeSensorSource().Enqueue(TestSensors.Ok(descriptor, 42.5f));
        var runtime = new SensorRuntime(source, DefaultOptions, NullLogger<SensorRuntime>.Instance);

        Assert.False(runtime.GetStatus().IsInitialized);

        await runtime.RefreshAsync(CancellationToken.None);

        var catalog = runtime.GetCatalog();
        var snapshot = runtime.GetSnapshot();
        var status = runtime.GetStatus();

        Assert.Equal(descriptor, Assert.Single(catalog.Sensors));
        var reading = Assert.Single(snapshot.Readings);
        Assert.Equal(descriptor.Id, reading.Id);
        Assert.Equal(SensorState.Ok, reading.State);
        Assert.Equal(42.5f, reading.Value);
        Assert.NotNull(reading.ObservedAtUtc);
        Assert.NotNull(snapshot.LastSuccessAtUtc);
        Assert.True(status.IsInitialized);
        Assert.Equal(1, status.SensorCount);
        Assert.Equal(1000, status.SampleIntervalMilliseconds);
        Assert.Equal("Fake source", status.SourceName);
        Assert.True(status.IsAdministrator);
        Assert.True(status.IsPawnIoInstalled);
        Assert.Equal("2.2.0.0", status.PawnIoVersion);
        Assert.Null(status.LastError);
        Assert.NotNull(status.LastAttemptAtUtc);
        Assert.NotNull(status.LastSuccessAtUtc);
    }

    [Fact]
    public async Task UnavailableAfterAValueBecomesObsoleteAndKeepsTheLastReading()
    {
        var descriptor = TestSensors.Descriptor();
        var source = new FakeSensorSource()
            .Enqueue(TestSensors.Ok(descriptor, 10))
            .Enqueue(TestSensors.Unavailable(descriptor));
        var runtime = new SensorRuntime(source, DefaultOptions, NullLogger<SensorRuntime>.Instance);

        await runtime.RefreshAsync(CancellationToken.None);
        var first = Assert.Single(runtime.GetSnapshot().Readings);

        await runtime.RefreshAsync(CancellationToken.None);
        var second = Assert.Single(runtime.GetSnapshot().Readings);

        Assert.Equal(SensorState.Obsoleto, second.State);
        Assert.Equal(10, second.Value);
        Assert.Equal(first.ObservedAtUtc, second.ObservedAtUtc);
    }

    [Fact]
    public async Task UnavailableWithoutAValueIsNoDisponible()
    {
        var descriptor = TestSensors.Descriptor();
        var source = new FakeSensorSource().Enqueue(TestSensors.Unavailable(descriptor));
        var runtime = new SensorRuntime(source, DefaultOptions, NullLogger<SensorRuntime>.Instance);

        await runtime.RefreshAsync(CancellationToken.None);

        var reading = Assert.Single(runtime.GetSnapshot().Readings);
        Assert.Equal(SensorState.NoDisponible, reading.State);
        Assert.Null(reading.Value);
        Assert.Null(reading.ObservedAtUtc);
    }

    [Fact]
    public async Task ErrorObservationKeepsThePreviousValue()
    {
        var descriptor = TestSensors.Descriptor();
        var source = new FakeSensorSource()
            .Enqueue(TestSensors.Ok(descriptor, 10))
            .Enqueue(TestSensors.Error(descriptor));
        var runtime = new SensorRuntime(source, DefaultOptions, NullLogger<SensorRuntime>.Instance);

        await runtime.RefreshAsync(CancellationToken.None);
        var first = Assert.Single(runtime.GetSnapshot().Readings);
        await runtime.RefreshAsync(CancellationToken.None);
        var second = Assert.Single(runtime.GetSnapshot().Readings);

        Assert.Equal(SensorState.Error, second.State);
        Assert.Equal(10, second.Value);
        Assert.Equal(first.ObservedAtUtc, second.ObservedAtUtc);
    }

    [Fact]
    public async Task SourceExceptionMarksSensorsAsErrorAndRecoversOnTheNextRead()
    {
        var descriptor = TestSensors.Descriptor();
        var source = new FakeSensorSource()
            .Enqueue(TestSensors.Ok(descriptor, 10))
            .EnqueueException(new InvalidOperationException("boom"))
            .Enqueue(TestSensors.Ok(descriptor, 20));
        var runtime = new SensorRuntime(source, DefaultOptions, NullLogger<SensorRuntime>.Instance);

        await runtime.RefreshAsync(CancellationToken.None);
        var first = Assert.Single(runtime.GetSnapshot().Readings);
        var firstStatus = runtime.GetStatus();

        await runtime.RefreshAsync(CancellationToken.None);
        var failed = Assert.Single(runtime.GetSnapshot().Readings);
        var failedStatus = runtime.GetStatus();

        Assert.Equal(SensorState.Error, failed.State);
        Assert.Equal(10, failed.Value);
        Assert.Equal(first.ObservedAtUtc, failed.ObservedAtUtc);
        Assert.NotNull(failedStatus.LastError);
        Assert.Contains("boom", failedStatus.LastError);
        Assert.True(failedStatus.IsInitialized);
        Assert.Equal(firstStatus.LastSuccessAtUtc, failedStatus.LastSuccessAtUtc);

        await runtime.RefreshAsync(CancellationToken.None);
        var recovered = Assert.Single(runtime.GetSnapshot().Readings);
        var recoveredStatus = runtime.GetStatus();

        Assert.Equal(SensorState.Ok, recovered.State);
        Assert.Equal(20, recovered.Value);
        Assert.Null(recoveredStatus.LastError);
        Assert.Equal(3, source.ReadCount);
    }

    [Fact]
    public async Task CatalogReflectsOnlyTheCurrentObservations()
    {
        var first = TestSensors.Descriptor("s_first");
        var second = TestSensors.Descriptor("s_second");
        var source = new FakeSensorSource()
            .Enqueue(TestSensors.Ok(first, 1), TestSensors.Ok(second, 2))
            .Enqueue(TestSensors.Ok(second, 3));
        var runtime = new SensorRuntime(source, DefaultOptions, NullLogger<SensorRuntime>.Instance);

        await runtime.RefreshAsync(CancellationToken.None);
        Assert.Equal(2, runtime.GetCatalog().Sensors.Count);

        await runtime.RefreshAsync(CancellationToken.None);
        Assert.Equal(second, Assert.Single(runtime.GetCatalog().Sensors));
        Assert.Equal(3, Assert.Single(runtime.GetSnapshot().Readings).Value);
    }

    [Fact]
    public async Task NonFiniteValuesAreNormalizedToUnavailable()
    {
        var descriptor = TestSensors.Descriptor();
        var source = new FakeSensorSource()
            .Enqueue(TestSensors.Ok(descriptor, float.NaN))
            .Enqueue(TestSensors.Ok(descriptor, 5))
            .Enqueue(TestSensors.Ok(descriptor, float.PositiveInfinity));
        var runtime = new SensorRuntime(source, DefaultOptions, NullLogger<SensorRuntime>.Instance);

        await runtime.RefreshAsync(CancellationToken.None);
        Assert.Equal(SensorState.NoDisponible, Assert.Single(runtime.GetSnapshot().Readings).State);

        await runtime.RefreshAsync(CancellationToken.None);
        Assert.Equal(5, Assert.Single(runtime.GetSnapshot().Readings).Value);

        await runtime.RefreshAsync(CancellationToken.None);
        var obsolete = Assert.Single(runtime.GetSnapshot().Readings);
        Assert.Equal(SensorState.Obsoleto, obsolete.State);
        Assert.Equal(5, obsolete.Value);
    }
}
