using ControlPc.DesktopAgent.Telemetry;

namespace ControlPc.DesktopAgent.Tests;

public sealed class TelemetryMappingTests
{
    [Theory]
    [InlineData("temperature", "°C")]
    [InlineData("load", "%")]
    [InlineData("control", "%")]
    [InlineData("level", "%")]
    [InlineData("fan", "RPM")]
    [InlineData("voltage", "V")]
    [InlineData("power", "W")]
    [InlineData("current", "A")]
    [InlineData("energy", "mWh")]
    [InlineData("flow", "L/h")]
    [InlineData("clock", "MHz")]
    [InlineData("frequency", "Hz")]
    [InlineData("data", "GB")]
    [InlineData("small_data", "MB")]
    [InlineData("throughput", "B/s")]
    [InlineData("time_span", "s")]
    [InlineData("factor", "")]
    [InlineData("unknown_type", "")]
    public void UnitForSensorUsesExpectedUnit(string sensorType, string expectedUnit)
    {
        var descriptor = TelemetryTestData.Descriptor(
            "sensor",
            "Sensor",
            sensorType,
            "cpu");

        Assert.Equal(expectedUnit, TelemetryProtocolMapper.UnitForSensor(descriptor));
    }

    [Fact]
    public void LogicalVolumeMapperMapsCompositeTemperatureAndVolumeFields()
    {
        var catalog = TelemetryTestData.Catalog(
            TelemetryTestData.Descriptor(
                "ssd-temp-1",
                "Temperature #1",
                "temperature",
                "storage",
                hardwareId: "nvme-1",
                hardwareName: TelemetrySamples.DiskModel),
            TelemetryTestData.Descriptor(
                "ssd-temp-composite",
                "Composite Temperature",
                "temperature",
                "storage",
                hardwareId: "nvme-1",
                hardwareName: TelemetrySamples.DiskModel));

        var volumes = new[]
        {
            new DiscoveredLogicalVolume(
                "C:",
                "Windows",
                "NTFS",
                UsedBytes: 400,
                FreeBytes: 600,
                TotalBytes: 1000,
                DiskModel: TelemetrySamples.DiskModel),
            new DiscoveredLogicalVolume(
                "D:",
                "Datos",
                "NTFS",
                UsedBytes: 100,
                FreeBytes: 900,
                TotalBytes: 1000,
                DiskModel: "Unknown Disk")
        };

        var mapped = LogicalVolumeMapper.Map(volumes, catalog);

        Assert.Equal(2, mapped.Count);
        var systemVolume = mapped[0];
        Assert.Equal("volume:C:", systemVolume.Id);
        Assert.Equal("C:", systemVolume.DriveLetter);
        Assert.Equal("ssd-temp-composite", systemVolume.TemperatureSensorId);
        Assert.Equal(40d, systemVolume.UsedPercent, 3);
        Assert.Equal(TelemetrySamples.DiskModel, systemVolume.DiskModel);

        var dataVolume = mapped[1];
        Assert.Equal("volume:D:", dataVolume.Id);
        Assert.Null(dataVolume.TemperatureSensorId);
        Assert.Equal(10d, dataVolume.UsedPercent, 3);
    }

    [Fact]
    public void LogicalVolumeMapperLeavesTemperatureEmptyWhenModelIsAmbiguous()
    {
        var catalog = TelemetryTestData.Catalog(
            TelemetryTestData.Descriptor(
                "ssd-temp-a",
                "Composite Temperature",
                "temperature",
                "storage",
                hardwareId: "nvme-a",
                hardwareName: "Dup NVMe"),
            TelemetryTestData.Descriptor(
                "ssd-temp-b",
                "Composite Temperature",
                "temperature",
                "storage",
                hardwareId: "nvme-b",
                hardwareName: "Dup NVMe"));
        var volume = new DiscoveredLogicalVolume(
            "C:",
            "Windows",
            "NTFS",
            400,
            600,
            1000,
            "Dup NVMe");

        var mapped = Assert.Single(LogicalVolumeMapper.Map([volume], catalog));

        Assert.Null(mapped.TemperatureSensorId);
    }
}
