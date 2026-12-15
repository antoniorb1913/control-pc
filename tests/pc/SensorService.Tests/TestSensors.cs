using ControlPc.Core.Sensors;
using ControlPc.SensorService.Sensors;

namespace ControlPc.SensorService.Tests;

internal static class TestSensors
{
    public static SensorDescriptor Descriptor(
        string id = "s_test",
        string name = "Sensor",
        string sensorType = "temperature",
        string hardwareId = "h_hardware",
        string hardwareName = "Hardware",
        string hardwareType = "cpu",
        string hardwareGroup = "cpu") =>
        new(id, name, sensorType, hardwareId, hardwareName, hardwareType, hardwareGroup);

    public static SensorObservation Ok(SensorDescriptor descriptor, float value) =>
        new(descriptor, value, SensorObservationState.Ok);

    public static SensorObservation Unavailable(SensorDescriptor descriptor) =>
        new(descriptor, null, SensorObservationState.Unavailable);

    public static SensorObservation Error(SensorDescriptor descriptor) =>
        new(descriptor, null, SensorObservationState.Error);
}
