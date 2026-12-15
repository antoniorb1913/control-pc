using ControlPc.Core.Sensors;

namespace ControlPc.SensorService.Sensors;

internal interface ISensorSource : IAsyncDisposable
{
    SensorSourceInfo Info { get; }

    Task<IReadOnlyList<SensorObservation>> ReadAsync(CancellationToken cancellationToken);
}

internal sealed record SensorSourceInfo(
    string Name,
    bool IsAdministrator,
    bool IsPawnIoInstalled,
    string? PawnIoVersion);

internal enum SensorObservationState
{
    Ok,
    Unavailable,
    Error,
}

internal sealed record SensorObservation(
    SensorDescriptor Descriptor,
    float? Value,
    SensorObservationState State);
