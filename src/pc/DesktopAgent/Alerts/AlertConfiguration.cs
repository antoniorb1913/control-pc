using System.Globalization;
using System.IO;
using System.Text.Json;

namespace ControlPc.DesktopAgent.Alerts;

internal static class AlertConfiguration
{
    private const string FileName = "appsettings.json";
    private const string SectionName = "Alerts";
    private const string EnabledPropertyName = "Enabled";
    private const string QuietHoursPropertyName = "QuietHours";
    private const string RulesPropertyName = "Rules";
    private const string QuietHoursFormat = "HH:mm";

    public static AlertOptions Load(string baseDirectory)
    {
        ArgumentException.ThrowIfNullOrWhiteSpace(baseDirectory);
        var path = Path.Combine(baseDirectory, FileName);

        if (!File.Exists(path))
        {
            return AlertOptions.Default;
        }

        string json;

        try
        {
            json = File.ReadAllText(path);
        }
        catch (IOException exception)
        {
            throw new InvalidDataException("No se pudo leer appsettings.json.", exception);
        }
        catch (UnauthorizedAccessException exception)
        {
            throw new InvalidDataException("No se pudo leer appsettings.json.", exception);
        }

        JsonDocument document;

        try
        {
            document = JsonDocument.Parse(json);
        }
        catch (JsonException exception)
        {
            throw new InvalidDataException("appsettings.json no contiene un JSON válido.", exception);
        }

        using (document)
        {
            return ReadDocument(document.RootElement);
        }
    }

    private static AlertOptions ReadDocument(JsonElement root)
    {
        if (root.ValueKind != JsonValueKind.Object)
        {
            throw new InvalidDataException("appsettings.json debe contener un objeto en la raíz.");
        }

        if (!root.TryGetProperty(SectionName, out var section)
            || section.ValueKind == JsonValueKind.Null)
        {
            return AlertOptions.Default;
        }

        if (section.ValueKind != JsonValueKind.Object)
        {
            throw new InvalidDataException("La sección Alerts de appsettings.json debe ser un objeto.");
        }

        var options =
            new AlertOptions
            {
                Enabled =
                    ReadOptionalBoolean(
                        section,
                        EnabledPropertyName,
                        defaultValue: true,
                        "Alerts.Enabled"),
                QuietHours = ReadQuietHours(section),
                Rules = ReadRules(section),
            };

        try
        {
            return options.Validate();
        }
        catch (ArgumentException exception)
        {
            throw new InvalidDataException(exception.Message, exception);
        }
    }

    private static AlertQuietHours? ReadQuietHours(JsonElement section)
    {
        if (!TryGetNonNullProperty(section, QuietHoursPropertyName, out var quietHours)
            || quietHours.ValueKind == JsonValueKind.Null)
        {
            return null;
        }

        if (quietHours.ValueKind != JsonValueKind.Object)
        {
            throw new InvalidDataException("Alerts.QuietHours debe ser un objeto.");
        }

        var hasStart = TryReadOptionalString(quietHours, "Start", "Alerts.QuietHours.Start", out var start);
        var hasEnd = TryReadOptionalString(quietHours, "End", "Alerts.QuietHours.End", out var end);

        if (!hasStart && !hasEnd)
        {
            return null;
        }

        if (!hasStart || !hasEnd)
        {
            throw new InvalidDataException(
                "Alerts.QuietHours debe indicar Start y End con formato HH:mm, o ninguno.");
        }

        return new AlertQuietHours(
            ParseQuietTime(start, "Alerts.QuietHours.Start"),
            ParseQuietTime(end, "Alerts.QuietHours.End"));
    }

    private static List<AlertRuleOptions> ReadRules(JsonElement section)
    {
        if (!TryGetNonNullProperty(section, RulesPropertyName, out var rules)
            || rules.ValueKind == JsonValueKind.Null)
        {
            return [];
        }

        if (rules.ValueKind != JsonValueKind.Array)
        {
            throw new InvalidDataException("Alerts.Rules debe ser una lista.");
        }

        var parsed = new List<AlertRuleOptions>();
        var index = 0;

        foreach (var rule in rules.EnumerateArray())
        {
            parsed.Add(ReadRule(rule, index));
            index++;
        }

        return parsed;
    }

    private static AlertRuleOptions ReadRule(JsonElement rule, int index)
    {
        if (rule.ValueKind != JsonValueKind.Object)
        {
            throw new InvalidDataException($"Alerts.Rules[{index}] debe ser un objeto.");
        }

        var path = $"Alerts.Rules[{index}]";

        return new AlertRuleOptions
        {
            Id = ReadRequiredString(rule, "Id", $"{path}.Id"),
            Name = ReadRequiredString(rule, "Name", $"{path}.Name"),
            SensorId = ReadRequiredString(rule, "SensorId", $"{path}.SensorId"),
            Comparison = ReadComparison(rule, $"{path}.Comparison"),
            Threshold = ReadRequiredDouble(rule, "Threshold", $"{path}.Threshold"),
            DurationSeconds =
                ReadOptionalInt(rule, "DurationSeconds", defaultValue: 0, $"{path}.DurationSeconds"),
            Hysteresis = ReadOptionalDouble(rule, "Hysteresis", defaultValue: 0, $"{path}.Hysteresis"),
            CooldownSeconds =
                ReadOptionalInt(rule, "CooldownSeconds", defaultValue: 0, $"{path}.CooldownSeconds"),
            Enabled =
                ReadOptionalBoolean(
                    rule,
                    EnabledPropertyName,
                    defaultValue: true,
                    $"{path}.Enabled"),
        };
    }

    private static AlertComparison ReadComparison(JsonElement rule, string path)
    {
        var value = ReadRequiredString(rule, "Comparison", path);

        return value.ToLowerInvariant() switch
        {
            "above" => AlertComparison.Above,
            "below" => AlertComparison.Below,
            _ => throw new InvalidDataException($"{path} debe ser Above o Below."),
        };
    }

    private static string ReadRequiredString(JsonElement element, string propertyName, string path)
    {
        if (!TryGetNonNullProperty(element, propertyName, out var value))
        {
            throw new InvalidDataException($"{path} es obligatorio.");
        }

        if (value.ValueKind != JsonValueKind.String)
        {
            throw new InvalidDataException($"{path} debe ser texto.");
        }

        return value.GetString()!.Trim();
    }

    private static bool TryReadOptionalString(
        JsonElement element,
        string propertyName,
        string path,
        out string value)
    {
        value = string.Empty;

        if (!TryGetNonNullProperty(element, propertyName, out var property))
        {
            return false;
        }

        if (property.ValueKind != JsonValueKind.String)
        {
            throw new InvalidDataException($"{path} debe ser texto.");
        }

        value = property.GetString()!.Trim();
        return true;
    }

    private static bool ReadOptionalBoolean(
        JsonElement element,
        string propertyName,
        bool defaultValue,
        string path)
    {
        if (!TryGetNonNullProperty(element, propertyName, out var property))
        {
            return defaultValue;
        }

        if (property.ValueKind is not (JsonValueKind.True or JsonValueKind.False))
        {
            throw new InvalidDataException($"{path} debe ser true o false.");
        }

        return property.GetBoolean();
    }

    private static int ReadOptionalInt(
        JsonElement element,
        string propertyName,
        int defaultValue,
        string path)
    {
        if (!TryGetNonNullProperty(element, propertyName, out var property))
        {
            return defaultValue;
        }

        if (property.ValueKind != JsonValueKind.Number || !property.TryGetInt32(out var value))
        {
            throw new InvalidDataException($"{path} debe ser un número entero.");
        }

        return value;
    }

    private static double ReadOptionalDouble(
        JsonElement element,
        string propertyName,
        double defaultValue,
        string path)
    {
        if (!TryGetNonNullProperty(element, propertyName, out var property))
        {
            return defaultValue;
        }

        if (property.ValueKind != JsonValueKind.Number || !property.TryGetDouble(out var value))
        {
            throw new InvalidDataException($"{path} debe ser un número.");
        }

        return value;
    }

    private static double ReadRequiredDouble(JsonElement element, string propertyName, string path)
    {
        if (!TryGetNonNullProperty(element, propertyName, out var property))
        {
            throw new InvalidDataException($"{path} es obligatorio.");
        }

        if (property.ValueKind != JsonValueKind.Number || !property.TryGetDouble(out var value))
        {
            throw new InvalidDataException($"{path} debe ser un número.");
        }

        return value;
    }

    private static bool TryGetNonNullProperty(
        JsonElement element,
        string propertyName,
        out JsonElement value)
    {
        if (element.TryGetProperty(propertyName, out value)
            && value.ValueKind != JsonValueKind.Null)
        {
            return true;
        }

        value = default;
        return false;
    }

    private static TimeOnly ParseQuietTime(string value, string path)
    {
        if (!TimeOnly.TryParseExact(
                value,
                QuietHoursFormat,
                CultureInfo.InvariantCulture,
                DateTimeStyles.None,
                out var time))
        {
            throw new InvalidDataException($"{path} debe tener formato HH:mm.");
        }

        return time;
    }
}
