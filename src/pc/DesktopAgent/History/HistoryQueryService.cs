using ControlPc.DesktopAgent.Storage;

namespace ControlPc.DesktopAgent.History;

internal sealed class HistoryQueryException : Exception
{
    public HistoryQueryException(string message)
        : base(message)
    {
    }
}

internal sealed class HistoryQueryService
{
    private static readonly int[] AutoResolutionSteps = [60, 300, 900, 1800, 3600, 21600, 86400];

    private readonly AgentStorage _storage;
    private readonly TimeProvider _timeProvider;

    public HistoryQueryService(
        AgentStorage storage,
        TimeProvider? timeProvider = null)
    {
        ArgumentNullException.ThrowIfNull(storage);
        _storage = storage;
        _timeProvider = timeProvider ?? TimeProvider.System;
    }

    public async Task<HistoryQueryResult> QueryAsync(
        HistoryQueryRequest request,
        CancellationToken cancellationToken)
    {
        ArgumentNullException.ThrowIfNull(request);
        var seriesIds = NormalizeSeriesIds(request.SeriesIds);
        var toUtc = (request.ToUtc ?? _timeProvider.GetUtcNow()).ToUniversalTime();
        var fromUtc = (request.FromUtc ?? toUtc.AddHours(-1)).ToUniversalTime();

        if (fromUtc >= toUtc)
        {
            throw new HistoryQueryException("La fecha inicial debe ser anterior a la final.");
        }

        var resolutionSeconds = ResolveResolution(request.ResolutionSeconds, fromUtc, toUtc);
        var series = new List<HistorySeriesData>(seriesIds.Count);

        foreach (var seriesId in seriesIds)
        {
            var points =
                await _storage.ReadHistorySeriesAsync(
                        seriesId,
                        fromUtc,
                        toUtc,
                        resolutionSeconds,
                        HistoryOptions.BucketSeconds,
                        cancellationToken)
                    .ConfigureAwait(false);
            series.Add(new HistorySeriesData(seriesId, points));
        }

        return new HistoryQueryResult(fromUtc, toUtc, resolutionSeconds, series);
    }

    private static List<string> NormalizeSeriesIds(IReadOnlyList<string> requestedSeriesIds)
    {
        ArgumentNullException.ThrowIfNull(requestedSeriesIds);
        var seriesIds = new List<string>();
        var seen = new HashSet<string>(StringComparer.Ordinal);

        foreach (var requested in requestedSeriesIds)
        {
            var seriesId = requested.Trim();

            if (seriesId.Length == 0)
            {
                continue;
            }

            if (seriesId.Length > HistoryOptions.MaxSeriesIdLength)
            {
                throw new HistoryQueryException("El identificador de serie no es válido.");
            }

            if (seen.Add(seriesId))
            {
                seriesIds.Add(seriesId);
            }
        }

        if (seriesIds.Count == 0)
        {
            throw new HistoryQueryException("Indica al menos una serie en seriesId.");
        }

        if (seriesIds.Count > HistoryOptions.MaxSeriesPerQuery)
        {
            throw new HistoryQueryException(
                $"No se pueden consultar más de {HistoryOptions.MaxSeriesPerQuery} series a la vez.");
        }

        return seriesIds;
    }

    private static int ResolveResolution(
        int? requestedResolutionSeconds,
        DateTimeOffset fromUtc,
        DateTimeOffset toUtc)
    {
        if (requestedResolutionSeconds is { } requested)
        {
            if (requested < HistoryOptions.MinResolutionSeconds
                || requested > HistoryOptions.MaxResolutionSeconds
                || requested % HistoryOptions.BucketSeconds != 0)
            {
                throw new HistoryQueryException(
                    "La resolución debe ser un múltiplo de 60 segundos entre 60 y 86400.");
            }

            EnsurePointLimit(requested, fromUtc, toUtc);
            return requested;
        }

        foreach (var step in AutoResolutionSteps)
        {
            if (EstimatedPoints(fromUtc, toUtc, step) <= HistoryOptions.MaxPointsPerSeries)
            {
                return step;
            }
        }

        throw new HistoryQueryException("El rango es demasiado grande para el historial disponible.");
    }

    private static void EnsurePointLimit(
        int resolutionSeconds,
        DateTimeOffset fromUtc,
        DateTimeOffset toUtc)
    {
        if (EstimatedPoints(fromUtc, toUtc, resolutionSeconds) > HistoryOptions.MaxPointsPerSeries)
        {
            throw new HistoryQueryException(
                $"El rango solicitado produce más de {HistoryOptions.MaxPointsPerSeries} puntos por serie. " +
                "Aumenta la resolución o reduce el rango.");
        }
    }

    private static long EstimatedPoints(
        DateTimeOffset fromUtc,
        DateTimeOffset toUtc,
        int resolutionSeconds)
    {
        var rangeSeconds = (toUtc - fromUtc).TotalSeconds;
        var roundedSeconds = (long)Math.Ceiling(rangeSeconds);
        return (roundedSeconds + resolutionSeconds - 1) / resolutionSeconds;
    }
}
