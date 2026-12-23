using ControlPc.Protocol.V1;
using CoreSensors = global::ControlPc.Core.Sensors;

namespace ControlPc.DesktopAgent.Telemetry;

internal sealed class TelemetryHub : IAsyncDisposable
{
    private const string InitialStatusMessage = "Iniciando la telemetría.";
    private const string InitialVolumesMessage = "Comprobando las unidades lógicas.";
    private const string SensorServiceUnavailableMessage =
        "El servicio de sensores no está disponible. Se reintentará automáticamente.";
    private const string VolumesUnavailableMessage = "No se pudieron leer las unidades lógicas del PC.";
    private const string InternalErrorMessage =
        "Error interno de la telemetría. Se reintentará automáticamente.";

    private readonly object _gate = new();
    private readonly ITelemetrySource _source;
    private readonly ILogicalVolumeSource _volumeSource;
    private readonly ITelemetrySampleRecorder? _sampleRecorder;
    private readonly TimeProvider _timeProvider;
    private readonly TimeSpan _sampleInterval;
    private readonly List<TelemetrySession> _sessions = new();

    private CoreSensors.SensorCatalog _catalog = new([]);
    private Dictionary<string, CoreSensors.SensorDescriptor> _descriptors =
        new Dictionary<string, CoreSensors.SensorDescriptor>(StringComparer.Ordinal);
    private Dictionary<string, CoreSensors.SensorReading> _readings =
        new Dictionary<string, CoreSensors.SensorReading>(StringComparer.Ordinal);
    private IReadOnlyList<LogicalVolumeReading> _volumes = [];
    private TelemetryAvailability _availability = TelemetryAvailability.Starting;
    private string _statusMessage = InitialStatusMessage;
    private bool _volumesAvailable;
    private string _volumesMessage = InitialVolumesMessage;
    private ulong _sequence;
    private DateTimeOffset? _lastSuccessAtUtc;
    private CancellationTokenSource? _pumpCts;
    private Task? _pumpTask;
    private bool _disposed;

    public TelemetryHub(
        ITelemetrySource source,
        ILogicalVolumeSource volumeSource,
        TimeProvider? timeProvider = null,
        TimeSpan? sampleInterval = null,
        ITelemetrySampleRecorder? sampleRecorder = null)
    {
        ArgumentNullException.ThrowIfNull(source);
        ArgumentNullException.ThrowIfNull(volumeSource);

        var interval = sampleInterval
            ?? TimeSpan.FromMilliseconds(AgentDefaults.TelemetrySampleIntervalMilliseconds);

        if (interval <= TimeSpan.Zero)
        {
            throw new ArgumentOutOfRangeException(
                nameof(sampleInterval),
                sampleInterval,
                "El intervalo de muestreo debe ser positivo.");
        }

        _source = source;
        _volumeSource = volumeSource;
        _sampleRecorder = sampleRecorder;
        _timeProvider = timeProvider ?? TimeProvider.System;
        _sampleInterval = interval;
    }

    public void StartSampling()
    {
        lock (_gate)
        {
            ObjectDisposedException.ThrowIf(_disposed, this);
            EnsurePumpStartedLocked();
        }
    }

    public TelemetrySession ConnectClient(string deviceId)
    {
        ArgumentException.ThrowIfNullOrWhiteSpace(deviceId);

        lock (_gate)
        {
            ObjectDisposedException.ThrowIf(_disposed, this);

            var session = new TelemetrySession(this, deviceId);
            _sessions.Add(session);
            EnqueueLocked(session, TelemetryProtocolMapper.CreateHello(_sampleInterval));
            EnqueueSnapshotLocked(session, _sequence, _timeProvider.GetUtcNow());
            EnsurePumpStartedLocked();
            return session;
        }
    }

    public async ValueTask DisposeAsync()
    {
        CancellationTokenSource? pumpCts;
        Task? pumpTask;

        lock (_gate)
        {
            if (_disposed)
            {
                return;
            }

            _disposed = true;
            pumpCts = _pumpCts;
            pumpTask = _pumpTask;
            _pumpCts = null;
            _pumpTask = null;

            foreach (var session in _sessions)
            {
                session.Complete();
            }

            _sessions.Clear();
        }

        pumpCts?.Cancel();

        if (pumpTask is not null)
        {
            try
            {
                await pumpTask.ConfigureAwait(false);
            }
            catch (OperationCanceledException)
            {
                // La cancelación es el cierre normal del hub.
            }
        }

        pumpCts?.Dispose();
        await _source.DisposeAsync().ConfigureAwait(false);
    }

    public void CloseActiveConnections()
    {
        lock (_gate)
        {
            if (_disposed)
            {
                return;
            }

            foreach (var session in _sessions)
            {
                session.Complete();
            }
        }
    }

    internal void UpdateSubscription(TelemetrySession session, TelemetrySubscription subscription)
    {
        lock (_gate)
        {
            if (_disposed || !_sessions.Contains(session))
            {
                return;
            }

            session.Subscription = subscription;

            if (!EnqueueLocked(session, TelemetryProtocolMapper.CreateSubscribed(subscription)))
            {
                return;
            }

            EnqueueSnapshotLocked(session, _sequence, _timeProvider.GetUtcNow());
        }
    }

    internal void RequestSnapshot(TelemetrySession session)
    {
        lock (_gate)
        {
            if (_disposed || !_sessions.Contains(session))
            {
                return;
            }

            EnqueueSnapshotLocked(session, _sequence, _timeProvider.GetUtcNow());
        }
    }

    internal void SendError(TelemetrySession session, string code, string message)
    {
        lock (_gate)
        {
            if (_disposed)
            {
                return;
            }

            EnqueueLocked(session, TelemetryProtocolMapper.CreateError(code, message));
        }
    }

    internal void Disconnect(TelemetrySession session)
    {
        lock (_gate)
        {
            _sessions.Remove(session);
            session.Complete();
        }
    }

    public void DisconnectDevice(string deviceId)
    {
        ArgumentException.ThrowIfNullOrWhiteSpace(deviceId);

        lock (_gate)
        {
            for (var index = _sessions.Count - 1; index >= 0; index--)
            {
                var session = _sessions[index];

                if (!string.Equals(session.DeviceId, deviceId, StringComparison.Ordinal))
                {
                    continue;
                }

                _sessions.RemoveAt(index);
                session.Abort();
            }
        }
    }

    private void EnsurePumpStartedLocked()
    {
        if (_pumpTask is not null)
        {
            return;
        }

        _pumpCts = new CancellationTokenSource();
        var cancellationToken = _pumpCts.Token;
        _pumpTask = Task.Run(() => PumpAsync(cancellationToken));
    }

    private async Task PumpAsync(CancellationToken cancellationToken)
    {
        try
        {
            while (true)
            {
                cancellationToken.ThrowIfCancellationRequested();

                try
                {
                    await SampleOnceAsync(cancellationToken).ConfigureAwait(false);
                }
                catch (OperationCanceledException) when (cancellationToken.IsCancellationRequested)
                {
                    break;
                }
                catch (Exception)
                {
                    PublishUnavailable(InternalErrorMessage);
                }

                await Task.Delay(_sampleInterval, cancellationToken).ConfigureAwait(false);
            }
        }
        catch (OperationCanceledException) when (cancellationToken.IsCancellationRequested)
        {
            // La cancelación es el cierre normal del hub.
        }
    }

    private async Task SampleOnceAsync(CancellationToken cancellationToken)
    {
        TelemetrySourceSample sample;

        try
        {
            sample = await _source.ReadAsync(cancellationToken).ConfigureAwait(false);
        }
        catch (OperationCanceledException) when (cancellationToken.IsCancellationRequested)
        {
            throw;
        }
        catch (Exception)
        {
            PublishUnavailable(SensorServiceUnavailableMessage);
            return;
        }

        IReadOnlyList<LogicalVolumeReading> volumes = [];
        var volumesAvailable = true;
        var volumesMessage = string.Empty;

        try
        {
            var discovered = await _volumeSource.ReadAsync(cancellationToken).ConfigureAwait(false);
            volumes = LogicalVolumeMapper.Map(discovered, sample.Catalog);
        }
        catch (OperationCanceledException) when (cancellationToken.IsCancellationRequested)
        {
            throw;
        }
        catch (Exception)
        {
            volumesAvailable = false;
            volumesMessage = VolumesUnavailableMessage;
        }

        var capturedAtUtc = _timeProvider.GetUtcNow();
        PublishSample(sample.Catalog, sample.Snapshot, volumes, volumesAvailable, volumesMessage, capturedAtUtc);

        if (_sampleRecorder is not null)
        {
            await _sampleRecorder
                .RecordAsync(
                    new TelemetrySample(capturedAtUtc, sample.Snapshot.Readings, volumesAvailable ? volumes : []),
                    cancellationToken)
                .ConfigureAwait(false);
        }
    }

    private void PublishUnavailable(string message)
    {
        lock (_gate)
        {
            if (_disposed)
            {
                return;
            }

            if (_availability == TelemetryAvailability.Unavailable
                && string.Equals(_statusMessage, message, StringComparison.Ordinal))
            {
                return;
            }

            _availability = TelemetryAvailability.Unavailable;
            _statusMessage = message;

            var status = CreateStatusLocked();

            foreach (var session in _sessions.ToArray())
            {
                EnqueueLocked(session, TelemetryProtocolMapper.CreateStatus(status));
            }
        }
    }

    private void PublishSample(
        CoreSensors.SensorCatalog catalog,
        CoreSensors.SensorSnapshot snapshot,
        IReadOnlyList<LogicalVolumeReading> volumes,
        bool volumesAvailable,
        string volumesMessage,
        DateTimeOffset now)
    {
        lock (_gate)
        {
            if (_disposed)
            {
                return;
            }

            var newDescriptors = catalog.Sensors.ToDictionary(
                descriptor => descriptor.Id,
                StringComparer.Ordinal);
            var snapshotReadings = snapshot.Readings.ToDictionary(
                reading => reading.Id,
                StringComparer.Ordinal);
            var newReadings = new Dictionary<string, CoreSensors.SensorReading>(StringComparer.Ordinal);

            foreach (var descriptor in catalog.Sensors)
            {
                newReadings[descriptor.Id] = snapshotReadings.TryGetValue(descriptor.Id, out var reading)
                    ? reading
                    : new CoreSensors.SensorReading(
                        descriptor.Id,
                        null,
                        CoreSensors.SensorState.NoDisponible,
                        null);
            }

            var newVolumes = volumesAvailable ? volumes : _volumes;
            var wasAvailable = _availability == TelemetryAvailability.Available;
            var sequence = _sequence + 1;

            IReadOnlyList<CoreSensors.SensorDescriptor> updatedSensors = [];
            IReadOnlyList<string> removedSensorIds = [];
            IReadOnlyList<CoreSensors.SensorReading> changedReadings = [];
            IReadOnlyList<LogicalVolumeReading> changedVolumes = [];
            IReadOnlyList<string> removedVolumeIds = [];

            if (wasAvailable)
            {
                (updatedSensors, removedSensorIds, changedReadings) = ComputeSensorChanges(
                    catalog,
                    newDescriptors,
                    newReadings);

                if (volumesAvailable)
                {
                    (changedVolumes, removedVolumeIds) = ComputeVolumeChanges(newVolumes);
                }
            }

            _catalog = catalog;
            _descriptors = newDescriptors;
            _readings = newReadings;
            _volumes = newVolumes;
            _availability = TelemetryAvailability.Available;
            _statusMessage = string.Empty;
            _volumesAvailable = volumesAvailable;
            _volumesMessage = volumesMessage;
            _sequence = sequence;
            _lastSuccessAtUtc = now;

            foreach (var session in _sessions.ToArray())
            {
                if (!wasAvailable)
                {
                    EnqueueSnapshotLocked(session, sequence, now);
                    continue;
                }

                IReadOnlyList<CoreSensors.SensorReading> selectedReadings = session.Subscription.AllSensors
                    ? changedReadings
                    : changedReadings
                        .Where(reading => session.Subscription.Includes(_descriptors[reading.Id]))
                        .ToArray();
                IReadOnlyList<LogicalVolumeReading> selectedVolumes =
                    session.Subscription.IncludeVolumes ? changedVolumes : [];
                IReadOnlyList<string> selectedRemovedVolumes =
                    session.Subscription.IncludeVolumes ? removedVolumeIds : [];

                EnqueueLocked(
                    session,
                    TelemetryProtocolMapper.CreateDelta(
                        selectedReadings,
                        updatedSensors,
                        removedSensorIds,
                        selectedVolumes,
                        selectedRemovedVolumes,
                        CreateStatusLocked(),
                        sequence,
                        now));
            }
        }
    }

    private (
        IReadOnlyList<CoreSensors.SensorDescriptor> UpdatedSensors,
        IReadOnlyList<string> RemovedSensorIds,
        IReadOnlyList<CoreSensors.SensorReading> ChangedReadings)
        ComputeSensorChanges(
            CoreSensors.SensorCatalog catalog,
            Dictionary<string, CoreSensors.SensorDescriptor> newDescriptors,
            Dictionary<string, CoreSensors.SensorReading> newReadings)
    {
        var updatedSensors = new List<CoreSensors.SensorDescriptor>();
        var changedReadings = new List<CoreSensors.SensorReading>();

        foreach (var descriptor in catalog.Sensors)
        {
            var descriptorChanged = !_descriptors.TryGetValue(descriptor.Id, out var previousDescriptor)
                || !Equals(previousDescriptor, descriptor);
            var previousReading = _readings.GetValueOrDefault(descriptor.Id);
            var reading = newReadings[descriptor.Id];
            var readingChanged = previousReading is null
                || previousReading.Value != reading.Value
                || previousReading.State != reading.State;

            if (descriptorChanged)
            {
                updatedSensors.Add(descriptor);
            }

            if (descriptorChanged || readingChanged)
            {
                changedReadings.Add(reading);
            }
        }

        var removedSensorIds = _descriptors.Keys
            .Where(id => !newDescriptors.ContainsKey(id))
            .OrderBy(id => id, StringComparer.Ordinal)
            .ToArray();

        return (updatedSensors, removedSensorIds, changedReadings);
    }

    private (IReadOnlyList<LogicalVolumeReading>, IReadOnlyList<string>) ComputeVolumeChanges(
        IReadOnlyList<LogicalVolumeReading> newVolumes)
    {
        var previousVolumes = _volumes.ToDictionary(volume => volume.Id, StringComparer.Ordinal);
        var newIds = new HashSet<string>(newVolumes.Select(volume => volume.Id), StringComparer.Ordinal);
        var changedVolumes = new List<LogicalVolumeReading>();

        foreach (var volume in newVolumes)
        {
            if (!previousVolumes.TryGetValue(volume.Id, out var previous) || !Equals(previous, volume))
            {
                changedVolumes.Add(volume);
            }
        }

        var removedVolumeIds = _volumes
            .Where(volume => !newIds.Contains(volume.Id))
            .Select(volume => volume.Id)
            .OrderBy(id => id, StringComparer.Ordinal)
            .ToArray();

        return (changedVolumes, removedVolumeIds);
    }

    private void EnqueueSnapshotLocked(TelemetrySession session, ulong sequence, DateTimeOffset generatedAt)
    {
        var readings = _catalog.Sensors
            .Where(session.Subscription.Includes)
            .Select(descriptor => _readings[descriptor.Id])
            .ToArray();
        var volumes = session.Subscription.IncludeVolumes ? _volumes : [];

        EnqueueLocked(
            session,
            TelemetryProtocolMapper.CreateSnapshot(
                _catalog.Sensors,
                readings,
                volumes,
                CreateStatusLocked(),
                sequence,
                generatedAt));
    }

    private TelemetryStatusSnapshot CreateStatusLocked()
    {
        return new TelemetryStatusSnapshot(
            _availability,
            _statusMessage,
            _volumesAvailable,
            _volumesMessage,
            _lastSuccessAtUtc);
    }

    private bool EnqueueLocked(TelemetrySession session, ServerMessage message)
    {
        if (session.TryEnqueue(message))
        {
            return true;
        }

        _sessions.Remove(session);
        session.Abort();
        return false;
    }
}
