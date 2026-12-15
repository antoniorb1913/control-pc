using System.Text.Json;
using ControlPc.Core.Ipc;
using ControlPc.SensorService.Sensors;

namespace ControlPc.SensorService.Ipc;

internal sealed class SensorRequestDispatcher
{
    private readonly SensorRuntime _runtime;

    public SensorRequestDispatcher(SensorRuntime runtime)
    {
        _runtime = runtime;
    }

    public SensorPipeResponse Handle(ReadOnlyMemory<byte> payload)
    {
        SensorPipeRequest? request;

        try
        {
            request = JsonSerializer.Deserialize<SensorPipeRequest>(
                payload.Span,
                SensorIpcProtocol.JsonOptions);
        }
        catch (JsonException)
        {
            return Error(SensorIpcProtocol.ErrorInvalidRequest, "La petición no es un JSON válido.");
        }

        if (request is null)
        {
            return Error(SensorIpcProtocol.ErrorInvalidRequest, "La petición está vacía.");
        }

        if (!string.Equals(request.ProtocolVersion, SensorIpcProtocol.Version, StringComparison.Ordinal))
        {
            return Error(
                SensorIpcProtocol.ErrorUnsupportedProtocol,
                $"Versión de protocolo no compatible; el servicio usa '{SensorIpcProtocol.Version}'.");
        }

        if (string.IsNullOrWhiteSpace(request.Command))
        {
            return Error(SensorIpcProtocol.ErrorInvalidRequest, "La petición no incluye un comando.");
        }

        return request.Command switch
        {
            SensorIpcProtocol.CommandGetCatalog => new SensorPipeResponse
            {
                ProtocolVersion = SensorIpcProtocol.Version,
                Kind = SensorIpcProtocol.ResponseKindCatalog,
                Catalog = _runtime.GetCatalog(),
            },
            SensorIpcProtocol.CommandGetSnapshot => new SensorPipeResponse
            {
                ProtocolVersion = SensorIpcProtocol.Version,
                Kind = SensorIpcProtocol.ResponseKindSnapshot,
                Snapshot = _runtime.GetSnapshot(),
            },
            SensorIpcProtocol.CommandGetStatus => new SensorPipeResponse
            {
                ProtocolVersion = SensorIpcProtocol.Version,
                Kind = SensorIpcProtocol.ResponseKindStatus,
                Status = _runtime.GetStatus(),
            },
            _ => Error(SensorIpcProtocol.ErrorUnknownCommand, "El comando solicitado no está soportado."),
        };
    }

    private static SensorPipeResponse Error(string code, string message) => new()
    {
        ProtocolVersion = SensorIpcProtocol.Version,
        Kind = SensorIpcProtocol.ResponseKindError,
        Error = new SensorPipeError(code, message),
    };
}
