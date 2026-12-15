using System.Buffers.Binary;

namespace ControlPc.Core.Ipc;

public static class SensorIpcFrameCodec
{
    private const int HeaderSize = sizeof(int);

    public static async Task WriteFrameAsync(
        Stream stream,
        ReadOnlyMemory<byte> payload,
        int maxPayloadLength,
        CancellationToken cancellationToken)
    {
        ArgumentNullException.ThrowIfNull(stream);

        if (maxPayloadLength <= 0)
        {
            throw new ArgumentOutOfRangeException(nameof(maxPayloadLength), "El tamaño máximo debe ser positivo.");
        }

        if (payload.Length <= 0 || payload.Length > maxPayloadLength)
        {
            throw new ArgumentOutOfRangeException(
                nameof(payload),
                $"El payload debe tener entre 1 y {maxPayloadLength} bytes.");
        }

        var header = new byte[HeaderSize];
        BinaryPrimitives.WriteInt32LittleEndian(header, payload.Length);

        await stream.WriteAsync(header.AsMemory(), cancellationToken).ConfigureAwait(false);
        await stream.WriteAsync(payload, cancellationToken).ConfigureAwait(false);
        await stream.FlushAsync(cancellationToken).ConfigureAwait(false);
    }

    public static async Task<byte[]?> ReadFrameAsync(
        Stream stream,
        int maxPayloadLength,
        CancellationToken cancellationToken)
    {
        ArgumentNullException.ThrowIfNull(stream);

        if (maxPayloadLength <= 0)
        {
            throw new ArgumentOutOfRangeException(nameof(maxPayloadLength), "El tamaño máximo debe ser positivo.");
        }

        var header = new byte[HeaderSize];
        var firstRead = await stream.ReadAsync(header.AsMemory(0, HeaderSize), cancellationToken).ConfigureAwait(false);

        if (firstRead == 0)
        {
            return null;
        }

        var bytesRead = firstRead;

        while (bytesRead < HeaderSize)
        {
            var nextRead = await stream.ReadAsync(
                header.AsMemory(bytesRead, HeaderSize - bytesRead),
                cancellationToken).ConfigureAwait(false);

            if (nextRead == 0)
            {
                throw new EndOfStreamException("La conexión terminó a mitad de la cabecera del frame.");
            }

            bytesRead += nextRead;
        }

        var payloadLength = BinaryPrimitives.ReadInt32LittleEndian(header);

        if (payloadLength <= 0 || payloadLength > maxPayloadLength)
        {
            throw new InvalidDataException(
                $"El frame declara un tamaño no válido ({payloadLength} bytes).");
        }

        var payload = new byte[payloadLength];
        await stream.ReadExactlyAsync(payload, cancellationToken).ConfigureAwait(false);
        return payload;
    }
}
