using System.Threading.Channels;
using ControlPc.Protocol.V1;

namespace ControlPc.DesktopAgent.Telemetry;

internal sealed class TelemetrySession : IDisposable
{
    private const int QueueCapacity = 32;

    private readonly TelemetryHub _hub;
    private readonly Channel<ServerMessage> _outgoing;
    private readonly CancellationTokenSource _abortCts = new();

    internal TelemetrySession(TelemetryHub hub, string deviceId)
    {
        _hub = hub;
        DeviceId = deviceId;
        _outgoing = Channel.CreateBounded<ServerMessage>(
            new BoundedChannelOptions(QueueCapacity)
            {
                FullMode = BoundedChannelFullMode.Wait,
                SingleReader = true,
                SingleWriter = false
            });
        Subscription = TelemetrySubscription.All;
    }

    public ChannelReader<ServerMessage> Outgoing => _outgoing.Reader;

    public string DeviceId { get; }

    public CancellationToken CancellationToken => _abortCts.Token;

    internal TelemetrySubscription Subscription { get; set; }

    public void UpdateSubscription(TelemetrySubscription subscription)
    {
        _hub.UpdateSubscription(this, subscription);
    }

    public void RequestSnapshot()
    {
        _hub.RequestSnapshot(this);
    }

    public void ReportError(string code, string message)
    {
        _hub.SendError(this, code, message);
    }

    public void Dispose()
    {
        _hub.Disconnect(this);
        _abortCts.Dispose();
    }

    internal bool TryEnqueue(ServerMessage message)
    {
        return _outgoing.Writer.TryWrite(message);
    }

    internal void Complete()
    {
        _outgoing.Writer.TryComplete();
    }

    internal void Abort()
    {
        _abortCts.Cancel();
        _outgoing.Writer.TryComplete();
    }
}
