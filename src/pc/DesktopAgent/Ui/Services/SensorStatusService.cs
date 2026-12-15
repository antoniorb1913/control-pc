using System.IO;
using ControlPc.Core.Ipc;
using ControlPc.Core.Sensors;

namespace ControlPc.DesktopAgent.Ui.Services;

internal sealed record SensorStatusResult(
    SensorServiceStatus? Status,
    string? ErrorMessage);

internal interface ISensorStatusService
{
    Task<SensorStatusResult> GetStatusAsync(CancellationToken cancellationToken);
}

internal sealed class SensorStatusService : ISensorStatusService
{
    private static readonly TimeSpan ConnectionTimeout = TimeSpan.FromMilliseconds(750);

    public async Task<SensorStatusResult> GetStatusAsync(CancellationToken cancellationToken)
    {
        using var timeout = CancellationTokenSource.CreateLinkedTokenSource(cancellationToken);
        timeout.CancelAfter(ConnectionTimeout);

        try
        {
            await using var client = new SensorPipeClient();
            await client.ConnectAsync(timeout.Token).ConfigureAwait(false);
            var status = await client.GetStatusAsync(timeout.Token).ConfigureAwait(false);
            return new SensorStatusResult(status, null);
        }
        catch (OperationCanceledException) when (!cancellationToken.IsCancellationRequested)
        {
            return new SensorStatusResult(
                null,
                "El servicio de sensores no respondió a tiempo. Puede estar detenido.");
        }
        catch (IOException)
        {
            return new SensorStatusResult(
                null,
                "No se pudo conectar con el servicio de sensores. Comprueba que esté iniciado.");
        }
        catch (UnauthorizedAccessException)
        {
            return new SensorStatusResult(
                null,
                "Windows no permitió abrir el canal local del servicio de sensores.");
        }
        catch (SensorPipeException)
        {
            return new SensorStatusResult(
                null,
                "El servicio de sensores está conectado, pero devolvió un error al consultar su estado.");
        }
        catch (InvalidDataException)
        {
            return new SensorStatusResult(
                null,
                "La respuesta del servicio de sensores no tiene el formato esperado.");
        }
    }
}
