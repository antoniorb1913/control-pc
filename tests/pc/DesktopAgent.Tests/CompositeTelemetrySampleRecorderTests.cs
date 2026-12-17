using ControlPc.DesktopAgent.Telemetry;

namespace ControlPc.DesktopAgent.Tests;

public sealed class CompositeTelemetrySampleRecorderTests
{
    [Fact]
    public async Task SendsEachSampleToEveryRecorderInOrder()
    {
        var calls = new List<string>();
        var recorder =
            new CompositeTelemetrySampleRecorder(
                new RecordingRecorder("historial", calls),
                new RecordingRecorder("alertas", calls));
        var sample = new TelemetrySample(DateTimeOffset.UnixEpoch, [], []);

        await recorder.RecordAsync(sample, CancellationToken.None);

        Assert.Equal(2, calls.Count);
        Assert.Equal("historial", calls[0]);
        Assert.Equal("alertas", calls[1]);
    }

    private sealed class RecordingRecorder : ITelemetrySampleRecorder
    {
        private readonly string _name;
        private readonly List<string> _calls;

        public RecordingRecorder(string name, List<string> calls)
        {
            _name = name;
            _calls = calls;
        }

        public ValueTask RecordAsync(TelemetrySample sample, CancellationToken cancellationToken)
        {
            _calls.Add(_name);
            return ValueTask.CompletedTask;
        }
    }
}
