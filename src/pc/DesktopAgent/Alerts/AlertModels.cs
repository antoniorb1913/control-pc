namespace ControlPc.DesktopAgent.Alerts;

internal enum AlertComparison
{
    Above,
    Below
}

internal enum AlertEventKind
{
    Raised,
    Cleared
}

internal sealed record AlertEvent(
    long Id,
    string RuleId,
    string RuleName,
    string SensorId,
    AlertEventKind Kind,
    AlertComparison Comparison,
    double Threshold,
    double Value,
    DateTimeOffset OccurredAtUtc,
    bool QuietHours);

internal sealed record AlertEventPage(
    IReadOnlyList<AlertEvent> Events,
    long LatestEventId);
