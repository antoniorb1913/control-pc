using System.IO;
using System.Text.Json;

namespace ControlPc.DesktopAgent.History;

internal static class HistoryConfiguration
{
    private const string FileName = "appsettings.json";
    private const string SectionName = "History";
    private const string RetentionPropertyName = "RetentionDays";

    public static HistoryOptions Load(string baseDirectory)
    {
        ArgumentException.ThrowIfNullOrWhiteSpace(baseDirectory);
        var path = Path.Combine(baseDirectory, FileName);

        if (!File.Exists(path))
        {
            return HistoryOptions.Default;
        }

        try
        {
            using var stream = File.OpenRead(path);
            using var document = JsonDocument.Parse(stream);
            var root = document.RootElement;

            if (!root.TryGetProperty(SectionName, out var section)
                || section.ValueKind == JsonValueKind.Null)
            {
                return HistoryOptions.Default;
            }

            if (section.ValueKind != JsonValueKind.Object)
            {
                throw new InvalidDataException("La sección History de appsettings.json debe ser un objeto.");
            }

            if (!section.TryGetProperty(RetentionPropertyName, out var value)
                || value.ValueKind == JsonValueKind.Null)
            {
                return HistoryOptions.Default;
            }

            if (value.ValueKind != JsonValueKind.Number || !value.TryGetInt32(out var retentionDays))
            {
                throw new InvalidDataException("History.RetentionDays debe ser un número entero.");
            }

            if (retentionDays is < HistoryOptions.MinRetentionDays or > HistoryOptions.MaxRetentionDays)
            {
                throw new InvalidDataException(
                    $"History.RetentionDays debe estar entre {HistoryOptions.MinRetentionDays} y " +
                    $"{HistoryOptions.MaxRetentionDays} días.");
            }

            return new HistoryOptions { RetentionDays = retentionDays };
        }
        catch (JsonException exception)
        {
            throw new InvalidDataException("appsettings.json no contiene un JSON válido.", exception);
        }
        catch (IOException exception)
        {
            throw new InvalidDataException("No se pudo leer appsettings.json.", exception);
        }
        catch (UnauthorizedAccessException exception)
        {
            throw new InvalidDataException("No se pudo leer appsettings.json.", exception);
        }
    }
}
