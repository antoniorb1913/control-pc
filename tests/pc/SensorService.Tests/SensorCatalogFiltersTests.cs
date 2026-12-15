using ControlPc.SensorService.Sensors;
using LibreHardwareMonitor.Hardware;

namespace ControlPc.SensorService.Tests;

public sealed class SensorCatalogFiltersTests
{
    [Theory]
    [InlineData("Warning Temperature")]
    [InlineData("Critical Temperature")]
    [InlineData("Temperature Sensor Resolution")]
    [InlineData("Thermal Sensor Low Limit")]
    [InlineData("Thermal Sensor Critical High Limit")]
    public void ExcludesTemperatureMetadata(string name)
    {
        Assert.False(SensorCatalogFilters.IsMeasurement(SensorType.Temperature, name));
    }

    [Theory]
    [InlineData("CPU Core")]
    [InlineData("DIMM #1")]
    [InlineData("Temperature #1")]
    [InlineData("GPU Hot Spot")]
    public void KeepsTemperatureReadings(string name)
    {
        Assert.True(SensorCatalogFilters.IsMeasurement(SensorType.Temperature, name));
    }

    [Fact]
    public void KeepsNonTemperatureSensorsWithMetadataLikeNames()
    {
        Assert.True(SensorCatalogFilters.IsMeasurement(SensorType.Voltage, "Thermal Sensor High Limit"));
    }
}
