using ControlPc.Core.Sensors;

namespace ControlPc.DesktopAgent.Telemetry;

internal sealed record TelemetrySample(
    DateTimeOffset CapturedAtUtc,
    IReadOnlyList<SensorReading> Readings,
    IReadOnlyList<LogicalVolumeReading> Volumes);

internal interface ITelemetrySampleRecorder
{
    ValueTask RecordAsync(TelemetrySample sample, CancellationToken cancellationToken);
}
