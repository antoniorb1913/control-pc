using ControlPc.Core;

namespace ControlPc.SensorService;

public sealed partial class Worker(ILogger<Worker> logger) : BackgroundService
{
    protected override async Task ExecuteAsync(CancellationToken stoppingToken)
    {
        LogServiceStarted(logger, ProductInfo.ServiceName);

        try
        {
            await Task.Delay(Timeout.InfiniteTimeSpan, stoppingToken);
        }
        catch (OperationCanceledException)
        {
            // La cancelación es el apagado normal del worker.
        }
    }

    [LoggerMessage(
        EventId = 1,
        Level = LogLevel.Information,
        Message = "{ServiceName} iniciado: esqueleto sin lectura de hardware todavía.")]
    private static partial void LogServiceStarted(ILogger logger, string serviceName);
}
