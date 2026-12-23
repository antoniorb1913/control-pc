using System.Diagnostics.CodeAnalysis;
using System.IO.Pipes;
using System.Security.AccessControl;
using System.Security.Principal;
using System.Text.Json;
using ControlPc.Core.Ipc;
using Microsoft.Win32.SafeHandles;

namespace ControlPc.SensorService.Ipc;

internal sealed partial class SensorPipeServer : BackgroundService
{
    private const int MaxConcurrentClients = 4;
    private readonly SensorRequestDispatcher _dispatcher;
    private readonly ILogger<SensorPipeServer> _logger;
    private readonly string _pipeName;
    private readonly SemaphoreSlim _slots = new(MaxConcurrentClients, MaxConcurrentClients);
    private readonly Func<SafePipeHandle, bool> _isClientAllowed;

    public SensorPipeServer(SensorRequestDispatcher dispatcher, ILogger<SensorPipeServer> logger)
        : this(dispatcher, logger, SensorIpcProtocol.PipeName, isClientAllowed: null)
    {
    }

    internal SensorPipeServer(
        SensorRequestDispatcher dispatcher,
        ILogger<SensorPipeServer> logger,
        string pipeName,
        Func<SafePipeHandle, bool>? isClientAllowed = null)
    {
        if (string.IsNullOrWhiteSpace(pipeName))
        {
            throw new ArgumentException("El nombre del pipe no puede estar vacío.", nameof(pipeName));
        }

        _dispatcher = dispatcher;
        _logger = logger;
        _pipeName = pipeName;
        _isClientAllowed = isClientAllowed ?? PipeClientSessionGuard.IsActiveConsoleSessionClient;
    }

    public override void Dispose()
    {
        _slots.Dispose();
        base.Dispose();
    }

    [SuppressMessage(
        "Design",
        "CA1031:Do not catch general exception types",
        Justification = "Un fallo al aceptar una conexión no debe terminar el servicio de sensores.")]
    protected override async Task ExecuteAsync(CancellationToken stoppingToken)
    {
        var clientTasks = new List<Task>();
        var clientsGate = new object();
        var listeningLogged = false;

        try
        {
            while (!stoppingToken.IsCancellationRequested)
            {
                await _slots.WaitAsync(stoppingToken).ConfigureAwait(false);

                NamedPipeServerStream? server = null;

                try
                {
                    server = CreatePipe();

                    if (!listeningLogged)
                    {
                        listeningLogged = true;
                        LogListening(_logger, _pipeName);
                    }

                    await server.WaitForConnectionAsync(stoppingToken).ConfigureAwait(false);

                    var connection = server;
                    server = null;
                    var clientTask = HandleClientAsync(connection, stoppingToken);

                    lock (clientsGate)
                    {
                        clientTasks.RemoveAll(task => task.IsCompleted);
                        clientTasks.Add(clientTask);
                    }
                }
                catch (OperationCanceledException) when (stoppingToken.IsCancellationRequested)
                {
                    break;
                }
                catch (Exception exception)
                {
                    LogAcceptFailed(_logger, exception);
                    await Task.Delay(TimeSpan.FromSeconds(1), stoppingToken).ConfigureAwait(false);
                }
                finally
                {
                    if (server is not null)
                    {
                        await server.DisposeAsync().ConfigureAwait(false);
                        _slots.Release();
                    }
                }
            }
        }
        catch (OperationCanceledException) when (stoppingToken.IsCancellationRequested)
        {
        }
        finally
        {
            Task[] pendingClients;

            lock (clientsGate)
            {
                pendingClients = clientTasks.ToArray();
            }

            if (pendingClients.Length > 0)
            {
                await Task.WhenAll(pendingClients).ConfigureAwait(false);
            }
        }
    }

    internal static PipeSecurity CreatePipeSecurity()
    {
        var security = new PipeSecurity();
        SecurityIdentifier? currentUser;

        using (var identity = WindowsIdentity.GetCurrent())
        {
            currentUser = identity.User;
        }

        if (currentUser is not null)
        {
            security.AddAccessRule(new PipeAccessRule(
                currentUser,
                PipeAccessRights.FullControl,
                AccessControlType.Allow));
        }

        security.AddAccessRule(new PipeAccessRule(
            new SecurityIdentifier(WellKnownSidType.InteractiveSid, null),
            PipeAccessRights.ReadWrite,
            AccessControlType.Allow));

        return security;
    }

    private NamedPipeServerStream CreatePipe() =>
        NamedPipeServerStreamAcl.Create(
            _pipeName,
            PipeDirection.InOut,
            MaxConcurrentClients,
            PipeTransmissionMode.Byte,
            PipeOptions.Asynchronous,
            inBufferSize: 4096,
            outBufferSize: 4096,
            CreatePipeSecurity());

    [SuppressMessage(
        "Design",
        "CA1031:Do not catch general exception types",
        Justification = "Un cliente defectuoso no debe terminar el servicio de sensores.")]
    private async Task HandleClientAsync(
        NamedPipeServerStream server,
        CancellationToken stoppingToken)
    {
        try
        {
            if (!_isClientAllowed(server.SafePipeHandle))
            {
                LogClientRejected(_logger);
                return;
            }

            while (!stoppingToken.IsCancellationRequested)
            {
                byte[]? requestPayload;

                try
                {
                    requestPayload = await SensorIpcFrameCodec.ReadFrameAsync(
                        server,
                        SensorIpcProtocol.MaxRequestBytes,
                        stoppingToken).ConfigureAwait(false);
                }
                catch (OperationCanceledException) when (stoppingToken.IsCancellationRequested)
                {
                    break;
                }
                catch (InvalidDataException exception)
                {
                    LogInvalidFrame(_logger, exception);
                    break;
                }
                catch (IOException)
                {
                    break;
                }
                catch (ObjectDisposedException)
                {
                    break;
                }

                if (requestPayload is null)
                {
                    break;
                }

                var response = _dispatcher.Handle(requestPayload);
                var responsePayload = JsonSerializer.SerializeToUtf8Bytes(
                    response,
                    SensorIpcProtocol.JsonOptions);

                try
                {
                    await SensorIpcFrameCodec.WriteFrameAsync(
                        server,
                        responsePayload,
                        SensorIpcProtocol.MaxResponseBytes,
                        stoppingToken).ConfigureAwait(false);
                }
                catch (OperationCanceledException) when (stoppingToken.IsCancellationRequested)
                {
                    break;
                }
                catch (InvalidDataException exception)
                {
                    LogInvalidResponse(_logger, exception);
                    break;
                }
                catch (IOException)
                {
                    break;
                }
                catch (ObjectDisposedException)
                {
                    break;
                }
            }
        }
        catch (OperationCanceledException) when (stoppingToken.IsCancellationRequested)
        {
        }
        catch (Exception exception)
        {
            LogClientFailed(_logger, exception);
        }
        finally
        {
            try
            {
                await server.DisposeAsync().ConfigureAwait(false);
            }
            finally
            {
                _slots.Release();
            }
        }
    }

    [LoggerMessage(
        EventId = 3001,
        Level = LogLevel.Information,
        Message = "Servicio de sensores escuchando en el named pipe '{PipeName}'.")]
    private static partial void LogListening(ILogger logger, string pipeName);

    [LoggerMessage(
        EventId = 3002,
        Level = LogLevel.Warning,
        Message = "No se pudo aceptar una conexión del named pipe.")]
    private static partial void LogAcceptFailed(ILogger logger, Exception exception);

    [LoggerMessage(
        EventId = 3003,
        Level = LogLevel.Warning,
        Message = "Se recibió un frame de petición no válido en el named pipe.")]
    private static partial void LogInvalidFrame(ILogger logger, Exception exception);

    [LoggerMessage(
        EventId = 3004,
        Level = LogLevel.Warning,
        Message = "No se pudo enviar la respuesta por el named pipe.")]
    private static partial void LogInvalidResponse(ILogger logger, Exception exception);

    [LoggerMessage(
        EventId = 3005,
        Level = LogLevel.Warning,
        Message = "Error inesperado atendiendo a un cliente del named pipe.")]
    private static partial void LogClientFailed(ILogger logger, Exception exception);

    [LoggerMessage(
        EventId = 3006,
        Level = LogLevel.Warning,
        Message = "Se rechazó una conexión al named pipe porque el cliente no pertenece a la sesión interactiva activa.")]
    private static partial void LogClientRejected(ILogger logger);
}
