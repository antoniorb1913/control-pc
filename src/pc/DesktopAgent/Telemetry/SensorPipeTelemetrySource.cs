using ControlPc.Core.Ipc;

namespace ControlPc.DesktopAgent.Telemetry;

internal sealed class SensorPipeTelemetrySource : ITelemetrySource
{
    private static readonly TimeSpan ReadTimeout = TimeSpan.FromSeconds(2);

    private SensorPipeClient? _client;

    public async Task<TelemetrySourceSample> ReadAsync(CancellationToken cancellationToken)
    {
        using var timeout = CancellationTokenSource.CreateLinkedTokenSource(cancellationToken);
        timeout.CancelAfter(ReadTimeout);

        try
        {
            _client ??= new SensorPipeClient();

            if (!_client.IsConnected)
            {
                await _client.ConnectAsync(timeout.Token).ConfigureAwait(false);
            }

            var catalog = await _client.GetCatalogAsync(timeout.Token).ConfigureAwait(false);
            var snapshot = await _client.GetSnapshotAsync(timeout.Token).ConfigureAwait(false);
            return new TelemetrySourceSample(catalog, snapshot);
        }
        catch
        {
            await ResetClientAsync().ConfigureAwait(false);
            throw;
        }
    }

    public async ValueTask DisposeAsync()
    {
        await ResetClientAsync().ConfigureAwait(false);
    }

    private async Task ResetClientAsync()
    {
        var client = _client;
        _client = null;

        if (client is not null)
        {
            await client.DisposeAsync().ConfigureAwait(false);
        }
    }
}
