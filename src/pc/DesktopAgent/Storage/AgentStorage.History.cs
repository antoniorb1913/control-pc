using ControlPc.DesktopAgent.History;
using Microsoft.Data.Sqlite;

namespace ControlPc.DesktopAgent.Storage;

internal sealed partial class AgentStorage
{
    public async Task SaveHistoryBucketsAsync(
        IReadOnlyCollection<HistoryBucket> buckets,
        CancellationToken cancellationToken)
    {
        ArgumentNullException.ThrowIfNull(buckets);

        if (buckets.Count == 0)
        {
            return;
        }

        await using var connection = await OpenAsync(cancellationToken).ConfigureAwait(false);
        await using var transaction =
            (SqliteTransaction)await connection.BeginTransactionAsync(cancellationToken).ConfigureAwait(false);
        await using var command = connection.CreateCommand();
        command.Transaction = transaction;
        command.CommandText = """
            INSERT INTO history_buckets (
                series_id,
                bucket_seconds,
                bucket_start_utc,
                sample_count,
                min_value,
                max_value,
                sum_value)
            VALUES (
                $seriesId,
                $bucketSeconds,
                $bucketStartUtc,
                $sampleCount,
                $minValue,
                $maxValue,
                $sumValue)
            ON CONFLICT (series_id, bucket_seconds, bucket_start_utc) DO UPDATE SET
                sample_count = sample_count + excluded.sample_count,
                min_value = MIN(min_value, excluded.min_value),
                max_value = MAX(max_value, excluded.max_value),
                sum_value = sum_value + excluded.sum_value;
            """;
        var seriesIdParameter = command.Parameters.Add("$seriesId", SqliteType.Text);
        var bucketSecondsParameter = command.Parameters.Add("$bucketSeconds", SqliteType.Integer);
        var bucketStartParameter = command.Parameters.Add("$bucketStartUtc", SqliteType.Integer);
        var sampleCountParameter = command.Parameters.Add("$sampleCount", SqliteType.Integer);
        var minValueParameter = command.Parameters.Add("$minValue", SqliteType.Real);
        var maxValueParameter = command.Parameters.Add("$maxValue", SqliteType.Real);
        var sumValueParameter = command.Parameters.Add("$sumValue", SqliteType.Real);

        foreach (var bucket in buckets)
        {
            ValidateHistoryBucket(bucket);
            seriesIdParameter.Value = bucket.SeriesId;
            bucketSecondsParameter.Value = bucket.BucketSeconds;
            bucketStartParameter.Value = bucket.BucketStartUtc.ToUnixTimeSeconds();
            sampleCountParameter.Value = bucket.SampleCount;
            minValueParameter.Value = bucket.Minimum;
            maxValueParameter.Value = bucket.Maximum;
            sumValueParameter.Value = bucket.Sum;
            await command.ExecuteNonQueryAsync(cancellationToken).ConfigureAwait(false);
        }

        await transaction.CommitAsync(cancellationToken).ConfigureAwait(false);
    }

    public async Task<IReadOnlyList<HistoryPoint>> ReadHistorySeriesAsync(
        string seriesId,
        DateTimeOffset fromUtc,
        DateTimeOffset toUtc,
        int resolutionSeconds,
        int storedBucketSeconds,
        CancellationToken cancellationToken)
    {
        ArgumentException.ThrowIfNullOrWhiteSpace(seriesId);

        if (resolutionSeconds < HistoryOptions.MinResolutionSeconds
            || resolutionSeconds > HistoryOptions.MaxResolutionSeconds
            || resolutionSeconds % HistoryOptions.BucketSeconds != 0)
        {
            throw new ArgumentOutOfRangeException(
                nameof(resolutionSeconds),
                resolutionSeconds,
                "La resolución debe ser un múltiplo de 60 segundos entre 60 y 86400.");
        }

        if (storedBucketSeconds < 1)
        {
            throw new ArgumentOutOfRangeException(
                nameof(storedBucketSeconds),
                storedBucketSeconds,
                "La granularidad almacenada debe ser positiva.");
        }

        var fromSeconds = fromUtc.ToUnixTimeSeconds();
        var toSeconds = toUtc.ToUnixTimeSeconds();

        if (toSeconds <= fromSeconds)
        {
            return [];
        }

        var points = new List<HistoryPoint>();
        await using var connection = await OpenAsync(cancellationToken).ConfigureAwait(false);
        await using var command = connection.CreateCommand();
        command.CommandText = """
            SELECT
                (bucket_start_utc / $resolutionSeconds) * $resolutionSeconds AS bucket_start,
                SUM(sample_count) AS sample_count,
                MIN(min_value) AS min_value,
                MAX(max_value) AS max_value,
                SUM(sum_value) AS sum_value
            FROM history_buckets
            WHERE series_id = $seriesId
                AND bucket_seconds = $storedBucketSeconds
                AND bucket_start_utc >= $fromSeconds
                AND bucket_start_utc < $toSeconds
            GROUP BY bucket_start
            ORDER BY bucket_start;
            """;
        command.Parameters.AddWithValue("$resolutionSeconds", resolutionSeconds);
        command.Parameters.AddWithValue("$seriesId", seriesId);
        command.Parameters.AddWithValue("$storedBucketSeconds", storedBucketSeconds);
        command.Parameters.AddWithValue("$fromSeconds", fromSeconds);
        command.Parameters.AddWithValue("$toSeconds", toSeconds);

        await using var reader = await command.ExecuteReaderAsync(cancellationToken).ConfigureAwait(false);

        while (await reader.ReadAsync(cancellationToken).ConfigureAwait(false))
        {
            var sampleCount = checked((int)reader.GetInt64(1));
            var sum = reader.GetDouble(4);
            points.Add(
                new HistoryPoint(
                    DateTimeOffset.FromUnixTimeSeconds(reader.GetInt64(0)),
                    sampleCount,
                    reader.GetDouble(2),
                    reader.GetDouble(3),
                    sampleCount == 0 ? 0 : sum / sampleCount));
        }

        return points;
    }

    public async Task<int> DeleteHistoryBeforeAsync(
        DateTimeOffset cutoffUtc,
        CancellationToken cancellationToken)
    {
        await using var connection = await OpenAsync(cancellationToken).ConfigureAwait(false);
        await using var command = connection.CreateCommand();
        command.CommandText = "DELETE FROM history_buckets WHERE bucket_start_utc < $cutoff;";
        command.Parameters.AddWithValue("$cutoff", cutoffUtc.ToUnixTimeSeconds());
        return await command.ExecuteNonQueryAsync(cancellationToken).ConfigureAwait(false);
    }

    private static async Task ApplyVersion2Async(
        SqliteConnection connection,
        SqliteTransaction transaction,
        CancellationToken cancellationToken)
    {
        await using var command = connection.CreateCommand();
        command.Transaction = transaction;
        command.CommandText = """
            CREATE TABLE history_buckets (
                series_id TEXT NOT NULL,
                bucket_seconds INTEGER NOT NULL,
                bucket_start_utc INTEGER NOT NULL,
                sample_count INTEGER NOT NULL,
                min_value REAL NOT NULL,
                max_value REAL NOT NULL,
                sum_value REAL NOT NULL,
                PRIMARY KEY (series_id, bucket_seconds, bucket_start_utc)
            );

            CREATE INDEX ix_history_buckets_bucket_start_utc
                ON history_buckets (bucket_start_utc);
            """;
        await command.ExecuteNonQueryAsync(cancellationToken).ConfigureAwait(false);
    }

    private static void ValidateHistoryBucket(HistoryBucket bucket)
    {
        ArgumentNullException.ThrowIfNull(bucket);

        if (string.IsNullOrWhiteSpace(bucket.SeriesId)
            || bucket.SeriesId.Length > HistoryOptions.MaxSeriesIdLength
            || bucket.BucketSeconds < 1
            || bucket.SampleCount < 1
            || !double.IsFinite(bucket.Minimum)
            || !double.IsFinite(bucket.Maximum)
            || !double.IsFinite(bucket.Sum)
            || bucket.Minimum > bucket.Maximum)
        {
            throw new ArgumentException("El agregado de historial no es válido.", nameof(bucket));
        }
    }
}
