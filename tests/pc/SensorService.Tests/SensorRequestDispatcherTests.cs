using System.Text;
using System.Text.Json;
using ControlPc.Core.Ipc;
using ControlPc.Core.Sensors;
using ControlPc.SensorService.Ipc;
using ControlPc.SensorService.Sensors;
using Microsoft.Extensions.Logging.Abstractions;

namespace ControlPc.SensorService.Tests;

public sealed class SensorRequestDispatcherTests
{
    [Fact]
    public async Task CatalogCommandReturnsTheCurrentCatalog()
    {
        var (dispatcher, descriptor) = await CreateDispatcherAsync();

        var response = dispatcher.Handle(CreateRequest(SensorIpcProtocol.CommandGetCatalog));
        var catalog = Assert.IsType<SensorCatalog>(response.Catalog);

        Assert.Equal(SensorIpcProtocol.Version, response.ProtocolVersion);
        Assert.Equal(SensorIpcProtocol.ResponseKindCatalog, response.Kind);
        Assert.Equal(descriptor, Assert.Single(catalog.Sensors));
    }

    [Fact]
    public async Task SnapshotCommandReturnsTheCurrentReadings()
    {
        var (dispatcher, descriptor) = await CreateDispatcherAsync();

        var response = dispatcher.Handle(CreateRequest(SensorIpcProtocol.CommandGetSnapshot));
        var snapshot = Assert.IsType<SensorSnapshot>(response.Snapshot);
        var reading = Assert.Single(snapshot.Readings);

        Assert.Equal(SensorIpcProtocol.ResponseKindSnapshot, response.Kind);
        Assert.Equal(descriptor.Id, reading.Id);
        Assert.Equal(SensorState.Ok, reading.State);
        Assert.Equal(42.5f, reading.Value);
    }

    [Fact]
    public async Task StatusCommandReturnsTheRuntimeStatus()
    {
        var (dispatcher, _) = await CreateDispatcherAsync();

        var response = dispatcher.Handle(CreateRequest(SensorIpcProtocol.CommandGetStatus));
        var status = Assert.IsType<SensorServiceStatus>(response.Status);

        Assert.Equal(SensorIpcProtocol.ResponseKindStatus, response.Kind);
        Assert.Equal("Fake source", status.SourceName);
        Assert.True(status.IsInitialized);
        Assert.Equal(1, status.SensorCount);
    }

    [Fact]
    public async Task InvalidJsonReturnsAnInvalidRequestError()
    {
        var (dispatcher, _) = await CreateDispatcherAsync();

        var response = dispatcher.Handle(Encoding.UTF8.GetBytes("{"));
        var error = Assert.IsType<SensorPipeError>(response.Error);

        Assert.Equal(SensorIpcProtocol.ResponseKindError, response.Kind);
        Assert.Equal(SensorIpcProtocol.ErrorInvalidRequest, error.Code);
    }

    [Fact]
    public async Task UnsupportedProtocolReturnsAnError()
    {
        var (dispatcher, _) = await CreateDispatcherAsync();

        var response = dispatcher.Handle(
            JsonSerializer.SerializeToUtf8Bytes(
                new SensorPipeRequest("v0", SensorIpcProtocol.CommandGetCatalog),
                SensorIpcProtocol.JsonOptions));
        var error = Assert.IsType<SensorPipeError>(response.Error);

        Assert.Equal(SensorIpcProtocol.ErrorUnsupportedProtocol, error.Code);
    }

    [Fact]
    public async Task UnknownCommandReturnsAnError()
    {
        var (dispatcher, _) = await CreateDispatcherAsync();

        var response = dispatcher.Handle(
            JsonSerializer.SerializeToUtf8Bytes(
                new SensorPipeRequest(SensorIpcProtocol.Version, "hack"),
                SensorIpcProtocol.JsonOptions));
        var error = Assert.IsType<SensorPipeError>(response.Error);

        Assert.Equal(SensorIpcProtocol.ErrorUnknownCommand, error.Code);
    }

    [Fact]
    public async Task MissingCommandReturnsAnError()
    {
        var (dispatcher, _) = await CreateDispatcherAsync();

        var response = dispatcher.Handle(
            JsonSerializer.SerializeToUtf8Bytes(
                new SensorPipeRequest(SensorIpcProtocol.Version, " "),
                SensorIpcProtocol.JsonOptions));
        var error = Assert.IsType<SensorPipeError>(response.Error);

        Assert.Equal(SensorIpcProtocol.ErrorInvalidRequest, error.Code);
    }

    private static async Task<(SensorRequestDispatcher Dispatcher, SensorDescriptor Descriptor)>
        CreateDispatcherAsync()
    {
        var descriptor = TestSensors.Descriptor();
        var source = new FakeSensorSource().Enqueue(TestSensors.Ok(descriptor, 42.5f));
        var runtime = new SensorRuntime(
            source,
            new SensorServiceOptions(),
            NullLogger<SensorRuntime>.Instance);
        await runtime.RefreshAsync(CancellationToken.None);

        return (new SensorRequestDispatcher(runtime), descriptor);
    }

    private static byte[] CreateRequest(string command) =>
        JsonSerializer.SerializeToUtf8Bytes(
            new SensorPipeRequest(SensorIpcProtocol.Version, command),
            SensorIpcProtocol.JsonOptions);
}
