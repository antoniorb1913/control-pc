using System.IO;

namespace ControlPc.DesktopAgent.Files;

internal sealed class FileDownloadPlan : IAsyncDisposable
{
    public FileDownloadPlan(
        string transferId,
        string deviceId,
        string rootId,
        string relativePath,
        FileStream stream,
        long start,
        long length,
        long totalLength,
        bool rangeRequested)
    {
        ArgumentException.ThrowIfNullOrWhiteSpace(transferId);
        ArgumentException.ThrowIfNullOrWhiteSpace(deviceId);
        ArgumentException.ThrowIfNullOrWhiteSpace(rootId);
        ArgumentException.ThrowIfNullOrWhiteSpace(relativePath);
        ArgumentNullException.ThrowIfNull(stream);

        if (start < 0
            || length < 0
            || totalLength < 0
            || start + length > totalLength)
        {
            throw new ArgumentOutOfRangeException(nameof(start), "El rango de descarga no es válido.");
        }

        if (rangeRequested && length == 0)
        {
            throw new ArgumentException("Un rango de descarga no puede estar vacío.", nameof(rangeRequested));
        }

        TransferId = transferId;
        DeviceId = deviceId;
        RootId = rootId;
        RelativePath = relativePath;
        Stream = stream;
        Start = start;
        Length = length;
        TotalLength = totalLength;
        RangeRequested = rangeRequested;
    }

    public string TransferId { get; }

    public string DeviceId { get; }

    public string RootId { get; }

    public string RelativePath { get; }

    public FileStream Stream { get; }

    public long Start { get; }

    public long Length { get; }

    public long TotalLength { get; }

    public bool RangeRequested { get; }

    public long End => Length == 0 ? 0 : Start + Length - 1;

    public ValueTask DisposeAsync()
    {
        return Stream.DisposeAsync();
    }
}
