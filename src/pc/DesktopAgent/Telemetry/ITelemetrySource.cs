using ControlPc.Core.Sensors;

namespace ControlPc.DesktopAgent.Telemetry;

internal interface ITelemetrySource : IAsyncDisposable
{
    Task<TelemetrySourceSample> ReadAsync(CancellationToken cancellationToken);
}

internal sealed record TelemetrySourceSample(
    SensorCatalog Catalog,
    SensorSnapshot Snapshot);
