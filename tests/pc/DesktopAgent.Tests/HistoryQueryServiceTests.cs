using System.IO;
using ControlPc.DesktopAgent.History;
using ControlPc.DesktopAgent.Storage;

namespace ControlPc.DesktopAgent.Tests;

public sealed class HistoryQueryServiceTests
{
    [Fact]
    public async Task UsesDefaultRangeAndChoosesAutomaticResolution()
    {
        using var directory = new TemporaryDirectory();
        var storage = new AgentStorage(Path.Combine(directory.Path, "agent.db"));
        await storage.InitializeAsync(CancellationToken.None);
        var now = new DateTimeOffset(2026, 12, 15, 13, 0, 0, TimeSpan.Zero);
        var service = new HistoryQueryService(storage, new FakeTimeProvider(now));

        var defaultRange =
            await service.QueryAsync(
                new HistoryQueryRequest(null, null, null, ["cpu-temp"]),
                CancellationToken.None);
        var week =
            await service.QueryAsync(
                new HistoryQueryRequest(now.AddDays(-7), now, null, ["cpu-temp"]),
                CancellationToken.None);

        Assert.Equal(now.AddHours(-1), defaultRange.FromUtc);
        Assert.Equal(now, defaultRange.ToUtc);
        Assert.Equal(60, defaultRange.ResolutionSeconds);
        Assert.Equal(now.AddDays(-7), week.FromUtc);
        Assert.Equal(now, week.ToUtc);
        Assert.Equal(900, week.ResolutionSeconds);
        Assert.Empty(Assert.Single(week.Series).Points);
    }

    [Fact]
    public async Task KeepsRequestedSeriesOrderAndIncludesEmptySeries()
    {
        using var directory = new TemporaryDirectory();
        var storage = new AgentStorage(Path.Combine(directory.Path, "agent.db"));
        await storage.InitializeAsync(CancellationToken.None);
        var start = new DateTimeOffset(2026, 12, 15, 12, 12, 0, TimeSpan.Zero);
        await storage.SaveHistoryBucketsAsync(
            [new HistoryBucket("cpu-temp", start, 60, 2, 40, 44, 84)],
            CancellationToken.None);
        var now = new DateTimeOffset(2026, 12, 15, 13, 0, 0, TimeSpan.Zero);
        var service = new HistoryQueryService(storage, new FakeTimeProvider(now));

        var result =
            await service.QueryAsync(
                new HistoryQueryRequest(
                    new DateTimeOffset(2026, 12, 15, 12, 0, 0, TimeSpan.Zero),
                    now,
                    60,
                    ["gpu-temp", "cpu-temp"]),
                CancellationToken.None);

        Assert.Equal(["gpu-temp", "cpu-temp"], result.Series.Select(series => series.Id).ToArray());
        Assert.Empty(result.Series[0].Points);
        var point = Assert.Single(result.Series[1].Points);
        Assert.Equal(84d / 2, point.Average, 6);
    }

    [Fact]
    public async Task RejectsInvalidQueries()
    {
        using var directory = new TemporaryDirectory();
        var storage = new AgentStorage(Path.Combine(directory.Path, "agent.db"));
        await storage.InitializeAsync(CancellationToken.None);
        var now = new DateTimeOffset(2026, 12, 15, 13, 0, 0, TimeSpan.Zero);
        var service = new HistoryQueryService(storage, new FakeTimeProvider(now));
        var tooManySeries = Enumerable.Range(0, 17).Select(index => $"series-{index}").ToArray();

        await Assert.ThrowsAsync<HistoryQueryException>(
            () => service.QueryAsync(new HistoryQueryRequest(null, null, null, []), CancellationToken.None));
        await Assert.ThrowsAsync<HistoryQueryException>(
            () => service.QueryAsync(new HistoryQueryRequest(null, null, null, tooManySeries), CancellationToken.None));
        await Assert.ThrowsAsync<HistoryQueryException>(
            () => service.QueryAsync(
                new HistoryQueryRequest(now, now, 60, ["cpu-temp"]),
                CancellationToken.None));
        await Assert.ThrowsAsync<HistoryQueryException>(
            () => service.QueryAsync(
                new HistoryQueryRequest(now.AddHours(-1), now, 61, ["cpu-temp"]),
                CancellationToken.None));
        await Assert.ThrowsAsync<HistoryQueryException>(
            () => service.QueryAsync(
                new HistoryQueryRequest(now.AddDays(-7), now, 60, ["cpu-temp"]),
                CancellationToken.None));
        await Assert.ThrowsAsync<HistoryQueryException>(
            () => service.QueryAsync(
                new HistoryQueryRequest(now.AddHours(-1), now, 60, [new string('x', 513)]),
                CancellationToken.None));
    }
}
