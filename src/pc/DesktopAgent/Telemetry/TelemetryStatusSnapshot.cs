using ControlPc.Protocol.V1;

namespace ControlPc.DesktopAgent.Telemetry;

internal sealed record TelemetryStatusSnapshot(
    TelemetryAvailability Availability,
    string Message,
    bool VolumesAvailable,
    string VolumesMessage,
    DateTimeOffset? LastSuccessAtUtc);
