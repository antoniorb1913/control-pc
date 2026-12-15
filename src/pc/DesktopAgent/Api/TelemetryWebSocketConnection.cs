using System.Buffers;
using System.IO;
using System.Net.WebSockets;
using ControlPc.DesktopAgent.Telemetry;
using ControlPc.Protocol.V1;
using Google.Protobuf;

namespace ControlPc.DesktopAgent.Api;

internal static class TelemetryWebSocketConnection
{
    private const int MaxClientMessageBytes = 64 * 1024;
    private const int ReceiveBufferSize = 4 * 1024;

    public static async Task RunAsync(
        WebSocket socket,
        TelemetryHub hub,
        string deviceId,
        CancellationToken cancellationToken)
    {
        using var session = hub.ConnectClient(deviceId);
        using var connectionCts = CancellationTokenSource.CreateLinkedTokenSource(
            cancellationToken,
            session.CancellationToken);
        var sendTask = SendLoopAsync(socket, session, connectionCts.Token);
        var receiveTask = ReceiveLoopAsync(socket, session, connectionCts.Token);

        var first = await Task.WhenAny(sendTask, receiveTask).ConfigureAwait(false);
        connectionCts.Cancel();

        WebSocketCloseStatus closeStatus;

        try
        {
            closeStatus = await first.ConfigureAwait(false);
        }
        catch (OperationCanceledException) when (connectionCts.IsCancellationRequested)
        {
            closeStatus = WebSocketCloseStatus.NormalClosure;
        }
        catch (Exception exception) when (IsConnectionFailure(exception))
        {
            closeStatus = WebSocketCloseStatus.InternalServerError;
        }

        try
        {
            await (first == sendTask ? receiveTask : sendTask).ConfigureAwait(false);
        }
        catch (OperationCanceledException) when (connectionCts.IsCancellationRequested)
        {
            // La cancelación fue provocada por el otro bucle.
        }
        catch (Exception exception) when (IsConnectionFailure(exception))
        {
            // El otro lado ya no está disponible; prevalece el cierre del primer bucle.
        }

        await CloseOutputAsync(socket, closeStatus).ConfigureAwait(false);
    }

    private static async Task<WebSocketCloseStatus> SendLoopAsync(
        WebSocket socket,
        TelemetrySession session,
        CancellationToken cancellationToken)
    {
        try
        {
            await foreach (var message in session.Outgoing
                .ReadAllAsync(cancellationToken)
                .ConfigureAwait(false))
            {
                await socket
                    .SendAsync(
                        message.ToByteArray().AsMemory(),
                        WebSocketMessageType.Binary,
                        endOfMessage: true,
                        cancellationToken)
                    .ConfigureAwait(false);
            }

            return WebSocketCloseStatus.EndpointUnavailable;
        }
        catch (OperationCanceledException) when (cancellationToken.IsCancellationRequested)
        {
            throw;
        }
        catch (WebSocketException)
        {
            return WebSocketCloseStatus.InternalServerError;
        }
        catch (IOException)
        {
            return WebSocketCloseStatus.InternalServerError;
        }
    }

    private static async Task<WebSocketCloseStatus> ReceiveLoopAsync(
        WebSocket socket,
        TelemetrySession session,
        CancellationToken cancellationToken)
    {
        var buffer = ArrayPool<byte>.Shared.Rent(ReceiveBufferSize);

        try
        {
            while (true)
            {
                cancellationToken.ThrowIfCancellationRequested();
                using var messageStream = new MemoryStream();
                WebSocketReceiveResult result;

                do
                {
                    try
                    {
                        result = await socket
                            .ReceiveAsync(
                                new ArraySegment<byte>(buffer, 0, ReceiveBufferSize),
                                cancellationToken)
                            .ConfigureAwait(false);
                    }
                    catch (OperationCanceledException) when (cancellationToken.IsCancellationRequested)
                    {
                        throw;
                    }
                    catch (WebSocketException)
                    {
                        return WebSocketCloseStatus.InternalServerError;
                    }
                    catch (IOException)
                    {
                        return WebSocketCloseStatus.InternalServerError;
                    }

                    if (result.MessageType == WebSocketMessageType.Close)
                    {
                        return result.CloseStatus ?? WebSocketCloseStatus.NormalClosure;
                    }

                    if (result.MessageType != WebSocketMessageType.Binary)
                    {
                        return WebSocketCloseStatus.InvalidMessageType;
                    }

                    if (messageStream.Length + result.Count > MaxClientMessageBytes)
                    {
                        return WebSocketCloseStatus.MessageTooBig;
                    }

                    messageStream.Write(buffer, 0, result.Count);
                }
                while (!result.EndOfMessage);

                ClientMessage clientMessage;

                try
                {
                    clientMessage = ClientMessage.Parser.ParseFrom(messageStream.ToArray());
                }
                catch (InvalidProtocolBufferException)
                {
                    return WebSocketCloseStatus.PolicyViolation;
                }

                ProcessClientMessage(session, clientMessage);
            }
        }
        finally
        {
            ArrayPool<byte>.Shared.Return(buffer);
        }
    }

    private static void ProcessClientMessage(TelemetrySession session, ClientMessage clientMessage)
    {
        switch (clientMessage.PayloadCase)
        {
            case ClientMessage.PayloadOneofCase.Subscribe:
                ProcessSubscription(session, clientMessage.Subscribe?.Subscription);
                return;

            case ClientMessage.PayloadOneofCase.RequestSnapshot:
                session.RequestSnapshot();
                return;

            default:
                session.ReportError("invalid_message", "El mensaje no contiene una petición válida.");
                return;
        }
    }

    private static void ProcessSubscription(TelemetrySession session, Subscription? request)
    {
        if (request is null)
        {
            session.ReportError("invalid_subscription", "La suscripción no es válida.");
            return;
        }

        if (!TelemetrySubscription.TryCreate(request, out var subscription, out var error))
        {
            session.ReportError("invalid_subscription", error ?? "La suscripción no es válida.");
            return;
        }

        session.UpdateSubscription(subscription);
    }

    private static bool IsConnectionFailure(Exception exception)
    {
        return exception is WebSocketException
            or IOException
            or ObjectDisposedException;
    }

    private static async Task CloseOutputAsync(WebSocket socket, WebSocketCloseStatus closeStatus)
    {
        if (socket.State is not (WebSocketState.Open or WebSocketState.CloseReceived))
        {
            return;
        }

        try
        {
            await socket
                .CloseOutputAsync(closeStatus, statusDescription: string.Empty, CancellationToken.None)
                .ConfigureAwait(false);
        }
        catch (WebSocketException)
        {
            socket.Abort();
        }
        catch (OperationCanceledException)
        {
            socket.Abort();
        }
    }
}
