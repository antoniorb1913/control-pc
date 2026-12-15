namespace ControlPc.Core.Sensors;

public sealed record SensorReading(
    string Id,
    float? Value,
    SensorState State,
    DateTimeOffset? ObservedAtUtc);
