using ControlPc.Core.Cleanup;
using Microsoft.Extensions.Hosting;

namespace ControlPc.CleanupHelper;

internal sealed class CleanupHelperWorker : BackgroundService
{
    private readonly string _windowsTempPath;
    private CleanupPipeServer? _server;

    public CleanupHelperWorker()
    {
        var windowsDirectory = Environment.GetFolderPath(Environment.SpecialFolder.Windows);
        _windowsTempPath = Path.Combine(windowsDirectory, "Temp");
    }

    protected override async Task ExecuteAsync(CancellationToken stoppingToken)
    {
        _server = new CleanupPipeServer(_windowsTempPath, CleanupHelperProtocol.PipeName);

        try
        {
            await _server.RunAsync(stoppingToken).ConfigureAwait(false);
        }
        catch (OperationCanceledException) when (stoppingToken.IsCancellationRequested)
        {
            // La cancelación es el apagado normal del servicio.
        }
    }

    public override void Dispose()
    {
        _server?.Dispose();
        _server = null;
        base.Dispose();
    }
}
