using ControlPc.DesktopAgent.Devices;

namespace ControlPc.DesktopAgent.Pairing;

internal enum PairingResultStatus
{
    Success,
    InvalidOrExpired,
    InvalidDeviceName
}

internal sealed record PairingResult(
    PairingResultStatus Status,
    DeviceRegistration? Registration = null);
