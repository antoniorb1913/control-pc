namespace ControlPc.Core.Sensors;

public sealed record SensorSnapshot(
    DateTimeOffset? LastSuccessAtUtc,
    IReadOnlyList<SensorReading> Readings);
