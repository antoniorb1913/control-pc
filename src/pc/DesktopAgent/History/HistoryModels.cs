namespace ControlPc.DesktopAgent.History;

internal sealed record HistoryBucket(
    string SeriesId,
    DateTimeOffset BucketStartUtc,
    int BucketSeconds,
    int SampleCount,
    double Minimum,
    double Maximum,
    double Sum);

internal sealed record HistoryPoint(
    DateTimeOffset StartUtc,
    int SampleCount,
    double Minimum,
    double Maximum,
    double Average);

internal sealed record HistorySeriesData(
    string Id,
    IReadOnlyList<HistoryPoint> Points);

internal sealed record HistoryQueryRequest(
    DateTimeOffset? FromUtc,
    DateTimeOffset? ToUtc,
    int? ResolutionSeconds,
    IReadOnlyList<string> SeriesIds);

internal sealed record HistoryQueryResult(
    DateTimeOffset FromUtc,
    DateTimeOffset ToUtc,
    int ResolutionSeconds,
    IReadOnlyList<HistorySeriesData> Series);
