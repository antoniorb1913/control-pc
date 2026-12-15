using System.Diagnostics.CodeAnalysis;
using ControlPc.Core;
using ControlPc.Core.Sensors;

namespace ControlPc.SensorService.Sensors;

internal sealed partial class SensorRuntime
{
    private readonly ISensorSource _source;
    private readonly SensorServiceOptions _options;
    private readonly ILogger<SensorRuntime> _logger;
    private readonly object _gate = new();
    private Dictionary<string, SensorRecord> _readings = new(StringComparer.Ordinal);
    private DateTimeOffset? _lastAttemptAtUtc;
    private DateTimeOffset? _lastSuccessAtUtc;
    private string? _lastError;
    private string? _lastLoggedError;
    private bool _isInitialized;

    public SensorRuntime(
        ISensorSource source,
        SensorServiceOptions options,
        ILogger<SensorRuntime> logger)
    {
        _source = source;
        _options = options.Validate();
        _logger = logger;
    }

    [SuppressMessage(
        "Design",
        "CA1031:Do not catch general exception types",
        Justification = "Un fallo de la fuente no debe detener el servicio de sensores.")]
    public async Task RefreshAsync(CancellationToken cancellationToken)
    {
        IReadOnlyList<SensorObservation> observations;

        try
        {
            observations = await _source.ReadAsync(cancellationToken).ConfigureAwait(false);
        }
        catch (OperationCanceledException) when (cancellationToken.IsCancellationRequested)
        {
            throw;
        }
        catch (Exception exception)
        {
            MarkReadFailed(exception);
            return;
        }

        ApplyObservations(observations);
    }

    public SensorCatalog GetCatalog()
    {
        lock (_gate)
        {
            return new SensorCatalog(
                GetOrderedReadings().Select(reading => reading.Descriptor).ToArray());
        }
    }

    public SensorSnapshot GetSnapshot()
    {
        lock (_gate)
        {
            return new SensorSnapshot(
                _lastSuccessAtUtc,
                GetOrderedReadings()
                    .Select(reading => new SensorReading(
                        reading.Descriptor.Id,
                        reading.Value,
                        reading.State,
                        reading.ObservedAtUtc))
                    .ToArray());
        }
    }

    public SensorServiceStatus GetStatus()
    {
        var sourceInfo = _source.Info;

        lock (_gate)
        {
            return new SensorServiceStatus(
                ProductInfo.ServiceName,
                sourceInfo.Name,
                sourceInfo.IsAdministrator,
                sourceInfo.IsPawnIoInstalled,
                sourceInfo.PawnIoVersion,
                _options.SampleIntervalMilliseconds,
                _isInitialized,
                _readings.Count,
                _lastAttemptAtUtc,
                _lastSuccessAtUtc,
                _lastError);
        }
    }

    private void MarkReadFailed(Exception exception)
    {
        var now = DateTimeOffset.UtcNow;
        var error = $"{exception.GetType().Name}: {exception.Message}";
        Exception? logException = null;

        lock (_gate)
        {
            _lastAttemptAtUtc = now;
            _lastError = error;
            _readings = _readings.ToDictionary(
                pair => pair.Key,
                pair => pair.Value with { State = SensorState.Error },
                StringComparer.Ordinal);

            if (!string.Equals(_lastLoggedError, error, StringComparison.Ordinal))
            {
                _lastLoggedError = error;
                logException = exception;
            }
        }

        if (logException is not null)
        {
            LogReadFailed(_logger, error, logException);
        }
    }

    private void ApplyObservations(IReadOnlyList<SensorObservation> observations)
    {
        var now = DateTimeOffset.UtcNow;
        var recovered = false;
        var updatedReadings = new Dictionary<string, SensorRecord>(StringComparer.Ordinal);

        lock (_gate)
        {
            foreach (var observation in observations)
            {
                _readings.TryGetValue(observation.Descriptor.Id, out var previous);
                var value = Normalize(observation.Value);
                SensorState state;
                float? readingValue;
                DateTimeOffset? observedAtUtc;

                if (observation.State == SensorObservationState.Error)
                {
                    state = SensorState.Error;
                    readingValue = previous?.Value;
                    observedAtUtc = previous?.ObservedAtUtc;
                }
                else if (observation.State == SensorObservationState.Ok && value.HasValue)
                {
                    state = SensorState.Ok;
                    readingValue = value;
                    observedAtUtc = now;
                }
                else if (previous?.Value is not null)
                {
                    state = SensorState.Obsoleto;
                    readingValue = previous.Value;
                    observedAtUtc = previous.ObservedAtUtc;
                }
                else
                {
                    state = SensorState.NoDisponible;
                    readingValue = null;
                    observedAtUtc = null;
                }

                updatedReadings[observation.Descriptor.Id] = new SensorRecord(
                    observation.Descriptor,
                    readingValue,
                    state,
                    observedAtUtc);
            }

            if (_lastLoggedError is not null)
            {
                recovered = true;
            }

            _readings = updatedReadings;
            _lastAttemptAtUtc = now;
            _lastSuccessAtUtc = now;
            _lastError = null;
            _lastLoggedError = null;
            _isInitialized = true;
        }

        if (recovered)
        {
            LogReadRecovered(_logger);
        }
    }

    private List<SensorRecord> GetOrderedReadings()
    {
        return _readings.Values
            .OrderBy(reading => reading.Descriptor.HardwareGroup, StringComparer.Ordinal)
            .ThenBy(reading => reading.Descriptor.HardwareName, StringComparer.Ordinal)
            .ThenBy(reading => reading.Descriptor.HardwareId, StringComparer.Ordinal)
            .ThenBy(reading => reading.Descriptor.SensorType, StringComparer.Ordinal)
            .ThenBy(reading => reading.Descriptor.Name, StringComparer.Ordinal)
            .ThenBy(reading => reading.Descriptor.Id, StringComparer.Ordinal)
            .ToList();
    }

    private static float? Normalize(float? value) =>
        value is float number && !float.IsFinite(number) ? null : value;

    private sealed record SensorRecord(
        SensorDescriptor Descriptor,
        float? Value,
        SensorState State,
        DateTimeOffset? ObservedAtUtc);

    [LoggerMessage(
        EventId = 2001,
        Level = LogLevel.Warning,
        Message = "No se pudieron leer los sensores: {Error}")]
    private static partial void LogReadFailed(ILogger logger, string error, Exception exception);

    [LoggerMessage(
        EventId = 2002,
        Level = LogLevel.Information,
        Message = "La lectura de sensores se ha recuperado tras un error.")]
    private static partial void LogReadRecovered(ILogger logger);
}
