using System.Diagnostics;

namespace ControlPc.DesktopAgent.Ui.Services;

internal sealed class SensorServiceReadiness
{
    private static readonly TimeSpan PollInterval = TimeSpan.FromMilliseconds(200);
    private readonly ISensorStatusService _statusService;

    public SensorServiceReadiness(ISensorStatusService statusService)
    {
        ArgumentNullException.ThrowIfNull(statusService);
        _statusService = statusService;
    }

    public async Task<bool> WaitUntilAvailableAsync(
        TimeSpan timeout,
        CancellationToken cancellationToken = default)
    {
        ArgumentOutOfRangeException.ThrowIfLessThanOrEqual(timeout, TimeSpan.Zero);
        var stopwatch = Stopwatch.StartNew();

        while (true)
        {
            var result = await _statusService.GetStatusAsync(cancellationToken).ConfigureAwait(false);
            if (result.Status is not null)
            {
                return true;
            }

            var remaining = timeout - stopwatch.Elapsed;
            if (remaining <= TimeSpan.Zero)
            {
                return false;
            }

            var delay = remaining < PollInterval ? remaining : PollInterval;
            await Task.Delay(delay, cancellationToken).ConfigureAwait(false);
        }
    }
}
