using System.Diagnostics;
using System.Diagnostics.CodeAnalysis;
using System.IO.Pipes;
using System.Security.AccessControl;
using System.Security.Principal;
using System.Text.Json;
using ControlPc.Core.Cleanup;
using ControlPc.Core.Ipc;
using Microsoft.Win32.SafeHandles;

namespace ControlPc.CleanupHelper;

internal sealed class CleanupPipeServer : IDisposable
{
    private readonly string _rootPath;
    private readonly string _pipeName;
    private readonly SemaphoreSlim _operations = new(1, 1);
    private readonly TaskCompletionSource<bool> _started = new(TaskCreationOptions.RunContinuationsAsynchronously);
    private readonly Func<SafePipeHandle, bool> _isClientAllowed;

    public CleanupPipeServer(
        string rootPath,
        string pipeName,
        Func<SafePipeHandle, bool>? isClientAllowed = null)
    {
        if (string.IsNullOrWhiteSpace(rootPath))
        {
            throw new ArgumentException("La carpeta de limpieza no puede estar vacía.", nameof(rootPath));
        }

        if (string.IsNullOrWhiteSpace(pipeName))
        {
            throw new ArgumentException("El nombre del pipe no puede estar vacío.", nameof(pipeName));
        }

        _rootPath = rootPath;
        _pipeName = pipeName;
        _isClientAllowed = isClientAllowed ?? PipeClientSessionGuard.IsActiveConsoleSessionClient;
    }

    public Task Started => _started.Task;

    public void Dispose()
    {
        _operations.Dispose();
    }

    [SuppressMessage(
        "Design",
        "CA1031:Do not catch general exception types",
        Justification = "Un cliente defectuoso no debe terminar el ayudante de limpieza.")]
    public async Task RunAsync(CancellationToken stoppingToken)
    {
        while (!stoppingToken.IsCancellationRequested)
        {
            await using var pipe = CreatePipe();
            _started.TrySetResult(true);

            try
            {
                await pipe.WaitForConnectionAsync(stoppingToken).ConfigureAwait(false);
            }
            catch (OperationCanceledException) when (stoppingToken.IsCancellationRequested)
            {
                break;
            }

            try
            {
                await HandleConnectionAsync(pipe, stoppingToken).ConfigureAwait(false);
            }
            catch (OperationCanceledException) when (stoppingToken.IsCancellationRequested)
            {
                break;
            }
            catch (InvalidDataException exception)
            {
                Trace.TraceWarning("Petición no válida para el ayudante de limpieza: {0}", exception.Message);
            }
            catch (IOException)
            {
                // El cliente cerró la conexión; el ayudante sigue disponible.
            }
            catch (Exception exception)
            {
                Trace.TraceError("Fallo inesperado del ayudante de limpieza: {0}", exception.GetType().Name);
            }
        }
    }

    [SuppressMessage(
        "Design",
        "CA1031:Do not catch general exception types",
        Justification = "Una petición defectuosa debe recibir un error sin tumbar el ayudante.")]
    private async Task HandleConnectionAsync(
        NamedPipeServerStream pipe,
        CancellationToken stoppingToken)
    {
        if (!_isClientAllowed(pipe.SafePipeHandle))
        {
            Trace.TraceWarning(
                "Se rechazó una conexión al ayudante de limpieza porque el cliente no pertenece a la sesión interactiva activa.");
            return;
        }

        var requestPayload = await IpcFrameCodec.ReadFrameAsync(
                pipe,
                CleanupHelperProtocol.MaxRequestBytes,
                stoppingToken)
            .ConfigureAwait(false);

        if (requestPayload is null)
        {
            return;
        }

        CleanupHelperResponse response;

        try
        {
            var request = JsonSerializer.Deserialize<CleanupHelperRequest>(
                requestPayload,
                CleanupHelperProtocol.JsonOptions);
            response = await DispatchAsync(request, stoppingToken).ConfigureAwait(false);
        }
        catch (JsonException)
        {
            response = Error(CleanupHelperProtocol.ErrorInvalidRequest, "La petición del ayudante no es válida.");
        }
        catch (OperationCanceledException) when (stoppingToken.IsCancellationRequested)
        {
            throw;
        }
        catch (Exception exception)
        {
            Trace.TraceError("Error del ayudante de limpieza: {0}", exception.GetType().Name);
            response = Error(
                CleanupHelperProtocol.ErrorInvalidRequest,
                "No se pudo completar la operación de limpieza.");
        }

        var responsePayload = JsonSerializer.SerializeToUtf8Bytes(
            response,
            CleanupHelperProtocol.JsonOptions);
        await IpcFrameCodec.WriteFrameAsync(
                pipe,
                responsePayload,
                CleanupHelperProtocol.MaxResponseBytes,
                CancellationToken.None)
            .ConfigureAwait(false);
    }

    private async Task<CleanupHelperResponse> DispatchAsync(
        CleanupHelperRequest? request,
        CancellationToken stoppingToken)
    {
        if (request is null
            || !string.Equals(
                request.ProtocolVersion,
                CleanupHelperProtocol.Version,
                StringComparison.Ordinal))
        {
            return Error(CleanupHelperProtocol.ErrorInvalidRequest, "La versión del protocolo no es válida.");
        }

        if (string.Equals(request.Command, CleanupHelperProtocol.CommandPreview, StringComparison.Ordinal))
        {
            await _operations.WaitAsync(stoppingToken).ConfigureAwait(false);

            try
            {
                var preview = CleanupDirectory.Preview(_rootPath, stoppingToken);
                return new CleanupHelperResponse
                {
                    ProtocolVersion = CleanupHelperProtocol.Version,
                    Kind = CleanupHelperProtocol.ResponseKindPreview,
                    Success = true,
                    Available = preview.Available,
                    Files = preview.Files,
                    Bytes = preview.Bytes,
                    Message = preview.Message,
                };
            }
            finally
            {
                _operations.Release();
            }
        }

        if (string.Equals(request.Command, CleanupHelperProtocol.CommandClean, StringComparison.Ordinal))
        {
            await _operations.WaitAsync(stoppingToken).ConfigureAwait(false);

            try
            {
                var outcome = CleanupDirectory.Clean(_rootPath, CancellationToken.None);
                return new CleanupHelperResponse
                {
                    ProtocolVersion = CleanupHelperProtocol.Version,
                    Kind = CleanupHelperProtocol.ResponseKindClean,
                    Success = outcome.Success,
                    Available = outcome.Available,
                    DeletedFiles = outcome.DeletedFiles,
                    DeletedBytes = outcome.DeletedBytes,
                    SkippedFiles = outcome.SkippedFiles,
                    SkippedBytes = outcome.SkippedBytes,
                    Message = outcome.Message,
                };
            }
            finally
            {
                _operations.Release();
            }
        }

        return Error(CleanupHelperProtocol.ErrorUnknownCommand, "El comando de limpieza no existe.");
    }

    private static CleanupHelperResponse Error(string code, string message)
    {
        return new CleanupHelperResponse
        {
            ProtocolVersion = CleanupHelperProtocol.Version,
            Kind = CleanupHelperProtocol.ResponseKindError,
            Success = false,
            Error = code,
            Message = message,
        };
    }

    private NamedPipeServerStream CreatePipe() =>
        NamedPipeServerStreamAcl.Create(
            _pipeName,
            PipeDirection.InOut,
            maxNumberOfServerInstances: 1,
            PipeTransmissionMode.Byte,
            PipeOptions.Asynchronous,
            inBufferSize: 4096,
            outBufferSize: 4096,
            CreatePipeSecurity());

    private static PipeSecurity CreatePipeSecurity()
    {
        var security = new PipeSecurity();

        using (var identity = WindowsIdentity.GetCurrent())
        {
            if (identity.User is not null)
            {
                security.AddAccessRule(new PipeAccessRule(
                    identity.User,
                    PipeAccessRights.FullControl,
                    AccessControlType.Allow));
            }
        }

        security.AddAccessRule(new PipeAccessRule(
            new SecurityIdentifier(WellKnownSidType.InteractiveSid, null),
            PipeAccessRights.ReadWrite,
            AccessControlType.Allow));

        return security;
    }
}
