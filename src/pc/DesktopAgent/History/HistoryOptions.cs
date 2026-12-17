namespace ControlPc.DesktopAgent.History;

internal sealed record HistoryOptions
{
    public const int DefaultRetentionDays = 7;
    public const int MinRetentionDays = 1;
    public const int MaxRetentionDays = 365;
    public const int BucketSeconds = 60;
    public const int MinResolutionSeconds = 60;
    public const int MaxResolutionSeconds = 86400;
    public const int MaxPointsPerSeries = 1440;
    public const int MaxSeriesPerQuery = 16;
    public const int MaxSeriesIdLength = 512;

    public static HistoryOptions Default { get; } = new();

    public int RetentionDays { get; init; } = DefaultRetentionDays;

    public HistoryOptions Validate()
    {
        if (RetentionDays is < MinRetentionDays or > MaxRetentionDays)
        {
            throw new ArgumentOutOfRangeException(
                nameof(RetentionDays),
                RetentionDays,
                $"La retención del historial debe estar entre {MinRetentionDays} y {MaxRetentionDays} días.");
        }

        return this;
    }
}
