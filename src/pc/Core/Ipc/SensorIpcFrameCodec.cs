namespace ControlPc.Core.Ipc;

public static class SensorIpcFrameCodec
{
    public static async Task WriteFrameAsync(
        Stream stream,
        ReadOnlyMemory<byte> payload,
        int maxPayloadLength,
        CancellationToken cancellationToken)
    {
        await IpcFrameCodec.WriteFrameAsync(
                stream,
                payload,
                maxPayloadLength,
                cancellationToken)
            .ConfigureAwait(false);
    }

    public static async Task<byte[]?> ReadFrameAsync(
        Stream stream,
        int maxPayloadLength,
        CancellationToken cancellationToken)
    {
        return await IpcFrameCodec.ReadFrameAsync(stream, maxPayloadLength, cancellationToken).ConfigureAwait(false);
    }
}
