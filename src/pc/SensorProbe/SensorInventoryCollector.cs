using System.Diagnostics.CodeAnalysis;
using System.Security.Principal;
using ControlPc.Core;
using LibreHardwareMonitor.Hardware;
using PawnIoDriver = LibreHardwareMonitor.PawnIo.PawnIo;

namespace ControlPc.SensorProbe;

internal sealed record SensorSnapshot(
    string Type,
    string Name,
    string Identifier,
    string State,
    float? Value,
    float? Min,
    float? Max);

internal sealed record HardwareSnapshot(
    string Type,
    string Name,
    string Identifier,
    IReadOnlyList<HardwareSnapshot> SubHardware,
    IReadOnlyList<SensorSnapshot> Sensors,
    string? Error);

internal sealed record ProbeSnapshot(
    DateTimeOffset GeneratedAtUtc,
    string Application,
    bool IsAdministrator,
    bool IsPawnIoInstalled,
    string? PawnIoVersion,
    string? Error,
    IReadOnlyList<HardwareSnapshot> Hardware);

internal static class SensorInventoryCollector
{
    [SuppressMessage(
        "Design",
        "CA1031:Do not catch general exception types",
        Justification = "La sonda debe seguir con el resto de hardware si un proveedor falla.")]
    public static ProbeSnapshot Collect()
    {
        var computer = new Computer
        {
            IsCpuEnabled = true,
            IsGpuEnabled = true,
            IsMemoryEnabled = true,
            IsMotherboardEnabled = true,
            IsControllerEnabled = true,
            IsNetworkEnabled = true,
            IsStorageEnabled = true,
            IsBatteryEnabled = false,
            IsPsuEnabled = true,
            IsPowerMonitorEnabled = true,
        };

        var hardware = new List<HardwareSnapshot>();
        string? error = null;

        try
        {
            computer.Open();
            Thread.Sleep(500);

            foreach (var item in computer.Hardware)
            {
                hardware.Add(ReadHardware(item));
            }
        }
        catch (Exception ex)
        {
            error = $"{ex.GetType().Name}: {ex.Message}";
        }
        finally
        {
            computer.Close();
        }

        return new ProbeSnapshot(
            DateTimeOffset.UtcNow,
            ProductInfo.DisplayName,
            IsAdministrator(),
            PawnIoDriver.IsInstalled,
            PawnIoDriver.Version?.ToString(),
            error,
            hardware);
    }

    [SuppressMessage(
        "Design",
        "CA1031:Do not catch general exception types",
        Justification = "Un hardware que falla no debe impedir el inventario del resto.")]
    private static HardwareSnapshot ReadHardware(IHardware hardware)
    {
        string? error = null;

        try
        {
            hardware.Update();
        }
        catch (Exception ex)
        {
            error = $"{ex.GetType().Name}: {ex.Message}";
        }

        var subHardware = new List<HardwareSnapshot>();

        foreach (var item in hardware.SubHardware)
        {
            subHardware.Add(ReadHardware(item));
        }

        var sensors = new List<SensorSnapshot>();

        foreach (var sensor in hardware.Sensors)
        {
            var value = Normalize(sensor.Value);

            sensors.Add(new SensorSnapshot(
                sensor.SensorType.ToString(),
                sensor.Name,
                sensor.Identifier.ToString(),
                value.HasValue ? "ok" : "no_disponible",
                value,
                Normalize(sensor.Min),
                Normalize(sensor.Max)));
        }

        return new HardwareSnapshot(
            hardware.HardwareType.ToString(),
            hardware.Name,
            hardware.Identifier.ToString(),
            subHardware,
            sensors,
            error);
    }

    internal static float? Normalize(float? value) =>
        value is float number && !float.IsFinite(number) ? null : value;

    private static bool IsAdministrator()
    {
        using var identity = WindowsIdentity.GetCurrent();
        var principal = new WindowsPrincipal(identity);
        return principal.IsInRole(WindowsBuiltInRole.Administrator);
    }
}
