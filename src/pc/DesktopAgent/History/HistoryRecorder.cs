using System.Diagnostics;
using ControlPc.Core.Sensors;
using ControlPc.DesktopAgent.Storage;
using ControlPc.DesktopAgent.Telemetry;

namespace ControlPc.DesktopAgent.History;

internal sealed class HistoryRecorder : ITelemetrySampleRecorder, IAsyncDisposable
{
    private const double BytesPerGibibyte = 1024d * 1024d * 1024d;
    private const double Percent = 100d;
    private const string VolumeSeriesPrefix = "monitoring-volume:";
    private const string HistoryWriteError = "No se pudo guardar el historial de monitorización.";

    private readonly AgentStorage _storage;
    private readonly HistoryOptions _options;
    private readonly TimeProvider _timeProvider;
    private readonly SemaphoreSlim _gate = new(1, 1);
    private readonly Dictionary<long, Dictionary<string, BucketAccumulator>> _pendingBuckets = new();
    private string? _lastError;
    private bool _disposed;

    public HistoryRecorder(
        AgentStorage storage,
        HistoryOptions? options = null,
        TimeProvider? timeProvider = null)
    {
        ArgumentNullException.ThrowIfNull(storage);
        _storage = storage;
        _options = (options ?? HistoryOptions.Default).Validate();
        _timeProvider = timeProvider ?? TimeProvider.System;
    }

    public string? LastError => _lastError;

    public async Task InitializeAsync(CancellationToken cancellationToken)
    {
        await _gate.WaitAsync(cancellationToken).ConfigureAwait(false);

        try
        {
            ObjectDisposedException.ThrowIf(_disposed, this);
            await PruneLockedAsync(_timeProvider.GetUtcNow(), cancellationToken).ConfigureAwait(false);
            _lastError = null;
        }
        catch (OperationCanceledException) when (cancellationToken.IsCancellationRequested)
        {
            throw;
        }
        catch (Exception exception)
        {
            _lastError = HistoryWriteError;
            Trace.TraceError($"No se pudo aplicar la retención del historial: {exception}");
        }
        finally
        {
            _gate.Release();
        }
    }

    public async ValueTask RecordAsync(TelemetrySample sample, CancellationToken cancellationToken)
    {
        ArgumentNullException.ThrowIfNull(sample);
        var bucketStart = ToBucketStart(sample.CapturedAtUtc);
        await _gate.WaitAsync(cancellationToken).ConfigureAwait(false);

        try
        {
            if (_disposed)
            {
                return;
            }

            try
            {
                await FlushCompletedLockedAsync(bucketStart, sample.CapturedAtUtc, cancellationToken)
                    .ConfigureAwait(false);
            }
            catch (OperationCanceledException) when (cancellationToken.IsCancellationRequested)
            {
                throw;
            }
            catch (Exception exception)
            {
                _lastError = HistoryWriteError;
                Trace.TraceError($"No se pudo guardar el historial: {exception}");
            }

            AddContributionsLocked(bucketStart, sample);
        }
        finally
        {
            _gate.Release();
        }
    }

    public async ValueTask FlushAsync(CancellationToken cancellationToken = default)
    {
        await _gate.WaitAsync(cancellationToken).ConfigureAwait(false);

        try
        {
            if (_disposed)
            {
                return;
            }

            await FlushAllLockedAsync(_timeProvider.GetUtcNow(), cancellationToken).ConfigureAwait(false);
            _lastError = null;
        }
        catch (OperationCanceledException) when (cancellationToken.IsCancellationRequested)
        {
            throw;
        }
        catch (Exception exception)
        {
            _lastError = HistoryWriteError;
            Trace.TraceError($"No se pudo guardar el historial: {exception}");
        }
        finally
        {
            _gate.Release();
        }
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
                await FlushAllLockedAsync(_timeProvider.GetUtcNow(), CancellationToken.None)
                    .ConfigureAwait(false);
            }
            catch (Exception exception)
            {
                _lastError = HistoryWriteError;
                Trace.TraceError($"No se pudo guardar el historial al detener el agente: {exception}");
            }

            _disposed = true;
        }
        finally
        {
            _gate.Release();
            _gate.Dispose();
        }
    }

    private async Task FlushCompletedLockedAsync(
        long currentBucketStart,
        DateTimeOffset nowUtc,
        CancellationToken cancellationToken)
    {
        var completedStarts = _pendingBuckets.Keys
            .Where(start => start < currentBucketStart)
            .ToArray();

        if (completedStarts.Length == 0)
        {
            return;
        }

        await PersistBucketsLockedAsync(completedStarts, cancellationToken).ConfigureAwait(false);
        await PruneLockedAsync(nowUtc, cancellationToken).ConfigureAwait(false);
    }

    private async Task FlushAllLockedAsync(
        DateTimeOffset nowUtc,
        CancellationToken cancellationToken)
    {
        if (_pendingBuckets.Count == 0)
        {
            return;
        }

        var starts = _pendingBuckets.Keys.ToArray();
        await PersistBucketsLockedAsync(starts, cancellationToken).ConfigureAwait(false);
        await PruneLockedAsync(nowUtc, cancellationToken).ConfigureAwait(false);
    }

    private async Task PersistBucketsLockedAsync(
        IReadOnlyCollection<long> bucketStarts,
        CancellationToken cancellationToken)
    {
        var buckets = new List<HistoryBucket>();

        foreach (var start in bucketStarts)
        {
            var series = _pendingBuckets[start];
            var startUtc = DateTimeOffset.FromUnixTimeSeconds(start);

            foreach (var (seriesId, aggregate) in series)
            {
                buckets.Add(
                    new HistoryBucket(
                        seriesId,
                        startUtc,
                        HistoryOptions.BucketSeconds,
                        aggregate.SampleCount,
                        aggregate.Minimum,
                        aggregate.Maximum,
                        aggregate.Sum));
            }
        }

        await _storage.SaveHistoryBucketsAsync(buckets, cancellationToken).ConfigureAwait(false);

        foreach (var start in bucketStarts)
        {
            _pendingBuckets.Remove(start);
        }
    }

    private async Task PruneLockedAsync(
        DateTimeOffset nowUtc,
        CancellationToken cancellationToken)
    {
        var cutoffUtc = nowUtc.AddDays(-_options.RetentionDays);
        await _storage.DeleteHistoryBeforeAsync(cutoffUtc, cancellationToken).ConfigureAwait(false);
    }

    private void AddContributionsLocked(long bucketStart, TelemetrySample sample)
    {
        Dictionary<string, BucketAccumulator>? bucket = null;

        foreach (var reading in sample.Readings)
        {
            if (reading.State != SensorState.Ok
                || reading.Value is not { } value
                || !float.IsFinite(value))
            {
                continue;
            }

            bucket ??= GetOrCreateBucket(bucketStart);
            AddValue(bucket, reading.Id, value);
        }

        foreach (var volume in sample.Volumes)
        {
            foreach (var (seriesId, value) in VolumeSeries(volume))
            {
                bucket ??= GetOrCreateBucket(bucketStart);
                AddValue(bucket, seriesId, value);
            }
        }
    }

    private Dictionary<string, BucketAccumulator> GetOrCreateBucket(long bucketStart)
    {
        if (!_pendingBuckets.TryGetValue(bucketStart, out var bucket))
        {
            bucket = new Dictionary<string, BucketAccumulator>(StringComparer.Ordinal);
            _pendingBuckets[bucketStart] = bucket;
        }

        return bucket;
    }

    private static void AddValue(
        Dictionary<string, BucketAccumulator> bucket,
        string seriesId,
        double value)
    {
        if (!bucket.TryGetValue(seriesId, out var aggregate))
        {
            aggregate = new BucketAccumulator();
            bucket[seriesId] = aggregate;
        }

        aggregate.Add(value);
    }

    private static IEnumerable<(string SeriesId, double Value)> VolumeSeries(LogicalVolumeReading volume)
    {
        var drive = volume.DriveLetter.Trim().ToUpperInvariant();

        if (drive.Length == 0 || volume.TotalBytes == 0)
        {
            yield break;
        }

        var key = drive.EndsWith(':') ? drive[..^1] : drive;

        if (key.Length == 0)
        {
            yield break;
        }

        var total = volume.TotalBytes;
        var usedPercent = Math.Clamp(volume.UsedBytes * Percent / total, 0, Percent);
        var freePercent = Percent - usedPercent;

        yield return ($"{VolumeSeriesPrefix}{key}:free", volume.FreeBytes / BytesPerGibibyte);
        yield return ($"{VolumeSeriesPrefix}{key}:used", volume.UsedBytes / BytesPerGibibyte);
        yield return ($"{VolumeSeriesPrefix}{key}:total", volume.TotalBytes / BytesPerGibibyte);
        yield return ($"{VolumeSeriesPrefix}{key}:used_percent", usedPercent);
        yield return ($"{VolumeSeriesPrefix}{key}:free_percent", freePercent);
    }

    private static long ToBucketStart(DateTimeOffset timestampUtc)
    {
        var seconds = timestampUtc.ToUnixTimeSeconds();
        return seconds - Mod(seconds, HistoryOptions.BucketSeconds);
    }

    private static long Mod(long value, long divisor)
    {
        var remainder = value % divisor;
        return remainder < 0 ? remainder + divisor : remainder;
    }

    private sealed class BucketAccumulator
    {
        public int SampleCount { get; private set; }

        public double Minimum { get; private set; }

        public double Maximum { get; private set; }

        public double Sum { get; private set; }

        public void Add(double value)
        {
            if (SampleCount == 0)
            {
                Minimum = value;
                Maximum = value;
            }
            else
            {
                Minimum = Math.Min(Minimum, value);
                Maximum = Math.Max(Maximum, value);
            }

            SampleCount++;
            Sum += value;
        }
    }
}
