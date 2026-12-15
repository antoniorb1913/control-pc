using System.Globalization;
using System.Text;
using System.Text.Json;
using ControlPc.Core;

namespace ControlPc.SensorProbe;

internal static class Program
{
    private static readonly JsonSerializerOptions JsonOptions = new() { WriteIndented = true };

    public static int Main(string[] args)
    {
        if (!TryParseArguments(args, out var jsonPath, out var argumentError))
        {
            Console.Error.WriteLine(argumentError);
            Console.Error.WriteLine("Uso: ControlPc.SensorProbe [--json <ruta>]");
            return 2;
        }

        Console.OutputEncoding = Encoding.UTF8;

        var snapshot = SensorInventoryCollector.Collect();
        PrintSnapshot(snapshot);

        if (jsonPath is not null)
        {
            return SaveJson(snapshot, jsonPath) ? 0 : 3;
        }

        return snapshot.Hardware.Count > 0 ? 0 : 1;
    }

    private static void PrintSnapshot(ProbeSnapshot snapshot)
    {
        Console.WriteLine($"{snapshot.Application} — inventario de sensores");
        Console.WriteLine($"Administrador: {(snapshot.IsAdministrator ? "sí" : "no")}");
        Console.WriteLine(
            snapshot.IsPawnIoInstalled
                ? $"PawnIO: instalado ({snapshot.PawnIoVersion ?? "versión desconocida"})"
                : "PawnIO: no instalado");

        if (!snapshot.IsAdministrator)
        {
            Console.WriteLine("Aviso: sin permisos de administrador faltarán sensores. Ejecuta la sonda en una terminal elevada.");
        }

        if (!snapshot.IsPawnIoInstalled)
        {
            Console.WriteLine("Aviso: PawnIO no está instalado; los sensores que dependen del driver no estarán disponibles.");
        }

        if (snapshot.Error is not null)
        {
            Console.WriteLine($"Error general: {snapshot.Error}");
        }

        PrintHardware(snapshot.Hardware, 0);

        var (totalSensors, sensorsWithValue) = CountSensors(snapshot.Hardware);
        Console.WriteLine($"Resumen: {snapshot.Hardware.Count} hardware(s), {totalSensors} sensor(es), {sensorsWithValue} con valor.");
    }

    private static void PrintHardware(IReadOnlyList<HardwareSnapshot> hardware, int level)
    {
        var indent = new string(' ', level * 2);

        foreach (var item in hardware)
        {
            Console.WriteLine($"{indent}{item.Type}: {item.Name} [{item.Identifier}]");

            if (item.Error is not null)
            {
                Console.WriteLine($"{indent}  Error al actualizar: {item.Error}");
            }

            foreach (var sensor in item.Sensors)
            {
                Console.WriteLine(
                    $"{indent}  {sensor.Type} | {sensor.Name} = {FormatValue(sensor.Value)} " +
                    $"(mín. {FormatValue(sensor.Min)}, máx. {FormatValue(sensor.Max)})");
            }

            PrintHardware(item.SubHardware, level + 1);
        }
    }

    private static (int Total, int WithValue) CountSensors(IReadOnlyList<HardwareSnapshot> hardware)
    {
        var total = 0;
        var withValue = 0;

        foreach (var item in hardware)
        {
            total += item.Sensors.Count;
            withValue += item.Sensors.Count(sensor => sensor.Value.HasValue);

            var subHardware = CountSensors(item.SubHardware);
            total += subHardware.Total;
            withValue += subHardware.WithValue;
        }

        return (total, withValue);
    }

    private static string FormatValue(float? value) =>
        value.HasValue ? value.Value.ToString("0.###", CultureInfo.InvariantCulture) : "N/D";

    private static bool SaveJson(ProbeSnapshot snapshot, string jsonPath)
    {
        try
        {
            var fullPath = Path.GetFullPath(jsonPath);
            var directory = Path.GetDirectoryName(fullPath);

            if (!string.IsNullOrWhiteSpace(directory))
            {
                Directory.CreateDirectory(directory);
            }

            var json = JsonSerializer.Serialize(snapshot, JsonOptions);
            File.WriteAllText(fullPath, json, new UTF8Encoding(false));
            Console.WriteLine($"JSON guardado en: {fullPath}");
            return true;
        }
        catch (IOException ex)
        {
            Console.Error.WriteLine($"No se pudo guardar el JSON: {ex.Message}");
            return false;
        }
        catch (UnauthorizedAccessException ex)
        {
            Console.Error.WriteLine($"No se pudo guardar el JSON: {ex.Message}");
            return false;
        }
    }

    internal static bool TryParseArguments(string[] args, out string? jsonPath, out string? error)
    {
        jsonPath = null;
        error = null;

        for (var index = 0; index < args.Length; index++)
        {
            if (args[index] == "--json")
            {
                if (index + 1 >= args.Length)
                {
                    error = "Falta la ruta después de --json.";
                    return false;
                }

                jsonPath = args[++index];
                continue;
            }

            error = $"Argumento no reconocido: {args[index]}";
            return false;
        }

        return true;
    }
}
