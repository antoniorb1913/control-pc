namespace ControlPc.Core.Sensors;

public sealed record SensorServiceStatus(
    string ServiceName,
    string SourceName,
    bool IsAdministrator,
    bool IsPawnIoInstalled,
    string? PawnIoVersion,
    int SampleIntervalMilliseconds,
    bool IsInitialized,
    int SensorCount,
    DateTimeOffset? LastAttemptAtUtc,
    DateTimeOffset? LastSuccessAtUtc,
    string? LastError);
