using System.Diagnostics.CodeAnalysis;
using System.Globalization;
using System.Text;
using System.Text.Json;
using ControlPc.Core;
using ControlPc.Core.Ipc;
using ControlPc.Core.Sensors;

namespace ControlPc.SensorProbe;

internal static class Program
{
    private const string Usage =
        "Uso: ControlPc.SensorProbe [--json <ruta>] [--pipe status|catalog|snapshot]";

    private static readonly JsonSerializerOptions JsonOptions = new() { WriteIndented = true };

    public static async Task<int> Main(string[] args)
    {
        return await RunGuardedAsync(() => RunAsync(args), Console.Error).ConfigureAwait(false);
    }

    [SuppressMessage(
        "Design",
        "CA1031:Do not catch general exception types",
        Justification = "Una herramienta de consola no debe terminar con un diálogo de error de Windows.")]
    internal static async Task<int> RunGuardedAsync(Func<Task<int>> operation, TextWriter error)
    {
        ArgumentNullException.ThrowIfNull(operation);
        ArgumentNullException.ThrowIfNull(error);

        try
        {
            return await operation().ConfigureAwait(false);
        }
        catch (Exception exception)
        {
            error.WriteLine($"Error inesperado de SensorProbe: {exception.Message}");
            return 6;
        }
    }

    private static async Task<int> RunAsync(string[] args)
    {
        if (!TryParseArguments(args, out var jsonPath, out var pipeCommand, out var argumentError))
        {
            Console.Error.WriteLine(argumentError);
            Console.Error.WriteLine(Usage);
            return 2;
        }

        Console.OutputEncoding = Encoding.UTF8;

        if (pipeCommand is not null)
        {
            return await QueryServiceAsync(pipeCommand).ConfigureAwait(false);
        }

        var snapshot = SensorInventoryCollector.Collect();
        PrintSnapshot(snapshot);

        if (jsonPath is not null)
        {
            return SaveJson(snapshot, jsonPath) ? 0 : 3;
        }

        return snapshot.Hardware.Count > 0 ? 0 : 1;
    }

    private static async Task<int> QueryServiceAsync(string command)
    {
        try
        {
            await using var client = new SensorPipeClient();
            using var timeout = new CancellationTokenSource(TimeSpan.FromSeconds(10));
            await client.ConnectAsync(timeout.Token).ConfigureAwait(false);

            return command switch
            {
                "status" => await PrintPipeStatusAsync(client, timeout.Token).ConfigureAwait(false),
                "catalog" => await PrintPipeCatalogAsync(client, timeout.Token).ConfigureAwait(false),
                "snapshot" => await PrintPipeSnapshotAsync(client, timeout.Token).ConfigureAwait(false),
                _ => 2,
            };
        }
        catch (OperationCanceledException)
        {
            Console.Error.WriteLine(
                "No se pudo consultar el servicio de sensores a tiempo. Comprueba que esté iniciado.");
            return 4;
        }
        catch (UnauthorizedAccessException)
        {
            Console.Error.WriteLine(
                "No se pudo acceder al canal local del servicio de sensores. " +
                "Ejecuta SensorProbe en la misma sesión de consola que Control PC.");
            return 4;
        }
        catch (SensorPipeException exception)
        {
            Console.Error.WriteLine(
                $"El servicio de sensores devolvió un error ({exception.Code}): {exception.Message}");
            return 5;
        }
        catch (InvalidDataException exception)
        {
            Console.Error.WriteLine($"La respuesta del servicio de sensores no es válida: {exception.Message}");
            return 5;
        }
        catch (IOException exception)
        {
            Console.Error.WriteLine($"No se pudo consultar el servicio de sensores: {exception.Message}");
            return 4;
        }
    }

    private static async Task<int> PrintPipeStatusAsync(SensorPipeClient client, CancellationToken cancellationToken)
    {
        var status = await client.GetStatusAsync(cancellationToken).ConfigureAwait(false);

        Console.WriteLine("Estado del servicio de sensores");
        Console.WriteLine($"Servicio: {status.ServiceName}");
        Console.WriteLine($"Fuente: {status.SourceName}");
        Console.WriteLine($"Administrador: {FormatBool(status.IsAdministrator)}");
        Console.WriteLine(
            status.IsPawnIoInstalled
                ? $"PawnIO: instalado ({status.PawnIoVersion ?? "versión desconocida"})"
                : "PawnIO: no instalado");
        Console.WriteLine($"Muestreo: {status.SampleIntervalMilliseconds} ms");
        Console.WriteLine($"Inicializado: {FormatBool(status.IsInitialized)}");
        Console.WriteLine($"Sensores: {status.SensorCount}");
        Console.WriteLine($"Último intento: {FormatDate(status.LastAttemptAtUtc)}");
        Console.WriteLine($"Última lectura correcta: {FormatDate(status.LastSuccessAtUtc)}");

        if (status.LastError is not null)
        {
            Console.WriteLine($"Último error: {status.LastError}");
        }

        return 0;
    }

    private static async Task<int> PrintPipeCatalogAsync(SensorPipeClient client, CancellationToken cancellationToken)
    {
        var catalog = await client.GetCatalogAsync(cancellationToken).ConfigureAwait(false);

        Console.WriteLine($"Sensores: {catalog.Sensors.Count}");
        Console.WriteLine("Grupos:");

        foreach (var group in catalog.Sensors
                     .GroupBy(sensor => sensor.HardwareGroup, StringComparer.Ordinal)
                     .OrderBy(group => group.Key, StringComparer.Ordinal))
        {
            Console.WriteLine($"  {group.Key}: {group.Count()}");
        }

        return 0;
    }

    private static async Task<int> PrintPipeSnapshotAsync(SensorPipeClient client, CancellationToken cancellationToken)
    {
        var catalog = await client.GetCatalogAsync(cancellationToken).ConfigureAwait(false);
        var snapshot = await client.GetSnapshotAsync(cancellationToken).ConfigureAwait(false);
        var readingsById = snapshot.Readings.ToDictionary(reading => reading.Id, StringComparer.Ordinal);

        var ok = snapshot.Readings.Count(reading => reading.State == SensorState.Ok);
        var noDisponible = snapshot.Readings.Count(reading => reading.State == SensorState.NoDisponible);
        var obsoleto = snapshot.Readings.Count(reading => reading.State == SensorState.Obsoleto);
        var error = snapshot.Readings.Count(reading => reading.State == SensorState.Error);

        Console.WriteLine($"Última lectura correcta: {FormatDate(snapshot.LastSuccessAtUtc)}");
        Console.WriteLine($"Lecturas: {snapshot.Readings.Count}");
        Console.WriteLine(
            $"Estados: ok={ok}, no_disponible={noDisponible}, obsoleto={obsoleto}, error={error}");
        Console.WriteLine("Temperaturas y ventiladores:");

        var printed = false;

        foreach (var descriptor in catalog.Sensors
                     .Where(sensor => sensor.SensorType is "temperature" or "fan")
                     .OrderBy(sensor => sensor.HardwareGroup, StringComparer.Ordinal)
                     .ThenBy(sensor => sensor.HardwareName, StringComparer.Ordinal)
                     .ThenBy(sensor => sensor.Name, StringComparer.Ordinal))
        {
            if (!readingsById.TryGetValue(descriptor.Id, out var reading) ||
                reading.State != SensorState.Ok ||
                reading.Value is null)
            {
                continue;
            }

            var unit = descriptor.SensorType == "fan" ? "RPM" : "°C";
            Console.WriteLine(
                $"  [{descriptor.HardwareGroup}] {descriptor.HardwareName} · {descriptor.Name} = " +
                $"{reading.Value.Value.ToString("0.###", CultureInfo.InvariantCulture)} {unit}");
            printed = true;
        }

        if (!printed)
        {
            Console.WriteLine("  (sin lecturas disponibles)");
        }

        return 0;
    }

    private static string FormatBool(bool value) => value ? "sí" : "no";

    private static string FormatDate(DateTimeOffset? value) =>
        value.HasValue ? value.Value.ToString("O", CultureInfo.InvariantCulture) : "N/D";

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

    internal static bool TryParseArguments(
        string[] args,
        out string? jsonPath,
        out string? pipeCommand,
        out string? error)
    {
        jsonPath = null;
        pipeCommand = null;
        error = null;

        for (var index = 0; index < args.Length; index++)
        {
            switch (args[index])
            {
                case "--json":
                    if (index + 1 >= args.Length)
                    {
                        error = "Falta la ruta después de --json.";
                        return false;
                    }

                    if (pipeCommand is not null)
                    {
                        error = "No se puede combinar --json con --pipe.";
                        return false;
                    }

                    jsonPath = args[++index];
                    break;

                case "--pipe":
                    if (index + 1 >= args.Length)
                    {
                        error = "Falta el comando después de --pipe.";
                        return false;
                    }

                    var candidate = args[++index];

                    if (candidate is not ("status" or "catalog" or "snapshot"))
                    {
                        error = $"Comando de pipe no reconocido: {candidate}";
                        return false;
                    }

                    if (pipeCommand is not null)
                    {
                        error = "Solo se puede indicar un comando --pipe.";
                        return false;
                    }

                    if (jsonPath is not null)
                    {
                        error = "No se puede combinar --json con --pipe.";
                        return false;
                    }

                    pipeCommand = candidate;
                    break;

                default:
                    error = $"Argumento no reconocido: {args[index]}";
                    return false;
            }
        }

        return true;
    }
}
