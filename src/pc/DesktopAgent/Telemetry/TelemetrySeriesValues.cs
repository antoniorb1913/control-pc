using ControlPc.Core.Sensors;

namespace ControlPc.DesktopAgent.Telemetry;

internal static class TelemetrySeriesValues
{
    public const string VolumeSeriesPrefix = "monitoring-volume:";
    private const double BytesPerGibibyte = 1024d * 1024d * 1024d;
    private const double Percent = 100d;

    public static IEnumerable<(string SeriesId, double Value)> Enumerate(TelemetrySample sample)
    {
        ArgumentNullException.ThrowIfNull(sample);

        foreach (var reading in sample.Readings)
        {
            if (reading.State != SensorState.Ok
                || reading.Value is not { } value
                || !float.IsFinite(value))
            {
                continue;
            }

            yield return (reading.Id, value);
        }

        foreach (var volume in sample.Volumes)
        {
            foreach (var entry in VolumeSeries(volume))
            {
                yield return entry;
            }
        }
    }

    public static Dictionary<string, double> Map(TelemetrySample sample)
    {
        var values = new Dictionary<string, double>(StringComparer.Ordinal);

        foreach (var (seriesId, value) in Enumerate(sample))
        {
            values[seriesId] = value;
        }

        return values;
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
}
