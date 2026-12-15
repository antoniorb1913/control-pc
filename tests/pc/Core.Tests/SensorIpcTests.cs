using System.Text;
using System.Text.Json;
using ControlPc.Core.Ipc;
using ControlPc.Core.Sensors;

namespace ControlPc.Core.Tests;

public sealed class SensorIpcTests
{
    [Theory]
    [InlineData(SensorState.Ok, "ok")]
    [InlineData(SensorState.NoDisponible, "no_disponible")]
    [InlineData(SensorState.Obsoleto, "obsoleto")]
    [InlineData(SensorState.Error, "error")]
    public void StatesAreSerializedInSnakeCase(SensorState state, string expected)
    {
        Assert.Equal($"\"{expected}\"", JsonSerializer.Serialize(state, SensorIpcProtocol.JsonOptions));
    }

    [Fact]
    public void SnapshotResponseRoundTrips()
    {
        var observedAt = new DateTimeOffset(2026, 12, 15, 20, 0, 0, TimeSpan.Zero);
        var response = new SensorPipeResponse
        {
            ProtocolVersion = SensorIpcProtocol.Version,
            Kind = SensorIpcProtocol.ResponseKindSnapshot,
            Snapshot = new SensorSnapshot(
                observedAt,
                new[]
                {
                    new SensorReading("s_1", 42.5f, SensorState.Ok, observedAt),
                    new SensorReading("s_2", null, SensorState.NoDisponible, null),
                }),
        };

        var json = JsonSerializer.Serialize(response, SensorIpcProtocol.JsonOptions);
        var roundTripped = JsonSerializer.Deserialize<SensorPipeResponse>(
            json,
            SensorIpcProtocol.JsonOptions);

        var snapshot = Assert.IsType<SensorSnapshot>(roundTripped?.Snapshot);
        Assert.Equal(SensorIpcProtocol.Version, roundTripped!.ProtocolVersion);
        Assert.Equal(SensorIpcProtocol.ResponseKindSnapshot, roundTripped.Kind);
        Assert.Equal(observedAt, snapshot.LastSuccessAtUtc);
        Assert.Collection(
            snapshot.Readings,
            reading =>
            {
                Assert.Equal("s_1", reading.Id);
                Assert.Equal(42.5f, reading.Value);
                Assert.Equal(SensorState.Ok, reading.State);
                Assert.Equal(observedAt, reading.ObservedAtUtc);
            },
            reading =>
            {
                Assert.Equal("s_2", reading.Id);
                Assert.Null(reading.Value);
                Assert.Equal(SensorState.NoDisponible, reading.State);
                Assert.Null(reading.ObservedAtUtc);
            });
    }

    [Fact]
    public async Task FrameRoundTripsAndSignalizesCleanEof()
    {
        using var stream = new MemoryStream();
        var payload = Encoding.UTF8.GetBytes("hola");

        await SensorIpcFrameCodec.WriteFrameAsync(
            stream,
            payload,
            maxPayloadLength: 1024,
            CancellationToken.None);
        stream.Position = 0;

        var read = await SensorIpcFrameCodec.ReadFrameAsync(
            stream,
            maxPayloadLength: 1024,
            CancellationToken.None);

        Assert.Equal(payload, read);
        Assert.Null(await SensorIpcFrameCodec.ReadFrameAsync(
            stream,
            maxPayloadLength: 1024,
            CancellationToken.None));
    }

    [Fact]
    public async Task OversizedFrameIsRejected()
    {
        using var stream = new MemoryStream();
        await SensorIpcFrameCodec.WriteFrameAsync(
            stream,
            new byte[5],
            maxPayloadLength: 5,
            CancellationToken.None);
        stream.Position = 0;

        await Assert.ThrowsAsync<InvalidDataException>(() => SensorIpcFrameCodec.ReadFrameAsync(
            stream,
            maxPayloadLength: 4,
            CancellationToken.None));
    }

    [Fact]
    public async Task TruncatedHeaderIsRejected()
    {
        using var stream = new MemoryStream(new byte[] { 1, 2 });

        await Assert.ThrowsAsync<EndOfStreamException>(() => SensorIpcFrameCodec.ReadFrameAsync(
            stream,
            maxPayloadLength: 1024,
            CancellationToken.None));
    }
}
