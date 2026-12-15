using System.IO.Pipes;
using System.Text.Json;
using ControlPc.Core.Sensors;

namespace ControlPc.Core.Ipc;

public sealed class SensorPipeClient : IAsyncDisposable
{
    private readonly string _pipeName;
    private NamedPipeClientStream? _stream;
    private bool _disposed;

    public SensorPipeClient(string pipeName = SensorIpcProtocol.PipeName)
    {
        if (string.IsNullOrWhiteSpace(pipeName))
        {
            throw new ArgumentException("El nombre del pipe no puede estar vacío.", nameof(pipeName));
        }

        _pipeName = pipeName;
    }

    public bool IsConnected => _stream?.IsConnected == true;

    public async Task ConnectAsync(CancellationToken cancellationToken = default)
    {
        ObjectDisposedException.ThrowIf(_disposed, this);

        if (_stream is not null)
        {
            return;
        }

        var stream = new NamedPipeClientStream(
            ".",
            _pipeName,
            PipeDirection.InOut,
            PipeOptions.Asynchronous);

        try
        {
            await stream.ConnectAsync(cancellationToken).ConfigureAwait(false);
        }
        catch
        {
            await stream.DisposeAsync().ConfigureAwait(false);
            throw;
        }

        _stream = stream;
    }

    public async Task<SensorCatalog> GetCatalogAsync(CancellationToken cancellationToken = default)
    {
        var response = await SendCommandAsync(
            SensorIpcProtocol.CommandGetCatalog,
            SensorIpcProtocol.ResponseKindCatalog,
            cancellationToken).ConfigureAwait(false);

        return response.Catalog
            ?? throw new InvalidDataException("La respuesta del catálogo no contiene sensores.");
    }

    public async Task<SensorSnapshot> GetSnapshotAsync(CancellationToken cancellationToken = default)
    {
        var response = await SendCommandAsync(
            SensorIpcProtocol.CommandGetSnapshot,
            SensorIpcProtocol.ResponseKindSnapshot,
            cancellationToken).ConfigureAwait(false);

        return response.Snapshot
            ?? throw new InvalidDataException("La respuesta de la instantánea no contiene lecturas.");
    }

    public async Task<SensorServiceStatus> GetStatusAsync(CancellationToken cancellationToken = default)
    {
        var response = await SendCommandAsync(
            SensorIpcProtocol.CommandGetStatus,
            SensorIpcProtocol.ResponseKindStatus,
            cancellationToken).ConfigureAwait(false);

        return response.Status
            ?? throw new InvalidDataException("La respuesta de estado no contiene información.");
    }

    public async ValueTask DisposeAsync()
    {
        if (_disposed)
        {
            return;
        }

        _disposed = true;
        var stream = _stream;
        _stream = null;

        if (stream is not null)
        {
            await stream.DisposeAsync().ConfigureAwait(false);
        }
    }

    private async Task<SensorPipeResponse> SendCommandAsync(
        string command,
        string expectedKind,
        CancellationToken cancellationToken)
    {
        ObjectDisposedException.ThrowIf(_disposed, this);

        var stream = _stream
            ?? throw new InvalidOperationException("El cliente no está conectado al servicio de sensores.");

        var request = new SensorPipeRequest(SensorIpcProtocol.Version, command);
        var requestPayload = JsonSerializer.SerializeToUtf8Bytes(request, SensorIpcProtocol.JsonOptions);

        await SensorIpcFrameCodec.WriteFrameAsync(
            stream,
            requestPayload,
            SensorIpcProtocol.MaxRequestBytes,
            cancellationToken).ConfigureAwait(false);

        var responsePayload = await SensorIpcFrameCodec.ReadFrameAsync(
            stream,
            SensorIpcProtocol.MaxResponseBytes,
            cancellationToken).ConfigureAwait(false)
            ?? throw new IOException("El servicio cerró la conexión sin responder.");

        SensorPipeResponse response;

        try
        {
            response = JsonSerializer.Deserialize<SensorPipeResponse>(
                responsePayload,
                SensorIpcProtocol.JsonOptions)
                ?? throw new InvalidDataException("La respuesta del servicio está vacía.");
        }
        catch (JsonException exception)
        {
            throw new InvalidDataException("La respuesta del servicio no es JSON válido.", exception);
        }

        if (!string.Equals(response.ProtocolVersion, SensorIpcProtocol.Version, StringComparison.Ordinal))
        {
            throw new SensorPipeException(
                SensorIpcProtocol.ErrorUnsupportedProtocol,
                $"El servicio usa el protocolo '{response.ProtocolVersion}' y el cliente espera '{SensorIpcProtocol.Version}'.");
        }

        if (string.Equals(response.Kind, SensorIpcProtocol.ResponseKindError, StringComparison.Ordinal))
        {
            throw new SensorPipeException(
                response.Error?.Code ?? "error",
                response.Error?.Message ?? "El servicio de sensores devolvió un error.");
        }

        if (!string.Equals(response.Kind, expectedKind, StringComparison.Ordinal))
        {
            throw new InvalidDataException(
                $"Se esperaba una respuesta '{expectedKind}' y se recibió '{response.Kind}'.");
        }

        return response;
    }
}
