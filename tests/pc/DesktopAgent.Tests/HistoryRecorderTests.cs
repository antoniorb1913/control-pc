using System.IO;
using ControlPc.Core.Sensors;
using ControlPc.DesktopAgent.History;
using ControlPc.DesktopAgent.Storage;
using ControlPc.DesktopAgent.Telemetry;

namespace ControlPc.DesktopAgent.Tests;

public sealed class HistoryRecorderTests
{
    private static readonly DateTimeOffset BaseTime = new(2026, 12, 15, 12, 0, 0, TimeSpan.Zero);

    [Fact]
    public async Task AggregatesValidSensorReadingsByMinuteAndIgnoresUnavailableValues()
    {
        using var directory = new TemporaryDirectory();
        var storage = new AgentStorage(Path.Combine(directory.Path, "agent.db"));
        await storage.InitializeAsync(CancellationToken.None);
        var time = new FakeTimeProvider(BaseTime);
        await using var recorder = new HistoryRecorder(storage, timeProvider: time);
        await recorder.InitializeAsync(CancellationToken.None);

        await recorder.RecordAsync(
            Sample(
                BaseTime.AddSeconds(5),
                [Reading("cpu-temp", 40), Reading("cpu-temp", 99, SensorState.NoDisponible), Reading("cpu-load", 20)]),
            CancellationToken.None);
        await recorder.RecordAsync(
            Sample(BaseTime.AddSeconds(35), [Reading("cpu-temp", 50), Reading("cpu-load", null)]),
            CancellationToken.None);
        await recorder.RecordAsync(
            Sample(BaseTime.AddSeconds(65), [Reading("cpu-temp", 45)]),
            CancellationToken.None);
        await recorder.FlushAsync(CancellationToken.None);

        var temperature =
            await storage.ReadHistorySeriesAsync(
                "cpu-temp",
                BaseTime,
                BaseTime.AddMinutes(2),
                60,
                60,
                CancellationToken.None);
        var load =
            await storage.ReadHistorySeriesAsync(
                "cpu-load",
                BaseTime,
                BaseTime.AddMinutes(2),
                60,
                60,
                CancellationToken.None);

        Assert.Collection(
            temperature,
            point =>
            {
                Assert.Equal(BaseTime, point.StartUtc);
                Assert.Equal(2, point.SampleCount);
                Assert.Equal(40, point.Minimum, 6);
                Assert.Equal(50, point.Maximum, 6);
                Assert.Equal(45, point.Average, 6);
            },
            point =>
            {
                Assert.Equal(BaseTime.AddMinutes(1), point.StartUtc);
                Assert.Equal(1, point.SampleCount);
                Assert.Equal(45, point.Average, 6);
            });
        var loadPoint = Assert.Single(load);
        Assert.Equal(1, loadPoint.SampleCount);
        Assert.Equal(20, loadPoint.Average, 6);
    }

    [Fact]
    public async Task RecordsVolumeSeriesWithTheSyntheticMonitoringIds()
    {
        using var directory = new TemporaryDirectory();
        var storage = new AgentStorage(Path.Combine(directory.Path, "agent.db"));
        await storage.InitializeAsync(CancellationToken.None);
        await using var recorder = new HistoryRecorder(storage, timeProvider: new FakeTimeProvider(BaseTime));
        await recorder.InitializeAsync(CancellationToken.None);
        var gibibyte = 1024d * 1024d * 1024d;
        var volume =
            new LogicalVolumeReading(
                "volume:C:",
                "c:",
                "Windows",
                "NTFS",
                (ulong)(400 * gibibyte),
                (ulong)(600 * gibibyte),
                (ulong)(1000 * gibibyte),
                40,
                null,
                null);

        await recorder.RecordAsync(
            new TelemetrySample(BaseTime, [], [volume]),
            CancellationToken.None);
        await recorder.FlushAsync(CancellationToken.None);

        var used =
            await storage.ReadHistorySeriesAsync(
                "monitoring-volume:C:used",
                BaseTime,
                BaseTime.AddMinutes(1),
                60,
                60,
                CancellationToken.None);
        var free =
            await storage.ReadHistorySeriesAsync(
                "monitoring-volume:C:free",
                BaseTime,
                BaseTime.AddMinutes(1),
                60,
                60,
                CancellationToken.None);
        var total =
            await storage.ReadHistorySeriesAsync(
                "monitoring-volume:C:total",
                BaseTime,
                BaseTime.AddMinutes(1),
                60,
                60,
                CancellationToken.None);
        var usedPercent =
            await storage.ReadHistorySeriesAsync(
                "monitoring-volume:C:used_percent",
                BaseTime,
                BaseTime.AddMinutes(1),
                60,
                60,
                CancellationToken.None);
        var freePercent =
            await storage.ReadHistorySeriesAsync(
                "monitoring-volume:C:free_percent",
                BaseTime,
                BaseTime.AddMinutes(1),
                60,
                60,
                CancellationToken.None);

        Assert.Equal(400, Assert.Single(used).Average, 3);
        Assert.Equal(600, Assert.Single(free).Average, 3);
        Assert.Equal(1000, Assert.Single(total).Average, 3);
        Assert.Equal(40, Assert.Single(usedPercent).Average, 3);
        Assert.Equal(60, Assert.Single(freePercent).Average, 3);
    }

    [Fact]
    public async Task FlushingTheCurrentMinuteMergesAdditionalSamples()
    {
        using var directory = new TemporaryDirectory();
        var storage = new AgentStorage(Path.Combine(directory.Path, "agent.db"));
        await storage.InitializeAsync(CancellationToken.None);
        await using var recorder = new HistoryRecorder(storage, timeProvider: new FakeTimeProvider(BaseTime));
        await recorder.InitializeAsync(CancellationToken.None);

        await recorder.RecordAsync(
            Sample(BaseTime.AddSeconds(10), [Reading("cpu-temp", 10)]),
            CancellationToken.None);
        await recorder.FlushAsync(CancellationToken.None);
        await recorder.RecordAsync(
            Sample(BaseTime.AddSeconds(20), [Reading("cpu-temp", 20)]),
            CancellationToken.None);
        await recorder.FlushAsync(CancellationToken.None);

        var points =
            await storage.ReadHistorySeriesAsync(
                "cpu-temp",
                BaseTime,
                BaseTime.AddMinutes(1),
                60,
                60,
                CancellationToken.None);

        var point = Assert.Single(points);
        Assert.Equal(2, point.SampleCount);
        Assert.Equal(10, point.Minimum, 6);
        Assert.Equal(20, point.Maximum, 6);
        Assert.Equal(15, point.Average, 6);
    }

    [Fact]
    public async Task PrunesExpiredHistoryWhenInitialized()
    {
        using var directory = new TemporaryDirectory();
        var storage = new AgentStorage(Path.Combine(directory.Path, "agent.db"));
        await storage.InitializeAsync(CancellationToken.None);
        var oldStart = BaseTime.AddDays(-10);
        var recentStart = BaseTime.AddDays(-1);
        await storage.SaveHistoryBucketsAsync(
            [
                new HistoryBucket("cpu-temp", oldStart, 60, 1, 10, 10, 10),
                new HistoryBucket("cpu-temp", recentStart, 60, 1, 20, 20, 20),
            ],
            CancellationToken.None);
        await using var recorder = new HistoryRecorder(
            storage,
            new HistoryOptions { RetentionDays = 7 },
            new FakeTimeProvider(BaseTime));

        await recorder.InitializeAsync(CancellationToken.None);

        var oldPoints =
            await storage.ReadHistorySeriesAsync(
                "cpu-temp",
                oldStart,
                oldStart.AddMinutes(1),
                60,
                60,
                CancellationToken.None);
        var recentPoints =
            await storage.ReadHistorySeriesAsync(
                "cpu-temp",
                recentStart,
                recentStart.AddMinutes(1),
                60,
                60,
                CancellationToken.None);

        Assert.Empty(oldPoints);
        Assert.Equal(20, Assert.Single(recentPoints).Average, 6);
    }

    private static TelemetrySample Sample(
        DateTimeOffset atUtc,
        IReadOnlyList<SensorReading> readings)
    {
        return new TelemetrySample(atUtc, readings, []);
    }

    private static SensorReading Reading(
        string id,
        float? value,
        SensorState state = SensorState.Ok)
    {
        return TelemetryTestData.Reading(id, value, state);
    }
}
