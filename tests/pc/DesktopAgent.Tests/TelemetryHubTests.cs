using ControlPc.DesktopAgent.Telemetry;
using ControlPc.Protocol.V1;

namespace ControlPc.DesktopAgent.Tests;

public sealed class TelemetryHubTests
{
    [Fact]
    public async Task ConnectSendsHelloStartingSnapshotThenSnapshotWithSensorsAndVolumes()
    {
        var source = new FakeTelemetrySource();
        source.SetSample(TelemetrySamples.Standard());
        var volumes = new FakeLogicalVolumeSource();
        volumes.SetVolumes(TelemetrySamples.Volume());
        await using var hub = CreateHub(source, volumes);
        using var session = hub.ConnectClient("test-device");

        var helloMessage = await ReadNextAsync(session);
        Assert.Equal(ServerMessage.PayloadOneofCase.Hello, helloMessage.PayloadCase);
        var hello = helloMessage.Hello;
        Assert.Equal("1", hello.ProtocolVersion);
        Assert.Equal("v1", hello.ApiVersion);
        Assert.Equal("Control PC", hello.ServerName);
        Assert.Equal(100, hello.SampleIntervalMs);

        var initialMessage = await ReadNextAsync(session);
        Assert.Equal(ServerMessage.PayloadOneofCase.Snapshot, initialMessage.PayloadCase);
        var initial = initialMessage.Snapshot;
        Assert.Equal(0UL, initial.Sequence);
        Assert.Equal(TelemetryAvailability.Starting, initial.Status.Availability);
        Assert.NotEmpty(initial.Status.Message);
        Assert.Empty(initial.Sensors);
        Assert.Empty(initial.Readings);
        Assert.Empty(initial.Volumes);

        var ready = await ReadAvailableSnapshotAsync(session);
        Assert.Equal(1UL, ready.Sequence);
        Assert.Equal(TelemetryAvailability.Available, ready.Status.Availability);
        Assert.True(ready.Status.VolumesAvailable);
        Assert.NotNull(ready.Status.LastSuccessAt);
        Assert.Equal(3, ready.Sensors.Count);

        var cpuDescriptor = ready.Sensors.Single(descriptor =>
            descriptor.Id == TelemetrySamples.CpuTemperatureId);
        Assert.Equal("°C", cpuDescriptor.Unit);
        Assert.Equal("cpu", cpuDescriptor.HardwareGroup);

        var loadDescriptor = ready.Sensors.Single(descriptor =>
            descriptor.Id == TelemetrySamples.CpuLoadId);
        Assert.Equal("%", loadDescriptor.Unit);

        var cpuReading = ready.Readings.Single(reading =>
            reading.Id == TelemetrySamples.CpuTemperatureId);
        Assert.True(cpuReading.HasValue);
        Assert.Equal(55d, cpuReading.Value, 3);
        Assert.Equal(SensorState.Ok, cpuReading.State);

        var volume = Assert.Single(ready.Volumes);
        Assert.Equal("volume:C:", volume.Id);
        Assert.Equal("C:", volume.DriveLetter);
        Assert.Equal(400UL, volume.UsedBytes);
        Assert.Equal(600UL, volume.FreeBytes);
        Assert.Equal(1000UL, volume.TotalBytes);
        Assert.Equal(40d, volume.UsedPercent, 3);
        Assert.Equal(TelemetrySamples.SsdTemperatureId, volume.TemperatureSensorId);
        Assert.Equal(TelemetrySamples.DiskModel, volume.DiskModel);
    }

    [Fact]
    public async Task DeltasContainOnlyChangesAndAreSentForEverySuccessfulSample()
    {
        var source = new FakeTelemetrySource();
        source.SetSample(TelemetrySamples.Standard());
        var volumes = new FakeLogicalVolumeSource();
        volumes.SetVolumes(TelemetrySamples.Volume());
        await using var hub = CreateHub(source, volumes);
        using var session = hub.ConnectClient("test-device");
        var ready = await ConnectAndReadReadyAsync(session);

        source.SetSample(TelemetrySamples.Standard(cpuTemperature: 61));

        var deltaMessage = await ReadUntilAsync(
            session,
            message => message.PayloadCase == ServerMessage.PayloadOneofCase.Delta
                && message.Delta.Readings.Any(reading =>
                    reading.Id == TelemetrySamples.CpuTemperatureId));
        var delta = deltaMessage.Delta;
        var reading = Assert.Single(delta.Readings);
        Assert.Equal(TelemetrySamples.CpuTemperatureId, reading.Id);
        Assert.Equal(61d, reading.Value, 3);
        Assert.Empty(delta.UpdatedSensors);
        Assert.Empty(delta.RemovedSensorIds);
        Assert.Empty(delta.ChangedVolumes);
        Assert.Empty(delta.RemovedVolumeIds);
        Assert.True(delta.Sequence > ready.Sequence);

        volumes.SetVolumes(TelemetrySamples.Volume(usedBytes: 500, freeBytes: 500));

        var volumeDeltaMessage = await ReadUntilAsync(
            session,
            message => message.PayloadCase == ServerMessage.PayloadOneofCase.Delta
                && message.Delta.ChangedVolumes.Count > 0);
        var volumeDelta = volumeDeltaMessage.Delta;
        var changedVolume = Assert.Single(volumeDelta.ChangedVolumes);
        Assert.Equal("volume:C:", changedVolume.Id);
        Assert.Equal(500UL, changedVolume.UsedBytes);
        Assert.Equal(50d, changedVolume.UsedPercent, 3);
        Assert.Empty(volumeDelta.Readings);

        var emptyDeltaMessage = await ReadUntilAsync(
            session,
            message => message.PayloadCase == ServerMessage.PayloadOneofCase.Delta
                && message.Delta.Readings.Count == 0
                && message.Delta.UpdatedSensors.Count == 0
                && message.Delta.RemovedSensorIds.Count == 0
                && message.Delta.ChangedVolumes.Count == 0
                && message.Delta.RemovedVolumeIds.Count == 0);
        var emptyDelta = emptyDeltaMessage.Delta;
        Assert.True(emptyDelta.Sequence > volumeDelta.Sequence);
        Assert.Equal(TelemetryAvailability.Available, emptyDelta.Status.Availability);
    }

    [Fact]
    public async Task SubscriptionFiltersReadingsAndVolumes()
    {
        var source = new FakeTelemetrySource();
        source.SetSample(TelemetrySamples.Standard());
        var volumes = new FakeLogicalVolumeSource();
        volumes.SetVolumes(TelemetrySamples.Volume());
        await using var hub = CreateHub(source, volumes);
        using var session = hub.ConnectClient("test-device");
        _ = await ConnectAndReadReadyAsync(session);

        var snapshot = await SubscribeToCpuAsync(session, includeVolumes: false);
        Assert.Equal(3, snapshot.Sensors.Count);
        Assert.Equal(
            [TelemetrySamples.CpuTemperatureId, TelemetrySamples.CpuLoadId],
            snapshot.Readings.Select(reading => reading.Id).ToArray());
        Assert.Empty(snapshot.Volumes);

        source.SetSample(TelemetrySamples.Standard(cpuTemperature: 70, ssdTemperature: 50));
        volumes.SetVolumes(TelemetrySamples.Volume(usedBytes: 500, freeBytes: 500));

        using var timeout = new CancellationTokenSource(TimeSpan.FromSeconds(5));
        var found = false;

        while (!found)
        {
            var message = await session.Outgoing.ReadAsync(timeout.Token);

            if (message.PayloadCase != ServerMessage.PayloadOneofCase.Delta)
            {
                continue;
            }

            var delta = message.Delta;
            Assert.Empty(delta.ChangedVolumes);
            Assert.Empty(delta.RemovedVolumeIds);
            Assert.DoesNotContain(
                delta.Readings,
                reading => reading.Id == TelemetrySamples.SsdTemperatureId);
            found = delta.Readings.Any(reading =>
                reading.Id == TelemetrySamples.CpuTemperatureId && Math.Abs(reading.Value - 70) < 0.01);
        }

        Assert.True(found);
    }

    [Fact]
    public async Task CatalogAdditionsAndRemovalsAreReportedWithFilteredReadings()
    {
        var source = new FakeTelemetrySource();
        source.SetSample(TelemetrySamples.Standard());
        var volumes = new FakeLogicalVolumeSource();
        volumes.SetVolumes(TelemetrySamples.Volume());
        await using var hub = CreateHub(source, volumes);
        using var session = hub.ConnectClient("test-device");
        _ = await ConnectAndReadReadyAsync(session);
        _ = await SubscribeToCpuAsync(session, includeVolumes: false);

        var expandedCatalog = TelemetryTestData.Catalog(
            TelemetrySamples.CpuTemperature,
            TelemetrySamples.CpuLoad,
            TelemetrySamples.SsdTemperature,
            TelemetrySamples.GpuTemperature,
            TelemetrySamples.CpuFan);
        source.SetSample(TelemetryTestData.Sample(
            expandedCatalog,
            TelemetryTestData.Reading(TelemetrySamples.CpuTemperatureId, 55),
            TelemetryTestData.Reading(TelemetrySamples.CpuLoadId, 20),
            TelemetryTestData.Reading(TelemetrySamples.SsdTemperatureId, 42),
            TelemetryTestData.Reading(TelemetrySamples.GpuTemperatureId, 30),
            TelemetryTestData.Reading(TelemetrySamples.CpuFanId, 800)));

        var addedMessage = await ReadUntilAsync(
            session,
            message => message.PayloadCase == ServerMessage.PayloadOneofCase.Delta
                && message.Delta.UpdatedSensors.Any(descriptor =>
                    descriptor.Id == TelemetrySamples.GpuTemperatureId));
        var addedDelta = addedMessage.Delta;
        Assert.Contains(
            addedDelta.UpdatedSensors,
            descriptor => descriptor.Id == TelemetrySamples.CpuFanId);
        var newReading = Assert.Single(addedDelta.Readings);
        Assert.Equal(TelemetrySamples.CpuFanId, newReading.Id);
        Assert.DoesNotContain(
            addedDelta.Readings,
            reading => reading.Id == TelemetrySamples.GpuTemperatureId);

        source.SetSample(TelemetrySamples.Standard());

        var removedMessage = await ReadUntilAsync(
            session,
            message => message.PayloadCase == ServerMessage.PayloadOneofCase.Delta
                && message.Delta.RemovedSensorIds.Count > 0);
        var removedDelta = removedMessage.Delta;
        Assert.Equal(
            [TelemetrySamples.CpuFanId, TelemetrySamples.GpuTemperatureId],
            removedDelta.RemovedSensorIds.OrderBy(id => id, StringComparer.Ordinal).ToArray());
    }

    [Fact]
    public async Task SensorServiceFailureKeepsLastDataAndRecoverySendsSnapshot()
    {
        var source = new FakeTelemetrySource();
        source.SetSample(TelemetrySamples.Standard());
        var volumes = new FakeLogicalVolumeSource();
        volumes.SetVolumes(TelemetrySamples.Volume());
        await using var hub = CreateHub(source, volumes);
        using var session = hub.ConnectClient("test-device");
        var ready = await ConnectAndReadReadyAsync(session);

        source.SetUnavailable();

        var statusMessage = await ReadUntilAsync(
            session,
            message => message.PayloadCase == ServerMessage.PayloadOneofCase.Status);
        Assert.Equal(TelemetryAvailability.Unavailable, statusMessage.Status.Availability);
        Assert.Contains("servicio de sensores", statusMessage.Status.Message, StringComparison.OrdinalIgnoreCase);

        source.SetSample(TelemetrySamples.Standard(cpuTemperature: 66));

        var recovered = await ReadAvailableSnapshotAsync(session);
        Assert.True(recovered.Sequence > ready.Sequence);
        Assert.Contains(
            recovered.Readings,
            reading => reading.Id == TelemetrySamples.CpuTemperatureId
                && Math.Abs(reading.Value - 66) < 0.01);
        Assert.Equal(TelemetrySamples.SsdTemperatureId, Assert.Single(recovered.Volumes).TemperatureSensorId);
    }

    [Fact]
    public async Task VolumeFailureDoesNotStopSensorsAndReportsVolumesUnavailable()
    {
        var source = new FakeTelemetrySource();
        source.SetSample(TelemetrySamples.Standard());
        var volumes = new FakeLogicalVolumeSource();
        volumes.SetVolumes(TelemetrySamples.Volume());
        await using var hub = CreateHub(source, volumes);
        using var session = hub.ConnectClient("test-device");
        _ = await ConnectAndReadReadyAsync(session);

        volumes.SetUnavailable();

        var unavailableMessage = await ReadUntilAsync(
            session,
            message => message.PayloadCase == ServerMessage.PayloadOneofCase.Delta
                && !message.Delta.Status.VolumesAvailable);
        Assert.Equal(TelemetryAvailability.Available, unavailableMessage.Delta.Status.Availability);
        Assert.Contains(
            "unidades lógicas",
            unavailableMessage.Delta.Status.VolumesMessage,
            StringComparison.OrdinalIgnoreCase);

        volumes.SetVolumes(TelemetrySamples.Volume(usedBytes: 500, freeBytes: 500));

        var recoveredMessage = await ReadUntilAsync(
            session,
            message => message.PayloadCase == ServerMessage.PayloadOneofCase.Delta
                && message.Delta.Status.VolumesAvailable
                && message.Delta.ChangedVolumes.Count > 0);
        var recoveredVolume = Assert.Single(recoveredMessage.Delta.ChangedVolumes);
        Assert.Equal(500UL, recoveredVolume.UsedBytes);
    }

    [Fact]
    public async Task RequestSnapshotReturnsCurrentState()
    {
        var source = new FakeTelemetrySource();
        source.SetSample(TelemetrySamples.Standard());
        var volumes = new FakeLogicalVolumeSource();
        volumes.SetVolumes(TelemetrySamples.Volume());
        await using var hub = CreateHub(source, volumes);
        using var session = hub.ConnectClient("test-device");
        var ready = await ConnectAndReadReadyAsync(session);

        session.RequestSnapshot();

        var snapshot = await ReadAvailableSnapshotAsync(session);
        Assert.True(snapshot.Sequence >= ready.Sequence);
        Assert.Equal(3, snapshot.Readings.Count);
        Assert.Single(snapshot.Volumes);
    }

    [Fact]
    public async Task DisconnectDeviceCancelsOnlyThatDeviceSessions()
    {
        var source = new FakeTelemetrySource();
        var volumes = new FakeLogicalVolumeSource();
        await using var hub = CreateHub(source, volumes);
        using var first = hub.ConnectClient("device-a");
        using var second = hub.ConnectClient("device-b");

        hub.DisconnectDevice("device-a");

        Assert.True(first.CancellationToken.IsCancellationRequested);
        Assert.False(second.CancellationToken.IsCancellationRequested);
    }

    [Fact]
    public async Task StartSamplingRecordsSamplesWithoutConnectedClients()
    {
        var source = new FakeTelemetrySource();
        source.SetSample(TelemetrySamples.Standard());
        var volumes = new FakeLogicalVolumeSource();
        volumes.SetVolumes(TelemetrySamples.Volume());
        var recorder = new RecordingSampleRecorder();
        await using var hub = CreateHub(source, volumes, recorder);

        hub.StartSampling();

        using var timeout = new CancellationTokenSource(TimeSpan.FromSeconds(5));
        var sample = await recorder.FirstSample.Task.WaitAsync(timeout.Token);

        Assert.Contains(sample.Readings, reading => reading.Id == TelemetrySamples.CpuTemperatureId);
        Assert.Single(sample.Volumes);
    }

    private static TelemetryHub CreateHub(
        FakeTelemetrySource source,
        FakeLogicalVolumeSource volumes,
        ITelemetrySampleRecorder? recorder = null)
    {
        return new TelemetryHub(
            source,
            volumes,
            sampleInterval: TimeSpan.FromMilliseconds(100),
            sampleRecorder: recorder);
    }

    private sealed class RecordingSampleRecorder : ITelemetrySampleRecorder
    {
        public TaskCompletionSource<TelemetrySample> FirstSample { get; } =
            new(TaskCreationOptions.RunContinuationsAsynchronously);

        public ValueTask RecordAsync(TelemetrySample sample, CancellationToken cancellationToken)
        {
            FirstSample.TrySetResult(sample);
            return ValueTask.CompletedTask;
        }
    }

    private static async Task<Snapshot> ConnectAndReadReadyAsync(TelemetrySession session)
    {
        _ = await ReadNextAsync(session);
        _ = await ReadNextAsync(session);
        return await ReadAvailableSnapshotAsync(session);
    }

    private static async Task<Snapshot> ReadAvailableSnapshotAsync(TelemetrySession session)
    {
        var message = await ReadUntilAsync(
            session,
            candidate => candidate.PayloadCase == ServerMessage.PayloadOneofCase.Snapshot
                && candidate.Snapshot.Status.Availability == TelemetryAvailability.Available);
        return message.Snapshot;
    }

    private static async Task<Snapshot> SubscribeToCpuAsync(
        TelemetrySession session,
        bool includeVolumes)
    {
        var request = new Subscription
        {
            AllSensors = false,
            IncludeVolumes = includeVolumes
        };
        request.HardwareGroups.Add("cpu");

        Assert.True(
            TelemetrySubscription.TryCreate(request, out var subscription, out var error),
            error);

        session.UpdateSubscription(subscription);

        var subscribedMessage = await ReadUntilAsync(
            session,
            message => message.PayloadCase == ServerMessage.PayloadOneofCase.Subscribed);
        var subscribed = subscribedMessage.Subscribed.Subscription;
        Assert.False(subscribed.AllSensors);
        Assert.Equal(["cpu"], subscribed.HardwareGroups);
        Assert.Empty(subscribed.SensorIds);
        Assert.Equal(includeVolumes, subscribed.IncludeVolumes);

        var snapshotMessage = await ReadNextAsync(session);
        Assert.Equal(ServerMessage.PayloadOneofCase.Snapshot, snapshotMessage.PayloadCase);
        return snapshotMessage.Snapshot;
    }

    private static async Task<ServerMessage> ReadNextAsync(TelemetrySession session)
    {
        using var timeout = new CancellationTokenSource(TimeSpan.FromSeconds(5));
        return await session.Outgoing.ReadAsync(timeout.Token);
    }

    private static async Task<ServerMessage> ReadUntilAsync(
        TelemetrySession session,
        Func<ServerMessage, bool> predicate)
    {
        using var timeout = new CancellationTokenSource(TimeSpan.FromSeconds(5));

        while (true)
        {
            var message = await session.Outgoing.ReadAsync(timeout.Token);

            if (predicate(message))
            {
                return message;
            }
        }
    }
}
