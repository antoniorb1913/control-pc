using System.Security.Cryptography;
using System.Text;
using LibreHardwareMonitor.Hardware;
using LibreHardwareMonitor.Hardware.Storage;

namespace ControlPc.SensorService.Sensors;

internal static class SensorIdentity
{
    public static string CreateHardwareKey(IHardware hardware)
    {
        if (hardware is StorageDevice storageDevice)
        {
            var serialNumber = storageDevice.Storage.SerialNumber;

            return !string.IsNullOrWhiteSpace(serialNumber)
                ? $"storage|{serialNumber.Trim().ToUpperInvariant()}"
                : $"storage|{hardware.Identifier}|{hardware.Name}";
        }

        if (hardware.HardwareType == HardwareType.Network)
        {
            return $"network|{hardware.Identifier}";
        }

        return $"{hardware.HardwareType}|{hardware.Identifier}";
    }

    public static string CreateHardwareId(string hardwareKey) =>
        $"h_{Hash($"hardware\n{hardwareKey}")}";

    public static string CreateSensorRelativeIdentifier(IHardware hardware, ISensor sensor)
    {
        var hardwareIdentifier = hardware.Identifier.ToString();
        var sensorIdentifier = sensor.Identifier.ToString();
        var prefix = $"{hardwareIdentifier}/";

        return sensorIdentifier.StartsWith(prefix, StringComparison.Ordinal)
            ? sensorIdentifier[prefix.Length..]
            : sensorIdentifier;
    }

    public static string CreateSensorId(string hardwareKey, string relativeSensorIdentifier, string sensorType) =>
        $"s_{Hash($"sensor\n{hardwareKey}\n{relativeSensorIdentifier}\n{sensorType}")}";

    private static string Hash(string value)
    {
        var hash = SHA256.HashData(Encoding.UTF8.GetBytes(value));
        return Convert.ToHexStringLower(hash.AsSpan(0, 16));
    }
}
