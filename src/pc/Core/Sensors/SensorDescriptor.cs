namespace ControlPc.Core.Sensors;

public sealed record SensorDescriptor(
    string Id,
    string Name,
    string SensorType,
    string HardwareId,
    string HardwareName,
    string HardwareType,
    string HardwareGroup);
