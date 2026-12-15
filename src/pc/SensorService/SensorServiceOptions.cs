namespace ControlPc.SensorService;

internal sealed record SensorServiceOptions
{
    public const int DefaultSampleIntervalMilliseconds = 1000;
    public const int MinimumSampleIntervalMilliseconds = 250;
    public const int MaximumSampleIntervalMilliseconds = 60000;

    public int SampleIntervalMilliseconds { get; init; } = DefaultSampleIntervalMilliseconds;

    public TimeSpan SampleInterval => TimeSpan.FromMilliseconds(SampleIntervalMilliseconds);

    public SensorServiceOptions Validate()
    {
        if (SampleIntervalMilliseconds is < MinimumSampleIntervalMilliseconds or > MaximumSampleIntervalMilliseconds)
        {
            throw new ArgumentOutOfRangeException(
                nameof(SampleIntervalMilliseconds),
                SampleIntervalMilliseconds,
                $"El intervalo de muestreo debe estar entre {MinimumSampleIntervalMilliseconds} y {MaximumSampleIntervalMilliseconds} ms.");
        }

        return this;
    }
}
