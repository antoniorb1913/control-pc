using ControlPc.DesktopAgent.Alerts;
using Microsoft.Data.Sqlite;

namespace ControlPc.DesktopAgent.Storage;

internal sealed partial class AgentStorage
{
    public async Task SaveAlertEventsAsync(
        IReadOnlyCollection<AlertEvent> events,
        CancellationToken cancellationToken)
    {
        ArgumentNullException.ThrowIfNull(events);

        if (events.Count == 0)
        {
            return;
        }

        await using var connection = await OpenAsync(cancellationToken).ConfigureAwait(false);
        await using var transaction =
            (SqliteTransaction)await connection.BeginTransactionAsync(cancellationToken).ConfigureAwait(false);
        await using var command = connection.CreateCommand();
        command.Transaction = transaction;
        command.CommandText = """
            INSERT INTO alert_events (
                rule_id,
                rule_name,
                sensor_id,
                event_kind,
                comparison,
                threshold_value,
                value,
                occurred_at_utc,
                quiet_hours)
            VALUES (
                $ruleId,
                $ruleName,
                $sensorId,
                $eventKind,
                $comparison,
                $thresholdValue,
                $value,
                $occurredAtUtc,
                $quietHours);
            """;
        var ruleIdParameter = command.Parameters.Add("$ruleId", SqliteType.Text);
        var ruleNameParameter = command.Parameters.Add("$ruleName", SqliteType.Text);
        var sensorIdParameter = command.Parameters.Add("$sensorId", SqliteType.Text);
        var eventKindParameter = command.Parameters.Add("$eventKind", SqliteType.Text);
        var comparisonParameter = command.Parameters.Add("$comparison", SqliteType.Text);
        var thresholdParameter = command.Parameters.Add("$thresholdValue", SqliteType.Real);
        var valueParameter = command.Parameters.Add("$value", SqliteType.Real);
        var occurredAtParameter = command.Parameters.Add("$occurredAtUtc", SqliteType.Integer);
        var quietHoursParameter = command.Parameters.Add("$quietHours", SqliteType.Integer);

        foreach (var alertEvent in events)
        {
            ValidateAlertEvent(alertEvent);
            ruleIdParameter.Value = alertEvent.RuleId;
            ruleNameParameter.Value = alertEvent.RuleName;
            sensorIdParameter.Value = alertEvent.SensorId;
            eventKindParameter.Value = alertEvent.Kind.ToString();
            comparisonParameter.Value = alertEvent.Comparison.ToString();
            thresholdParameter.Value = alertEvent.Threshold;
            valueParameter.Value = alertEvent.Value;
            occurredAtParameter.Value = alertEvent.OccurredAtUtc.ToUnixTimeSeconds();
            quietHoursParameter.Value = alertEvent.QuietHours ? 1 : 0;
            await command.ExecuteNonQueryAsync(cancellationToken).ConfigureAwait(false);
        }

        await transaction.CommitAsync(cancellationToken).ConfigureAwait(false);
    }

    public async Task<IReadOnlyList<AlertEvent>> ReadAlertEventsAsync(
        long afterId,
        int limit,
        CancellationToken cancellationToken)
    {
        if (afterId < 0)
        {
            throw new ArgumentOutOfRangeException(nameof(afterId), afterId, "El identificador debe ser no negativo.");
        }

        if (limit < 1)
        {
            throw new ArgumentOutOfRangeException(nameof(limit), limit, "El límite debe ser positivo.");
        }

        var events = new List<AlertEvent>();
        await using var connection = await OpenAsync(cancellationToken).ConfigureAwait(false);
        await using var command = connection.CreateCommand();
        command.CommandText = """
            SELECT
                id,
                rule_id,
                rule_name,
                sensor_id,
                event_kind,
                comparison,
                threshold_value,
                value,
                occurred_at_utc,
                quiet_hours
            FROM alert_events
            WHERE id > $afterId
            ORDER BY id
            LIMIT $limit;
            """;
        command.Parameters.AddWithValue("$afterId", afterId);
        command.Parameters.AddWithValue("$limit", limit);

        await using var reader = await command.ExecuteReaderAsync(cancellationToken).ConfigureAwait(false);

        while (await reader.ReadAsync(cancellationToken).ConfigureAwait(false))
        {
            events.Add(
                new AlertEvent(
                    Id: reader.GetInt64(0),
                    RuleId: reader.GetString(1),
                    RuleName: reader.GetString(2),
                    SensorId: reader.GetString(3),
                    Kind: ParseEventKind(reader.GetString(4)),
                    Comparison: ParseComparison(reader.GetString(5)),
                    Threshold: reader.GetDouble(6),
                    Value: reader.GetDouble(7),
                    OccurredAtUtc: DateTimeOffset.FromUnixTimeSeconds(reader.GetInt64(8)),
                    QuietHours: reader.GetInt64(9) != 0));
        }

        return events;
    }

    public async Task<long> GetLatestAlertEventIdAsync(CancellationToken cancellationToken)
    {
        await using var connection = await OpenAsync(cancellationToken).ConfigureAwait(false);
        await using var command = connection.CreateCommand();
        command.CommandText = "SELECT COALESCE(MAX(id), 0) FROM alert_events;";
        var value = await command.ExecuteScalarAsync(cancellationToken).ConfigureAwait(false);
        return Convert.ToInt64(value, System.Globalization.CultureInfo.InvariantCulture);
    }

    private static async Task ApplyVersion3Async(
        SqliteConnection connection,
        SqliteTransaction transaction,
        CancellationToken cancellationToken)
    {
        await using var command = connection.CreateCommand();
        command.Transaction = transaction;
        command.CommandText = """
            CREATE TABLE alert_events (
                id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
                rule_id TEXT NOT NULL,
                rule_name TEXT NOT NULL,
                sensor_id TEXT NOT NULL,
                event_kind TEXT NOT NULL,
                comparison TEXT NOT NULL,
                threshold_value REAL NOT NULL,
                value REAL NOT NULL,
                occurred_at_utc INTEGER NOT NULL,
                quiet_hours INTEGER NOT NULL
            );
            """;
        await command.ExecuteNonQueryAsync(cancellationToken).ConfigureAwait(false);
    }

    private static void ValidateAlertEvent(AlertEvent alertEvent)
    {
        if (alertEvent is null
            || string.IsNullOrWhiteSpace(alertEvent.RuleId)
            || alertEvent.RuleId.Length > AlertOptions.MaxRuleIdLength
            || string.IsNullOrWhiteSpace(alertEvent.RuleName)
            || alertEvent.RuleName.Length > AlertOptions.MaxRuleNameLength
            || string.IsNullOrWhiteSpace(alertEvent.SensorId)
            || alertEvent.SensorId.Length > AlertOptions.MaxSensorIdLength
            || !Enum.IsDefined(alertEvent.Kind)
            || !Enum.IsDefined(alertEvent.Comparison)
            || !double.IsFinite(alertEvent.Threshold)
            || !double.IsFinite(alertEvent.Value))
        {
            throw new ArgumentException("El evento de alerta no es válido.", nameof(alertEvent));
        }
    }

    private static AlertEventKind ParseEventKind(string value)
    {
        return Enum.Parse<AlertEventKind>(value, ignoreCase: false);
    }

    private static AlertComparison ParseComparison(string value)
    {
        return Enum.Parse<AlertComparison>(value, ignoreCase: false);
    }
}
