using System.Diagnostics;
using ControlPc.DesktopAgent.Storage;
using ControlPc.DesktopAgent.Telemetry;

namespace ControlPc.DesktopAgent.Alerts;

internal sealed class AlertEngine : ITelemetrySampleRecorder, IAsyncDisposable
{
    private const string EventWriteError = "No se pudieron guardar los eventos de alerta.";
    private readonly AgentStorage _storage;
    private readonly AlertOptions _options;
    private readonly TimeZoneInfo _localTimeZone;
    private readonly SemaphoreSlim _gate = new(1, 1);
    private readonly Dictionary<string, AlertRuleState> _states = new(StringComparer.Ordinal);
    private readonly List<AlertEvent> _pendingEvents = [];
    private bool _disposed;

    public AlertEngine(
        AgentStorage storage,
        AlertOptions? options = null,
        TimeProvider? timeProvider = null,
        TimeZoneInfo? localTimeZone = null)
    {
        ArgumentNullException.ThrowIfNull(storage);
        _storage = storage;
        _options = (options ?? AlertOptions.Default).Validate();
        _localTimeZone = localTimeZone ?? (timeProvider ?? TimeProvider.System).LocalTimeZone;

        foreach (var rule in _options.Rules)
        {
            _states[rule.Id] = new AlertRuleState();
        }
    }

    public ValueTask RecordAsync(TelemetrySample sample, CancellationToken cancellationToken)
    {
        ArgumentNullException.ThrowIfNull(sample);

        if (!_options.Enabled || _options.Rules.Count == 0)
        {
            return ValueTask.CompletedTask;
        }

        return RecordCoreAsync(sample, cancellationToken);
    }

    public async ValueTask DisposeAsync()
    {
        await _gate.WaitAsync().ConfigureAwait(false);

        try
        {
            if (_disposed)
            {
                return;
            }

            try
            {
                await PersistPendingLockedAsync(CancellationToken.None).ConfigureAwait(false);
            }
            catch (Exception exception)
            {
                Trace.TraceError($"No se pudieron guardar los eventos de alerta al detener el agente: {exception}");
            }

            _disposed = true;
        }
        finally
        {
            _gate.Release();
            _gate.Dispose();
        }
    }

    private async ValueTask RecordCoreAsync(TelemetrySample sample, CancellationToken cancellationToken)
    {
        var values = TelemetrySeriesValues.Map(sample);
        await _gate.WaitAsync(cancellationToken).ConfigureAwait(false);

        try
        {
            if (_disposed)
            {
                return;
            }

            EvaluateLocked(sample, values);
            await PersistPendingLockedAsync(cancellationToken).ConfigureAwait(false);
        }
        finally
        {
            _gate.Release();
        }
    }

    private void EvaluateLocked(
        TelemetrySample sample,
        Dictionary<string, double> values)
    {
        var quietHours = IsQuiet(sample.CapturedAtUtc);

        foreach (var rule in _options.Rules)
        {
            if (!rule.Enabled)
            {
                continue;
            }

            var state = _states[rule.Id];

            if (!values.TryGetValue(rule.SensorId, out var value) || !double.IsFinite(value))
            {
                state.ConditionSinceUtc = null;
                continue;
            }

            if (state.Active)
            {
                if (rule.IsRecovered(value))
                {
                    state.Active = false;
                    state.ConditionSinceUtc = null;
                    AddEventLocked(rule, AlertEventKind.Cleared, value, sample, quietHours);
                }

                continue;
            }

            if (!rule.IsThresholdCrossed(value))
            {
                state.ConditionSinceUtc = null;
                continue;
            }

            var conditionSinceUtc = state.ConditionSinceUtc ?? sample.CapturedAtUtc;
            state.ConditionSinceUtc = conditionSinceUtc;

            if (sample.CapturedAtUtc - conditionSinceUtc < TimeSpan.FromSeconds(rule.DurationSeconds))
            {
                continue;
            }

            if (state.LastRaisedAtUtc is { } lastRaisedAtUtc
                && sample.CapturedAtUtc - lastRaisedAtUtc < TimeSpan.FromSeconds(rule.CooldownSeconds))
            {
                continue;
            }

            state.Active = true;
            state.ConditionSinceUtc = null;
            state.LastRaisedAtUtc = sample.CapturedAtUtc;
            AddEventLocked(rule, AlertEventKind.Raised, value, sample, quietHours);
        }
    }

    private async ValueTask PersistPendingLockedAsync(CancellationToken cancellationToken)
    {
        if (_pendingEvents.Count == 0)
        {
            return;
        }

        try
        {
            await _storage.SaveAlertEventsAsync(_pendingEvents, cancellationToken).ConfigureAwait(false);
            _pendingEvents.Clear();
        }
        catch (OperationCanceledException) when (cancellationToken.IsCancellationRequested)
        {
            throw;
        }
        catch (Exception exception)
        {
            Trace.TraceError($"{EventWriteError} Se reintentará con la siguiente muestra: {exception}");
        }
    }

    private void AddEventLocked(
        AlertRuleOptions rule,
        AlertEventKind kind,
        double value,
        TelemetrySample sample,
        bool quietHours)
    {
        _pendingEvents.Add(
            new AlertEvent(
                Id: 0,
                RuleId: rule.Id,
                RuleName: rule.Name,
                SensorId: rule.SensorId,
                Kind: kind,
                Comparison: rule.Comparison,
                Threshold: rule.Threshold,
                Value: value,
                OccurredAtUtc: sample.CapturedAtUtc,
                QuietHours: quietHours));
    }

    private bool IsQuiet(DateTimeOffset capturedAtUtc)
    {
        if (_options.QuietHours is not { } quietHours)
        {
            return false;
        }

        var localTime = TimeZoneInfo.ConvertTime(capturedAtUtc, _localTimeZone);
        return quietHours.IsQuiet(TimeOnly.FromDateTime(localTime.DateTime));
    }

    private sealed class AlertRuleState
    {
        public bool Active { get; set; }

        public DateTimeOffset? ConditionSinceUtc { get; set; }

        public DateTimeOffset? LastRaisedAtUtc { get; set; }
    }
}
