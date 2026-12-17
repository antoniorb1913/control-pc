namespace ControlPc.DesktopAgent.Telemetry;

internal sealed class CompositeTelemetrySampleRecorder : ITelemetrySampleRecorder
{
    private readonly IReadOnlyList<ITelemetrySampleRecorder> _recorders;

    public CompositeTelemetrySampleRecorder(params ITelemetrySampleRecorder[] recorders)
    {
        ArgumentNullException.ThrowIfNull(recorders);

        if (recorders.Length == 0)
        {
            throw new ArgumentException("Debe indicarse al menos un registrador de muestras.", nameof(recorders));
        }

        if (recorders.Any(recorder => recorder is null))
        {
            throw new ArgumentException("Los registradores de muestras no pueden ser nulos.", nameof(recorders));
        }

        _recorders = recorders;
    }

    public async ValueTask RecordAsync(TelemetrySample sample, CancellationToken cancellationToken)
    {
        ArgumentNullException.ThrowIfNull(sample);

        foreach (var recorder in _recorders)
        {
            await recorder.RecordAsync(sample, cancellationToken).ConfigureAwait(false);
        }
    }
}
