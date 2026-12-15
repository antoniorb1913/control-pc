using ControlPc.SensorService.Sensors;

namespace ControlPc.SensorService.Tests;

public sealed class SensorIdentityTests
{
    [Fact]
    public void HardwareIdIsStableAndUsesTheDocumentedHash()
    {
        Assert.Equal("h_711261842ada610f71fe7b5282d47215", SensorIdentity.CreateHardwareId("storage|ABC"));
    }

    [Fact]
    public void SensorIdIsStableAndUsesTheDocumentedHash()
    {
        Assert.Equal(
            "s_7afdc0436a87e49e27e3323afd7fe117",
            SensorIdentity.CreateSensorId("storage|ABC", "temperature/0", "temperature"));
    }

    [Fact]
    public void DifferentSensorInputsProduceDifferentIds()
    {
        var byPath = SensorIdentity.CreateSensorId("storage|ABC", "temperature/0", "temperature");
        var byType = SensorIdentity.CreateSensorId("storage|ABC", "temperature/0", "load");
        var byHardware = SensorIdentity.CreateSensorId("storage|XYZ", "temperature/0", "temperature");

        Assert.NotEqual(byPath, byType);
        Assert.NotEqual(byPath, byHardware);
    }

    [Theory]
    [InlineData("GpuNvidia", "gpu_nvidia")]
    [InlineData("SuperIO", "super_io")]
    [InlineData("SmallData", "small_data")]
    [InlineData("Temperature", "temperature")]
    public void ProtocolNamesUseSnakeCase(string enumName, string expected)
    {
        Assert.Equal(expected, SensorNaming.ToProtocolName(enumName));
    }
}
