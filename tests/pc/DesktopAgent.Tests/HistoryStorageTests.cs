using System.IO;
using ControlPc.DesktopAgent.History;
using ControlPc.DesktopAgent.Storage;

namespace ControlPc.DesktopAgent.Tests;

public sealed class HistoryStorageTests
{
    [Fact]
    public async Task SavesMergesAndQueriesMinuteBucketsByResolution()
    {
        using var directory = new TemporaryDirectory();
        var storage = new AgentStorage(Path.Combine(directory.Path, "agent.db"));
        await storage.InitializeAsync(CancellationToken.None);
        var reference = new DateTimeOffset(2026, 12, 15, 12, 0, 0, TimeSpan.Zero);
        var alignedSeconds = reference.ToUnixTimeSeconds() - (reference.ToUnixTimeSeconds() % 300);
        var bucketStart = DateTimeOffset.FromUnixTimeSeconds(alignedSeconds);
        var nextMinute = bucketStart.AddMinutes(1);

        await storage.SaveHistoryBucketsAsync(
            [
                new HistoryBucket("cpu-temp", bucketStart, 60, 2, 10, 20, 30),
                new HistoryBucket("cpu-temp", bucketStart, 60, 1, 5, 5, 5),
                new HistoryBucket("cpu-temp", nextMinute, 60, 2, 30, 40, 70),
                new HistoryBucket("cpu-load", bucketStart, 60, 1, 20, 20, 20),
            ],
            CancellationToken.None);
        await storage.SaveHistoryBucketsAsync(
            [new HistoryBucket("cpu-temp", bucketStart, 60, 1, 1, 1, 1)],
            CancellationToken.None);

        var minutePoints =
            await storage.ReadHistorySeriesAsync(
                "cpu-temp",
                bucketStart,
                bucketStart.AddMinutes(5),
                60,
                60,
                CancellationToken.None);
        var groupedPoints =
            await storage.ReadHistorySeriesAsync(
                "cpu-temp",
                bucketStart,
                bucketStart.AddMinutes(5),
                300,
                60,
                CancellationToken.None);
        var loadPoints =
            await storage.ReadHistorySeriesAsync(
                "cpu-load",
                bucketStart,
                bucketStart.AddMinutes(5),
                60,
                60,
                CancellationToken.None);

        Assert.Collection(
            minutePoints,
            point =>
            {
                Assert.Equal(bucketStart, point.StartUtc);
                Assert.Equal(4, point.SampleCount);
                Assert.Equal(1, point.Minimum, 6);
                Assert.Equal(20, point.Maximum, 6);
                Assert.Equal(36d / 4, point.Average, 6);
            },
            point =>
            {
                Assert.Equal(nextMinute, point.StartUtc);
                Assert.Equal(2, point.SampleCount);
                Assert.Equal(30, point.Minimum, 6);
                Assert.Equal(40, point.Maximum, 6);
                Assert.Equal(35, point.Average, 6);
            });
        var grouped = Assert.Single(groupedPoints);
        Assert.Equal(bucketStart, grouped.StartUtc);
        Assert.Equal(6, grouped.SampleCount);
        Assert.Equal(1, grouped.Minimum, 6);
        Assert.Equal(40, grouped.Maximum, 6);
        Assert.Equal(106d / 6, grouped.Average, 6);
        Assert.Single(loadPoints);
        Assert.Equal(20, loadPoints[0].Average, 6);
    }

    [Fact]
    public async Task DeletesOnlyBucketsBeforeCutoff()
    {
        using var directory = new TemporaryDirectory();
        var storage = new AgentStorage(Path.Combine(directory.Path, "agent.db"));
        await storage.InitializeAsync(CancellationToken.None);
        var oldStart = new DateTimeOffset(2026, 12, 10, 12, 0, 0, TimeSpan.Zero);
        var recentStart = oldStart.AddDays(1);
        await storage.SaveHistoryBucketsAsync(
            [
                new HistoryBucket("cpu-temp", oldStart, 60, 1, 10, 10, 10),
                new HistoryBucket("cpu-temp", recentStart, 60, 1, 20, 20, 20),
            ],
            CancellationToken.None);

        var deleted = await storage.DeleteHistoryBeforeAsync(recentStart, CancellationToken.None);
        var oldPoints =
            await storage.ReadHistorySeriesAsync(
                "cpu-temp",
                oldStart,
                recentStart,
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

        Assert.Equal(1, deleted);
        Assert.Empty(oldPoints);
        Assert.Equal(20, Assert.Single(recentPoints).Average, 6);
    }
}
