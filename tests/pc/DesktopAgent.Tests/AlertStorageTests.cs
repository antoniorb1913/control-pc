using System.IO;
using ControlPc.DesktopAgent.Alerts;
using ControlPc.DesktopAgent.Storage;

namespace ControlPc.DesktopAgent.Tests;

public sealed class AlertStorageTests
{
    private static readonly DateTimeOffset BaseTime = new(2026, 12, 15, 12, 0, 0, TimeSpan.Zero);

    [Fact]
    public async Task SavesReadsAndCountsEventsInIdOrder()
    {
        using var directory = new TemporaryDirectory();
        var storage = new AgentStorage(Path.Combine(directory.Path, "agent.db"));
        await storage.InitializeAsync(CancellationToken.None);
        await storage.SaveAlertEventsAsync(
            [
                Event("cpu-high", AlertEventKind.Raised, AlertComparison.Above, 80, 86, BaseTime, false),
                Event("disk-low", AlertEventKind.Raised, AlertComparison.Below, 20, 18, BaseTime.AddSeconds(1), true),
                Event("cpu-high", AlertEventKind.Cleared, AlertComparison.Above, 80, 74, BaseTime.AddSeconds(2), false),
            ],
            CancellationToken.None);

        var firstPage = await storage.ReadAlertEventsAsync(0, 2, CancellationToken.None);
        var secondPage = await storage.ReadAlertEventsAsync(firstPage[^1].Id, 2, CancellationToken.None);
        var latestEventId = await storage.GetLatestAlertEventIdAsync(CancellationToken.None);

        Assert.Collection(
            firstPage,
            alertEvent =>
            {
                Assert.Equal(1, alertEvent.Id);
                Assert.Equal("cpu-high", alertEvent.RuleId);
                Assert.Equal(AlertEventKind.Raised, alertEvent.Kind);
                Assert.Equal(AlertComparison.Above, alertEvent.Comparison);
                Assert.Equal(80, alertEvent.Threshold);
                Assert.Equal(86, alertEvent.Value);
                Assert.Equal(BaseTime, alertEvent.OccurredAtUtc);
                Assert.False(alertEvent.QuietHours);
            },
            alertEvent =>
            {
                Assert.Equal(2, alertEvent.Id);
                Assert.Equal("disk-low", alertEvent.RuleId);
                Assert.Equal(AlertComparison.Below, alertEvent.Comparison);
                Assert.True(alertEvent.QuietHours);
            });
        var last = Assert.Single(secondPage);
        Assert.Equal(3, last.Id);
        Assert.Equal(AlertEventKind.Cleared, last.Kind);
        Assert.Equal(3, latestEventId);
    }

    [Fact]
    public async Task RejectsInvalidAlertEvents()
    {
        using var directory = new TemporaryDirectory();
        var storage = new AgentStorage(Path.Combine(directory.Path, "agent.db"));
        await storage.InitializeAsync(CancellationToken.None);

        var exception = await Assert.ThrowsAsync<ArgumentException>(
            () => storage.SaveAlertEventsAsync(
                [
                    new AlertEvent(
                        0,
                        "cpu-high",
                        " ",
                        "cpu-temp",
                        AlertEventKind.Raised,
                        AlertComparison.Above,
                        80,
                        90,
                        BaseTime,
                        false),
                ],
                CancellationToken.None));

        Assert.Contains("evento de alerta", exception.Message, StringComparison.Ordinal);
    }

    private static AlertEvent Event(
        string ruleId,
        AlertEventKind kind,
        AlertComparison comparison,
        double threshold,
        double value,
        DateTimeOffset occurredAtUtc,
        bool quietHours)
    {
        return new AlertEvent(
            0,
            ruleId,
            ruleId,
            "cpu-temp",
            kind,
            comparison,
            threshold,
            value,
            occurredAtUtc,
            quietHours);
    }
}
