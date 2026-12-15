using ControlPc.SensorService.Sensors;

namespace ControlPc.SensorService.Tests;

internal sealed class FakeSensorSource : ISensorSource
{
    private readonly Queue<Func<Task<IReadOnlyList<SensorObservation>>>> _responses = new();

    public SensorSourceInfo Info { get; set; } = new("Fake source", true, true, "2.2.0.0");

    public int ReadCount { get; private set; }

    public FakeSensorSource Enqueue(params SensorObservation[] observations)
    {
        _responses.Enqueue(() => Task.FromResult<IReadOnlyList<SensorObservation>>(observations));
        return this;
    }

    public FakeSensorSource EnqueueException(Exception exception)
    {
        _responses.Enqueue(() => Task.FromException<IReadOnlyList<SensorObservation>>(exception));
        return this;
    }

    public Task<IReadOnlyList<SensorObservation>> ReadAsync(CancellationToken cancellationToken)
    {
        cancellationToken.ThrowIfCancellationRequested();
        ReadCount++;

        if (_responses.Count == 0)
        {
            throw new InvalidOperationException("No hay respuestas configuradas para la fuente falsa.");
        }

        return _responses.Dequeue()();
    }

    public ValueTask DisposeAsync() => ValueTask.CompletedTask;
}
