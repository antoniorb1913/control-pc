using LibreHardwareMonitor.Hardware;

namespace ControlPc.SensorService.Sensors;

internal static class SensorCatalogFilters
{
    public static bool IsMeasurement(SensorType sensorType, string name)
    {
        if (sensorType != SensorType.Temperature)
        {
            return true;
        }

        if (name.Contains("Sensor Resolution", StringComparison.OrdinalIgnoreCase))
        {
            return false;
        }

        if (name.Contains("Thermal Sensor", StringComparison.OrdinalIgnoreCase) &&
            name.Contains("Limit", StringComparison.OrdinalIgnoreCase))
        {
            return false;
        }

        if (string.Equals(name, "Warning Temperature", StringComparison.OrdinalIgnoreCase) ||
            string.Equals(name, "Critical Temperature", StringComparison.OrdinalIgnoreCase))
        {
            return false;
        }

        return true;
    }
}
