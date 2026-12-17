namespace ControlPc.DesktopAgent.Api;

internal sealed record AgentApiError(string Error, string Message);

internal sealed record AgentHealthResponse(string Status, string ApiVersion);

internal sealed record AgentMeResponse(
    string DeviceId,
    string DeviceName,
    IReadOnlyList<string> Permissions);

internal sealed record AgentPairingResponse(
    string DeviceId,
    string Token,
    IReadOnlyList<string> Permissions);

internal sealed record AgentHistoryResponse(
    DateTimeOffset FromUtc,
    DateTimeOffset ToUtc,
    int ResolutionSeconds,
    IReadOnlyList<AgentHistorySeries> Series);

internal sealed record AgentHistorySeries(
    string Id,
    IReadOnlyList<AgentHistoryPoint> Points);

internal sealed record AgentHistoryPoint(
    DateTimeOffset StartUtc,
    double Minimum,
    double Maximum,
    double Average,
    int SampleCount);

internal sealed record AgentAlertEventsResponse(
    IReadOnlyList<AgentAlertEvent> Events,
    long LatestEventId);

internal sealed record AgentAlertEvent(
    long Id,
    string RuleId,
    string RuleName,
    string SensorId,
    string Kind,
    string Comparison,
    double Threshold,
    double Value,
    DateTimeOffset OccurredAtUtc,
    bool QuietHours);
