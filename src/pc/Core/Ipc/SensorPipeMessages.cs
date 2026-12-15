using ControlPc.Core.Sensors;

namespace ControlPc.Core.Ipc;

public sealed record SensorPipeRequest(
    string? ProtocolVersion,
    string? Command);

public sealed record SensorPipeResponse
{
    public required string ProtocolVersion { get; init; }
    public required string Kind { get; init; }
    public SensorCatalog? Catalog { get; init; }
    public SensorSnapshot? Snapshot { get; init; }
    public SensorServiceStatus? Status { get; init; }
    public SensorPipeError? Error { get; init; }
}

public sealed record SensorPipeError(
    string Code,
    string Message);
