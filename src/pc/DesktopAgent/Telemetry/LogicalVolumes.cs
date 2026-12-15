using CoreSensors = global::ControlPc.Core.Sensors;

namespace ControlPc.DesktopAgent.Telemetry;

internal sealed record DiscoveredLogicalVolume(
    string DriveLetter,
    string Label,
    string FileSystem,
    ulong UsedBytes,
    ulong FreeBytes,
    ulong TotalBytes,
    string? DiskModel);

internal sealed record LogicalVolumeReading(
    string Id,
    string DriveLetter,
    string Label,
    string FileSystem,
    ulong UsedBytes,
    ulong FreeBytes,
    ulong TotalBytes,
    double UsedPercent,
    string? TemperatureSensorId,
    string? DiskModel);

internal interface ILogicalVolumeSource
{
    Task<IReadOnlyList<DiscoveredLogicalVolume>> ReadAsync(CancellationToken cancellationToken);
}

internal static class LogicalVolumeMapper
{
    private const string StorageGroup = "storage";
    private const string CompositeTemperatureName = "Composite Temperature";

    public static IReadOnlyList<LogicalVolumeReading> Map(
        IReadOnlyList<DiscoveredLogicalVolume> volumes,
        CoreSensors.SensorCatalog catalog)
    {
        ArgumentNullException.ThrowIfNull(volumes);
        ArgumentNullException.ThrowIfNull(catalog);

        var temperatures = FindStorageTemperatures(catalog);
        var hardwareIdsByModel = GroupStorageHardwareByModel(catalog, temperatures);
        var mapped = new List<LogicalVolumeReading>(volumes.Count);

        foreach (var volume in volumes)
        {
            string? temperatureSensorId = null;
            var model = volume.DiskModel?.Trim();

            if (!string.IsNullOrEmpty(model)
                && hardwareIdsByModel.TryGetValue(model, out var hardwareIds)
                && hardwareIds.Count == 1)
            {
                var hardwareId = hardwareIds.First();

                if (temperatures.TryGetValue(hardwareId, out var temperature))
                {
                    temperatureSensorId = temperature.Id;
                }
            }

            var usedPercent = volume.TotalBytes == 0
                ? 0
                : volume.UsedBytes * 100.0 / volume.TotalBytes;

            mapped.Add(new LogicalVolumeReading(
                $"volume:{volume.DriveLetter}",
                volume.DriveLetter,
                volume.Label,
                volume.FileSystem,
                volume.UsedBytes,
                volume.FreeBytes,
                volume.TotalBytes,
                usedPercent,
                temperatureSensorId,
                model));
        }

        return mapped
            .OrderBy(volume => volume.DriveLetter, StringComparer.OrdinalIgnoreCase)
            .ToArray();
    }

    private static Dictionary<string, CoreSensors.SensorDescriptor> FindStorageTemperatures(
        CoreSensors.SensorCatalog catalog)
    {
        var temperatures = new Dictionary<string, CoreSensors.SensorDescriptor>(StringComparer.Ordinal);

        foreach (var descriptor in catalog.Sensors)
        {
            if (!string.Equals(descriptor.HardwareGroup, StorageGroup, StringComparison.OrdinalIgnoreCase)
                || !string.Equals(descriptor.SensorType, "temperature", StringComparison.OrdinalIgnoreCase))
            {
                continue;
            }

            if (!temperatures.TryGetValue(descriptor.HardwareId, out var current)
                || (string.Equals(descriptor.Name, CompositeTemperatureName, StringComparison.OrdinalIgnoreCase)
                    && !string.Equals(current.Name, CompositeTemperatureName, StringComparison.OrdinalIgnoreCase)))
            {
                temperatures[descriptor.HardwareId] = descriptor;
            }
        }

        return temperatures;
    }

    private static Dictionary<string, HashSet<string>> GroupStorageHardwareByModel(
        CoreSensors.SensorCatalog catalog,
        Dictionary<string, CoreSensors.SensorDescriptor> temperatures)
    {
        var hardwareIdsByModel = new Dictionary<string, HashSet<string>>(StringComparer.OrdinalIgnoreCase);

        foreach (var descriptor in catalog.Sensors)
        {
            if (!string.Equals(descriptor.HardwareGroup, StorageGroup, StringComparison.OrdinalIgnoreCase)
                || !temperatures.ContainsKey(descriptor.HardwareId))
            {
                continue;
            }

            var model = descriptor.HardwareName.Trim();

            if (model.Length == 0)
            {
                continue;
            }

            if (!hardwareIdsByModel.TryGetValue(model, out var hardwareIds))
            {
                hardwareIds = new HashSet<string>(StringComparer.Ordinal);
                hardwareIdsByModel[model] = hardwareIds;
            }

            hardwareIds.Add(descriptor.HardwareId);
        }

        return hardwareIdsByModel;
    }
}
