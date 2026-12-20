using System.Diagnostics;
using System.Diagnostics.CodeAnalysis;
using ControlPc.DesktopAgent.Storage;

namespace ControlPc.DesktopAgent.Files;

internal static class FileAudit
{
    [SuppressMessage(
        "Design",
        "CA1031:Do not catch general exception types",
        Justification = "La auditoría no debe convertir una operación de archivos ya aplicada en un error para el usuario.")]
    public static async Task RecordAsync(
        AgentStorage storage,
        TimeProvider timeProvider,
        string eventType,
        string? deviceId,
        string? detail,
        CancellationToken cancellationToken)
    {
        ArgumentNullException.ThrowIfNull(storage);
        ArgumentNullException.ThrowIfNull(timeProvider);
        ArgumentException.ThrowIfNullOrWhiteSpace(eventType);

        try
        {
            await storage.AddAuditAsync(
                    timeProvider.GetUtcNow(),
                    eventType,
                    deviceId,
                    detail,
                    cancellationToken)
                .ConfigureAwait(false);
        }
        catch (Exception exception)
        {
            Trace.TraceError(
                "No se pudo registrar la auditoría de archivos ({0}): {1}",
                eventType,
                exception.GetType().Name);
        }
    }
}
