using System.IO;
using ControlPc.Core.Sensors;
using ControlPc.DesktopAgent.Alerts;
using ControlPc.DesktopAgent.Storage;
using ControlPc.DesktopAgent.Telemetry;

namespace ControlPc.DesktopAgent.Tests;

public sealed class AlertEngineTests
{
    private static readonly DateTimeOffset BaseTime = new(2026, 12, 15, 12, 0, 0, TimeSpan.Zero);
    private static readonly AlertEventKind[] RaisedThenCleared =
        [AlertEventKind.Raised, AlertEventKind.Cleared];
    private static readonly AlertEventKind[] RaisedClearedRaised =
        [AlertEventKind.Raised, AlertEventKind.Cleared, AlertEventKind.Raised];
    private static readonly bool[] NightQuietFlags = [true, true, false, false];

    [Fact]
    public async Task RaisesAfterDurationAndClearsOnlyAfterHysteresis()
    {
        await using var context =
            await AlertTestContext.CreateAsync(
                new AlertOptions
                {
                    Rules =
                    [
                        Rule(
                            "cpu-high",
                            "cpu-temp",
                            AlertComparison.Above,
                            threshold: 80,
                            durationSeconds: 5,
                            hysteresis: 5),
                    ],
                });

        await RecordAsync(context.Engine, Sample(BaseTime, ("cpu-temp", 81)));
        await RecordAsync(context.Engine, Sample(BaseTime.AddSeconds(4), ("cpu-temp", 82)));
        Assert.Empty(await ReadEventsAsync(context.Storage));

        await RecordAsync(context.Engine, Sample(BaseTime.AddSeconds(5), ("cpu-temp", 82)));
        var raised = Assert.Single(await ReadEventsAsync(context.Storage));

        Assert.True(raised.Id > 0);
        Assert.Equal(AlertEventKind.Raised, raised.Kind);
        Assert.Equal(AlertComparison.Above, raised.Comparison);
        Assert.Equal("CPU alta", raised.RuleName);
        Assert.Equal(80, raised.Threshold);
        Assert.Equal(82, raised.Value);
        Assert.Equal(BaseTime.AddSeconds(5), raised.OccurredAtUtc);
        Assert.False(raised.QuietHours);

        await RecordAsync(context.Engine, Sample(BaseTime.AddSeconds(6), ("cpu-temp", 76)));
        Assert.Single(await ReadEventsAsync(context.Storage));

        await RecordAsync(context.Engine, Sample(BaseTime.AddSeconds(7), ("cpu-temp", 74)));
        var events = await ReadEventsAsync(context.Storage);

        Assert.Equal(2, events.Count);
        Assert.Equal(AlertEventKind.Cleared, events[1].Kind);
        Assert.Equal(74, events[1].Value);
        Assert.Equal(BaseTime.AddSeconds(7), events[1].OccurredAtUtc);
        Assert.True(events[1].Id > raised.Id);
    }

    [Fact]
    public async Task HonorsCooldownBeforeRaisingAgain()
    {
        await using var context =
            await AlertTestContext.CreateAsync(
                new AlertOptions
                {
                    Rules =
                    [
                        Rule(
                            "cpu-high",
                            "cpu-temp",
                            AlertComparison.Above,
                            threshold: 80,
                            cooldownSeconds: 60),
                    ],
                });

        await RecordAsync(context.Engine, Sample(BaseTime, ("cpu-temp", 81)));
        await RecordAsync(context.Engine, Sample(BaseTime.AddSeconds(1), ("cpu-temp", 50)));
        await RecordAsync(context.Engine, Sample(BaseTime.AddSeconds(2), ("cpu-temp", 81)));
        await RecordAsync(context.Engine, Sample(BaseTime.AddSeconds(59), ("cpu-temp", 81)));

        var eventsBeforeCooldownEnds = await ReadEventsAsync(context.Storage);
        Assert.Equal(
            RaisedThenCleared,
            eventsBeforeCooldownEnds.Select(alertEvent => alertEvent.Kind).ToArray());

        await RecordAsync(context.Engine, Sample(BaseTime.AddSeconds(60), ("cpu-temp", 81)));
        var eventsAfterCooldownEnds = await ReadEventsAsync(context.Storage);

        Assert.Equal(
            RaisedClearedRaised,
            eventsAfterCooldownEnds.Select(alertEvent => alertEvent.Kind).ToArray());
        Assert.Equal(BaseTime.AddSeconds(60), eventsAfterCooldownEnds[2].OccurredAtUtc);
    }

    [Fact]
    public async Task MarksEventsDuringQuietHoursAcrossMidnight()
    {
        var quietHours = new AlertQuietHours(new TimeOnly(22, 0), new TimeOnly(6, 0));
        await using var context =
            await AlertTestContext.CreateAsync(
                new AlertOptions
                {
                    QuietHours = quietHours,
                    Rules =
                    [
                        Rule(
                            "cpu-high",
                            "cpu-temp",
                            AlertComparison.Above,
                            threshold: 80),
                    ],
                });

        var firstNight = new DateTimeOffset(2026, 12, 15, 23, 0, 0, TimeSpan.Zero);
        await RecordAsync(context.Engine, Sample(firstNight, ("cpu-temp", 81)));
        await RecordAsync(context.Engine, Sample(firstNight.AddMinutes(1), ("cpu-temp", 50)));
        await RecordAsync(context.Engine, Sample(firstNight.AddHours(7), ("cpu-temp", 81)));
        await RecordAsync(context.Engine, Sample(firstNight.AddHours(7).AddMinutes(1), ("cpu-temp", 50)));

        var events = await ReadEventsAsync(context.Storage);

        Assert.Equal(4, events.Count);
        Assert.Equal(NightQuietFlags, events.Select(alertEvent => alertEvent.QuietHours).ToArray());
        Assert.True(quietHours.IsQuiet(new TimeOnly(23, 0)));
        Assert.False(quietHours.IsQuiet(new TimeOnly(6, 0)));
    }

    [Fact]
    public async Task ResetsPendingDurationOnMissingDataButKeepsActiveAlert()
    {
        await using var context =
            await AlertTestContext.CreateAsync(
                new AlertOptions
                {
                    Rules =
                    [
                        Rule(
                            "cpu-high",
                            "cpu-temp",
                            AlertComparison.Above,
                            threshold: 80,
                            durationSeconds: 5),
                    ],
                });

        await RecordAsync(context.Engine, Sample(BaseTime, ("cpu-temp", 81)));
        await RecordAsync(context.Engine, Sample(BaseTime.AddSeconds(1)));
        await RecordAsync(context.Engine, Sample(BaseTime.AddSeconds(2), ("cpu-temp", 81)));
        await RecordAsync(context.Engine, Sample(BaseTime.AddSeconds(6), ("cpu-temp", 81)));
        Assert.Empty(await ReadEventsAsync(context.Storage));

        await RecordAsync(context.Engine, Sample(BaseTime.AddSeconds(7), ("cpu-temp", 81)));
        var raised = Assert.Single(await ReadEventsAsync(context.Storage));
        Assert.Equal(BaseTime.AddSeconds(7), raised.OccurredAtUtc);

        await RecordAsync(context.Engine, Sample(BaseTime.AddSeconds(8)));
        Assert.Single(await ReadEventsAsync(context.Storage));

        await RecordAsync(context.Engine, Sample(BaseTime.AddSeconds(9), ("cpu-temp", 70)));
        var events = await ReadEventsAsync(context.Storage);

        Assert.Equal(2, events.Count);
        Assert.Equal(AlertEventKind.Cleared, events[1].Kind);
        Assert.Equal(BaseTime.AddSeconds(9), events[1].OccurredAtUtc);
    }

    [Fact]
    public async Task EvaluatesBelowRulesAgainstSyntheticVolumeSeries()
    {
        await using var context =
            await AlertTestContext.CreateAsync(
                new AlertOptions
                {
                    Rules =
                    [
                        Rule(
                            "disk-low",
                            "monitoring-volume:C:free_percent",
                            AlertComparison.Below,
                            threshold: 20,
                            hysteresis: 5),
                    ],
                });

        await RecordAsync(context.Engine, VolumeSample(BaseTime, freePercent: 15));
        await RecordAsync(context.Engine, VolumeSample(BaseTime.AddSeconds(1), freePercent: 24));
        Assert.Single(await ReadEventsAsync(context.Storage));

        await RecordAsync(context.Engine, VolumeSample(BaseTime.AddSeconds(2), freePercent: 26));
        var events = await ReadEventsAsync(context.Storage);

        Assert.Equal(2, events.Count);
        Assert.Equal("monitoring-volume:C:free_percent", events[0].SensorId);
        Assert.Equal(AlertComparison.Below, events[0].Comparison);
        Assert.Equal(15, events[0].Value, 6);
        Assert.Equal(AlertEventKind.Cleared, events[1].Kind);
        Assert.Equal(26, events[1].Value, 6);
    }

    [Fact]
    public async Task SkipsDisabledRulesAndDisabledEngine()
    {
        await using (var disabledRuleContext =
            await AlertTestContext.CreateAsync(
                new AlertOptions
                {
                    Rules =
                    [
                        Rule(
                            "cpu-high",
                            "cpu-temp",
                            AlertComparison.Above,
                            threshold: 80,
                            enabled: false),
                    ],
                }))
        {
            await RecordAsync(disabledRuleContext.Engine, Sample(BaseTime, ("cpu-temp", 81)));
            Assert.Empty(await ReadEventsAsync(disabledRuleContext.Storage));
        }

        await using var disabledEngineContext =
            await AlertTestContext.CreateAsync(
                new AlertOptions
                {
                    Enabled = false,
                    Rules =
                    [
                        Rule("cpu-high", "cpu-temp", AlertComparison.Above, threshold: 80),
                    ],
                });
        await RecordAsync(disabledEngineContext.Engine, Sample(BaseTime, ("cpu-temp", 81)));
        Assert.Empty(await ReadEventsAsync(disabledEngineContext.Storage));
    }

    private static AlertRuleOptions Rule(
        string id,
        string sensorId,
        AlertComparison comparison,
        double threshold,
        int durationSeconds = 0,
        double hysteresis = 0,
        int cooldownSeconds = 0,
        bool enabled = true)
    {
        return new AlertRuleOptions
        {
            Id = id,
            Name = "CPU alta",
            SensorId = sensorId,
            Comparison = comparison,
            Threshold = threshold,
            DurationSeconds = durationSeconds,
            Hysteresis = hysteresis,
            CooldownSeconds = cooldownSeconds,
            Enabled = enabled,
        };
    }

    private static TelemetrySample Sample(
        DateTimeOffset capturedAtUtc,
        params (string SensorId, double? Value)[] readings)
    {
        return new TelemetrySample(
            capturedAtUtc,
            readings
                .Select(
                    reading =>
                        new SensorReading(
                            reading.SensorId,
                            reading.Value is { } value ? (float)value : null,
                            reading.Value is null ? SensorState.NoDisponible : SensorState.Ok,
                            capturedAtUtc))
                .ToArray(),
            []);
    }

    private static TelemetrySample VolumeSample(DateTimeOffset capturedAtUtc, double freePercent)
    {
        const ulong gibibyte = 1024UL * 1024UL * 1024UL;
        const ulong total = 1000UL * gibibyte;
        var freeBytes = (ulong)(total * freePercent / 100d);
        var usedBytes = total - freeBytes;
        var volume =
            new LogicalVolumeReading(
                "volume:C:",
                "C:",
                "Windows",
                "NTFS",
                usedBytes,
                freeBytes,
                total,
                100d - freePercent,
                null,
                null);

        return new TelemetrySample(capturedAtUtc, [], [volume]);
    }

    private static ValueTask RecordAsync(
        AlertEngine engine,
        TelemetrySample sample)
    {
        return engine.RecordAsync(sample, CancellationToken.None);
    }

    private static async Task<IReadOnlyList<AlertEvent>> ReadEventsAsync(AgentStorage storage)
    {
        return await storage.ReadAlertEventsAsync(0, 100, CancellationToken.None);
    }

    private sealed class AlertTestContext : IAsyncDisposable
    {
        private readonly TemporaryDirectory _directory;

        private AlertTestContext(
            TemporaryDirectory directory,
            AgentStorage storage,
            AlertEngine engine)
        {
            _directory = directory;
            Storage = storage;
            Engine = engine;
        }

        public AgentStorage Storage { get; }

        public AlertEngine Engine { get; }

        public static async Task<AlertTestContext> CreateAsync(AlertOptions options)
        {
            var directory = new TemporaryDirectory();

            try
            {
                var storage = new AgentStorage(Path.Combine(directory.Path, "agent.db"));
                await storage.InitializeAsync(CancellationToken.None);
                var engine = new AlertEngine(storage, options, localTimeZone: TimeZoneInfo.Utc);
                return new AlertTestContext(directory, storage, engine);
            }
            catch
            {
                directory.Dispose();
                throw;
            }
        }

        public async ValueTask DisposeAsync()
        {
            await Engine.DisposeAsync().ConfigureAwait(false);
            _directory.Dispose();
        }
    }
}
