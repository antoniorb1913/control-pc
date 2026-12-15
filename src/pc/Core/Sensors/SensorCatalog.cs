namespace ControlPc.Core.Sensors;

public sealed record SensorCatalog(IReadOnlyList<SensorDescriptor> Sensors);
