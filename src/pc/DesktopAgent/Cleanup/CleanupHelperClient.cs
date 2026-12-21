using System.IO;
using System.IO.Pipes;
using System.Text.Json;
using ControlPc.Core.Cleanup;
using ControlPc.Core.Ipc;

namespace ControlPc.DesktopAgent.Cleanup;

internal sealed class CleanupHelperClient : IWindowsTempCleanup
{
    private const string UnavailableMessage =
        "El ayudante de limpieza de temporales de Windows no está disponible.";
    private static readonly TimeSpan ConnectTimeout = TimeSpan.FromSeconds(2);
    private readonly string _pipeName;

    public CleanupHelperClient(string pipeName = CleanupHelperProtocol.PipeName)
    {
        if (string.IsNullOrWhiteSpace(pipeName))
        {
            throw new ArgumentException("El nombre del pipe no puede estar vacío.", nameof(pipeName));
        }

        _pipeName = pipeName;
    }

    public async Task<WindowsTempPreview> PreviewAsync(CancellationToken cancellationToken)
    {
        var response = await SendAsync(
                CleanupHelperProtocol.CommandPreview,
                cancellationToken)
            .ConfigureAwait(false);

        if (response is null || !string.Equals(
                response.Kind,
                CleanupHelperProtocol.ResponseKindPreview,
                StringComparison.Ordinal))
        {
            return new WindowsTempPreview(
                false,
                0,
                0,
                response?.Message ?? UnavailableMessage);
        }

        return new WindowsTempPreview(
            response.Available,
            response.Files,
            response.Bytes,
            response.Message);
    }

    public async Task<WindowsTempCleanupOutcome> CleanAsync(CancellationToken cancellationToken)
    {
        var response = await SendAsync(
                CleanupHelperProtocol.CommandClean,
                cancellationToken)
            .ConfigureAwait(false);

        if (response is null || !string.Equals(
                response.Kind,
                CleanupHelperProtocol.ResponseKindClean,
                StringComparison.Ordinal))
        {
            return new WindowsTempCleanupOutcome(
                false,
                false,
                0,
                0,
                0,
                0,
                response?.Message ?? UnavailableMessage);
        }

        return new WindowsTempCleanupOutcome(
            response.Success,
            response.Available,
            response.DeletedFiles,
            response.DeletedBytes,
            response.SkippedFiles,
            response.SkippedBytes,
            response.Message);
    }

    private async Task<CleanupHelperResponse?> SendAsync(
        string command,
        CancellationToken cancellationToken)
    {
        cancellationToken.ThrowIfCancellationRequested();
        await using var stream = new NamedPipeClientStream(
            ".",
            _pipeName,
            PipeDirection.InOut,
            PipeOptions.Asynchronous);
        using var connectCancellation =
            CancellationTokenSource.CreateLinkedTokenSource(cancellationToken);
        connectCancellation.CancelAfter(ConnectTimeout);

        try
        {
            await stream.ConnectAsync(connectCancellation.Token).ConfigureAwait(false);
        }
        catch (OperationCanceledException) when (!cancellationToken.IsCancellationRequested)
        {
            return null;
        }
        catch (Exception exception) when (exception is TimeoutException or IOException or UnauthorizedAccessException)
        {
            return null;
        }

        try
        {
            var request = new CleanupHelperRequest(
                CleanupHelperProtocol.Version,
                command);
            var requestPayload = JsonSerializer.SerializeToUtf8Bytes(
                request,
                CleanupHelperProtocol.JsonOptions);
            await IpcFrameCodec.WriteFrameAsync(
                    stream,
                    requestPayload,
                    CleanupHelperProtocol.MaxRequestBytes,
                    cancellationToken)
                .ConfigureAwait(false);

            var responsePayload = await IpcFrameCodec.ReadFrameAsync(
                    stream,
                    CleanupHelperProtocol.MaxResponseBytes,
                    cancellationToken)
                .ConfigureAwait(false);

            if (responsePayload is null)
            {
                return null;
            }

            var response = JsonSerializer.Deserialize<CleanupHelperResponse>(
                responsePayload,
                CleanupHelperProtocol.JsonOptions);

            if (response is null
                || !string.Equals(
                    response.ProtocolVersion,
                    CleanupHelperProtocol.Version,
                    StringComparison.Ordinal))
            {
                return null;
            }

            return response;
        }
        catch (Exception exception) when (exception is IOException
            or InvalidDataException
            or JsonException
            or UnauthorizedAccessException)
        {
            return null;
        }
    }
}
