namespace ControlPc.DesktopAgent.Alerts;

internal sealed record AlertRuleOptions
{
    public string Id { get; init; } = string.Empty;

    public string Name { get; init; } = string.Empty;

    public string SensorId { get; init; } = string.Empty;

    public AlertComparison Comparison { get; init; } = AlertComparison.Above;

    public double Threshold { get; init; }

    public int DurationSeconds { get; init; }

    public double Hysteresis { get; init; }

    public int CooldownSeconds { get; init; }

    public bool Enabled { get; init; } = true;

    public bool IsThresholdCrossed(double value)
    {
        return Comparison == AlertComparison.Above
            ? value >= Threshold
            : value <= Threshold;
    }

    public bool IsRecovered(double value)
    {
        return Comparison == AlertComparison.Above
            ? value < Threshold - Hysteresis
            : value > Threshold + Hysteresis;
    }
}

internal sealed record AlertQuietHours(
    TimeOnly Start,
    TimeOnly End)
{
    public bool IsQuiet(TimeOnly localTime)
    {
        if (Start == End)
        {
            return false;
        }

        return Start < End
            ? localTime >= Start && localTime < End
            : localTime >= Start || localTime < End;
    }
}

internal sealed record AlertOptions
{
    public const int MaxRules = 128;
    public const int MaxRuleIdLength = 64;
    public const int MaxRuleNameLength = 120;
    public const int MaxSensorIdLength = 512;
    public const int MaxSeconds = 7 * 24 * 60 * 60;

    public static AlertOptions Default { get; } = new();

    public bool Enabled { get; init; } = true;

    public AlertQuietHours? QuietHours { get; init; }

    public IReadOnlyList<AlertRuleOptions> Rules { get; init; } = [];

    public AlertOptions Validate()
    {
        if (QuietHours is { } quietHours && quietHours.Start == quietHours.End)
        {
            throw new ArgumentException(
                "Las horas de silencio deben ser distintas. Omite QuietHours para no silenciar alertas.");
        }

        ArgumentNullException.ThrowIfNull(Rules);

        if (Rules.Count > MaxRules)
        {
            throw new ArgumentException($"No se pueden configurar más de {MaxRules} reglas de alerta.");
        }

        var ids = new HashSet<string>(StringComparer.Ordinal);

        for (var index = 0; index < Rules.Count; index++)
        {
            var rule = Rules[index];
            ValidateRule(rule, index, ids);
        }

        return this;
    }

    private static void ValidateRule(
        AlertRuleOptions rule,
        int index,
        HashSet<string> ids)
    {
        if (rule is null)
        {
            throw new ArgumentException($"La regla {index + 1} de alertas no es válida.");
        }

        var position = $"La regla {index + 1}";

        if (string.IsNullOrWhiteSpace(rule.Id)
            || rule.Id.Length > MaxRuleIdLength
            || rule.Id.Any(char.IsControl))
        {
            throw new ArgumentException(
                $"{position} debe tener un Id de entre 1 y {MaxRuleIdLength} caracteres.");
        }

        if (!ids.Add(rule.Id))
        {
            throw new ArgumentException($"El Id de la regla \"{rule.Id}\" está repetido.");
        }

        if (string.IsNullOrWhiteSpace(rule.Name) || rule.Name.Length > MaxRuleNameLength)
        {
            throw new ArgumentException(
                $"{position} debe tener un nombre de entre 1 y {MaxRuleNameLength} caracteres.");
        }

        if (string.IsNullOrWhiteSpace(rule.SensorId) || rule.SensorId.Length > MaxSensorIdLength)
        {
            throw new ArgumentException(
                $"{position} debe indicar un SensorId de entre 1 y {MaxSensorIdLength} caracteres.");
        }

        if (!Enum.IsDefined(rule.Comparison))
        {
            throw new ArgumentException($"{position} tiene una comparación no válida.");
        }

        if (!double.IsFinite(rule.Threshold))
        {
            throw new ArgumentException($"{position} debe tener un umbral numérico finito.");
        }

        if (rule.DurationSeconds is < 0 or > MaxSeconds)
        {
            throw new ArgumentException(
                $"{position} debe tener DurationSeconds entre 0 y {MaxSeconds}.");
        }

        if (!double.IsFinite(rule.Hysteresis) || rule.Hysteresis < 0)
        {
            throw new ArgumentException($"{position} debe tener una histéresis numérica no negativa.");
        }

        if (rule.CooldownSeconds is < 0 or > MaxSeconds)
        {
            throw new ArgumentException(
                $"{position} debe tener CooldownSeconds entre 0 y {MaxSeconds}.");
        }
    }
}
