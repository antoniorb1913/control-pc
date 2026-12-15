using ControlPc.Core;

namespace ControlPc.SensorService.Sensors;

internal sealed partial class SensorMonitoringService : BackgroundService
{
    private readonly SensorRuntime _runtime;
    private readonly SensorServiceOptions _options;
    private readonly ILogger<SensorMonitoringService> _logger;

    public SensorMonitoringService(
        SensorRuntime runtime,
        SensorServiceOptions options,
        ILogger<SensorMonitoringService> logger)
    {
        _runtime = runtime;
        _options = options;
        _logger = logger;
    }

    public override async Task StartAsync(CancellationToken cancellationToken)
    {
        await _runtime.RefreshAsync(cancellationToken).ConfigureAwait(false);
        LogServiceStarted(_logger, ProductInfo.ServiceName, _options.SampleIntervalMilliseconds);
        await base.StartAsync(cancellationToken).ConfigureAwait(false);
    }

    protected override async Task ExecuteAsync(CancellationToken stoppingToken)
    {
        using var timer = new PeriodicTimer(_options.SampleInterval);

        try
        {
            while (await timer.WaitForNextTickAsync(stoppingToken).ConfigureAwait(false))
            {
                await _runtime.RefreshAsync(stoppingToken).ConfigureAwait(false);
            }
        }
        catch (OperationCanceledException) when (stoppingToken.IsCancellationRequested)
        {
            // La cancelación es el apagado normal del servicio.
        }
    }

    [LoggerMessage(
        EventId = 4001,
        Level = LogLevel.Information,
        Message = "{ServiceName} iniciado; lectura de sensores cada {SampleIntervalMilliseconds} ms.")]
    private static partial void LogServiceStarted(
        ILogger logger,
        string serviceName,
        int sampleIntervalMilliseconds);
}
