using System.Net;
using System.Net.Http;
using System.Net.Http.Headers;
using System.Net.Http.Json;
using ControlPc.DesktopAgent.Api;
using ControlPc.DesktopAgent.Devices;
using ControlPc.DesktopAgent.Pairing;
using ControlPc.Protocol.V1;

namespace ControlPc.DesktopAgent.Tests;

public sealed class TelemetryWebSocketTests
{
    [Fact]
    public async Task TelemetryRouteRequiresBearerMonitorTokenAndWebSocketUpgrade()
    {
        await using var fixture = await AgentApiFixture.CreateAsync();
        var filesDevice = await PairAsync(fixture, DevicePermissions.Files, "Móvil archivos");
        var monitorDevice = await PairAsync(fixture, DevicePermissions.Monitor, "Móvil monitor");

        using var withoutToken = await GetTelemetryAsync(fixture);
        using var tokenInQuery = await GetTelemetryAsync(
            fixture,
            token: null,
            query: $"?token={Uri.EscapeDataString(monitorDevice.Token)}");
        using var filesToken = await GetTelemetryAsync(fixture, filesDevice.Token);
        using var monitorToken = await GetTelemetryAsync(fixture, monitorDevice.Token);

        Assert.Equal(HttpStatusCode.Unauthorized, withoutToken.StatusCode);
        Assert.Equal(
            "Bearer",
            withoutToken.Headers.GetValues("WWW-Authenticate").Single());
        Assert.Equal(HttpStatusCode.Unauthorized, tokenInQuery.StatusCode);
        Assert.Equal(HttpStatusCode.Forbidden, filesToken.StatusCode);
        Assert.Equal(HttpStatusCode.BadRequest, monitorToken.StatusCode);

        var filesError = await filesToken.Content.ReadFromJsonAsync<AgentApiError>(AgentJson.Options);
        var websocketError = await monitorToken.Content.ReadFromJsonAsync<AgentApiError>(AgentJson.Options);
        Assert.Equal("forbidden", filesError?.Error);
        Assert.Equal("websocket_required", websocketError?.Error);
    }

    [Fact]
    public async Task WebSocketSendsSnapshotsAndDeltasAndAcceptsSubscriptions()
    {
        await using var fixture = await AgentApiFixture.CreateAsync();
        fixture.TelemetrySource.SetSample(TelemetrySamples.Standard());
        fixture.TelemetryVolumes.SetVolumes(TelemetrySamples.Volume());
        var device = await PairAsync(fixture, DevicePermissions.Monitor, "Móvil monitor");
        await using var telemetryClient = await TelemetryTestClient.ConnectAsync(
            fixture,
            device.Token,
            CancellationToken.None);

        var helloMessage = await telemetryClient.ReceiveAsync();
        Assert.Equal(ServerMessage.PayloadOneofCase.Hello, helloMessage.PayloadCase);
        Assert.Equal("1", helloMessage.Hello.ProtocolVersion);
        Assert.Equal("v1", helloMessage.Hello.ApiVersion);

        var initialMessage = await telemetryClient.ReceiveAsync();
        Assert.Equal(ServerMessage.PayloadOneofCase.Snapshot, initialMessage.PayloadCase);
        Assert.Equal(TelemetryAvailability.Starting, initialMessage.Snapshot.Status.Availability);
        Assert.Empty(initialMessage.Snapshot.Sensors);

        var availableMessage = await telemetryClient.WaitForAsync(
            message => message.PayloadCase == ServerMessage.PayloadOneofCase.Snapshot
                && message.Snapshot.Status.Availability == TelemetryAvailability.Available);
        var available = availableMessage.Snapshot;

        Assert.Contains(
            available.Sensors,
            descriptor => descriptor.Id == TelemetrySamples.CpuTemperatureId
                && descriptor.Unit == "°C");
        Assert.Contains(
            available.Volumes,
            volume => volume.DriveLetter == "C:"
                && volume.TemperatureSensorId == TelemetrySamples.SsdTemperatureId);

        var subscriptionRequest = new ClientMessage
        {
            Subscribe = new Subscribe
            {
                Subscription = new Subscription
                {
                    AllSensors = false,
                    IncludeVolumes = true
                }
            }
        };
        subscriptionRequest.Subscribe.Subscription.HardwareGroups.Add("cpu");
        await telemetryClient.SendAsync(subscriptionRequest);

        var subscribedMessage = await telemetryClient.WaitForAsync(
            message => message.PayloadCase == ServerMessage.PayloadOneofCase.Subscribed);
        Assert.Equal(
            ["cpu"],
            subscribedMessage.Subscribed.Subscription.HardwareGroups);
        Assert.True(subscribedMessage.Subscribed.Subscription.IncludeVolumes);

        var subscriptionSnapshotMessage = await telemetryClient.ReceiveAsync();
        Assert.Equal(ServerMessage.PayloadOneofCase.Snapshot, subscriptionSnapshotMessage.PayloadCase);
        var subscriptionSnapshot = subscriptionSnapshotMessage.Snapshot;
        Assert.Equal(
            [TelemetrySamples.CpuTemperatureId, TelemetrySamples.CpuLoadId],
            subscriptionSnapshot.Readings.Select(reading => reading.Id).ToArray());
        Assert.Single(subscriptionSnapshot.Volumes);

        fixture.TelemetrySource.SetSample(TelemetrySamples.Standard(cpuTemperature: 69));

        var deltaMessage = await telemetryClient.WaitForAsync(
            message => message.PayloadCase == ServerMessage.PayloadOneofCase.Delta
                && message.Delta.Readings.Any(reading =>
                    reading.Id == TelemetrySamples.CpuTemperatureId));
        var deltaReading = deltaMessage.Delta.Readings.Single(reading =>
            reading.Id == TelemetrySamples.CpuTemperatureId);
        Assert.Equal(69d, deltaReading.Value, 3);

        await telemetryClient.SendAsync(new ClientMessage
        {
            RequestSnapshot = new RequestSnapshot()
        });

        var refreshedMessage = await telemetryClient.WaitForAsync(
            message => message.PayloadCase == ServerMessage.PayloadOneofCase.Snapshot
                && message.Snapshot.Status.Availability == TelemetryAvailability.Available
                && message.Snapshot.Readings.Any(reading =>
                    reading.Id == TelemetrySamples.CpuTemperatureId
                    && Math.Abs(reading.Value - 69) < 0.01));
        Assert.Single(refreshedMessage.Snapshot.Volumes);
    }

    [Fact]
    public async Task WebSocketReportsInvalidSubscriptionAndKeepsConnectionUsable()
    {
        await using var fixture = await AgentApiFixture.CreateAsync();
        fixture.TelemetrySource.SetSample(TelemetrySamples.Standard());
        fixture.TelemetryVolumes.SetVolumes(TelemetrySamples.Volume());
        var device = await PairAsync(fixture, DevicePermissions.Monitor, "Móvil monitor");
        await using var telemetryClient = await TelemetryTestClient.ConnectAsync(
            fixture,
            device.Token,
            CancellationToken.None);

        _ = await telemetryClient.ReceiveAsync();
        _ = await telemetryClient.WaitForAsync(
            message => message.PayloadCase == ServerMessage.PayloadOneofCase.Snapshot
                && message.Snapshot.Status.Availability == TelemetryAvailability.Available);

        var invalidSubscription = new ClientMessage
        {
            Subscribe = new Subscribe
            {
                Subscription = new Subscription
                {
                    AllSensors = false
                }
            }
        };

        for (var index = 0; index < 33; index++)
        {
            invalidSubscription.Subscribe.Subscription.HardwareGroups.Add($"group-{index}");
        }

        await telemetryClient.SendAsync(invalidSubscription);

        var errorMessage = await telemetryClient.WaitForAsync(
            message => message.PayloadCase == ServerMessage.PayloadOneofCase.Error);
        Assert.Equal("invalid_subscription", errorMessage.Error.Code);
        Assert.Contains("32", errorMessage.Error.Message, StringComparison.Ordinal);

        await telemetryClient.SendAsync(new ClientMessage
        {
            RequestSnapshot = new RequestSnapshot()
        });

        var snapshotMessage = await telemetryClient.WaitForAsync(
            message => message.PayloadCase == ServerMessage.PayloadOneofCase.Snapshot
                && message.Snapshot.Status.Availability == TelemetryAvailability.Available);
        Assert.Equal(3, snapshotMessage.Snapshot.Readings.Count);
        Assert.Single(snapshotMessage.Snapshot.Volumes);
    }

    [Fact]
    public async Task RevokingDeviceClosesActiveWebSocket()
    {
        await using var fixture = await AgentApiFixture.CreateAsync();
        fixture.TelemetrySource.SetSample(TelemetrySamples.Standard());
        fixture.TelemetryVolumes.SetVolumes(TelemetrySamples.Volume());
        var device = await PairAsync(fixture, DevicePermissions.Monitor, "Móvil monitor");
        await using var telemetryClient = await TelemetryTestClient.ConnectAsync(
            fixture,
            device.Token,
            CancellationToken.None);

        _ = await telemetryClient.ReceiveAsync();
        _ = await telemetryClient.WaitForAsync(
            message => message.PayloadCase == ServerMessage.PayloadOneofCase.Snapshot
                && message.Snapshot.Status.Availability == TelemetryAvailability.Available);

        Assert.True(await fixture.Devices.RevokeAsync(device.DeviceId, CancellationToken.None));

        _ = await telemetryClient.WaitForCloseAsync();
    }

    [Fact]
    public async Task StoppingApiClosesActiveTelemetrySocketPromptly()
    {
        await using var fixture = await AgentApiFixture.CreateAsync();
        fixture.TelemetrySource.SetSample(TelemetrySamples.Standard());
        fixture.TelemetryVolumes.SetVolumes(TelemetrySamples.Volume());
        var device = await PairAsync(fixture, DevicePermissions.Monitor, "Móvil monitor");
        await using var telemetryClient = await TelemetryTestClient.ConnectAsync(
            fixture,
            device.Token,
            CancellationToken.None);

        _ = await telemetryClient.ReceiveAsync();
        _ = await telemetryClient.WaitForAsync(
            message => message.PayloadCase == ServerMessage.PayloadOneofCase.Snapshot
                && message.Snapshot.Status.Availability == TelemetryAvailability.Available);

        var stopTask = fixture.Server.StopAsync(CancellationToken.None);
        var completed = await Task.WhenAny(stopTask, Task.Delay(TimeSpan.FromSeconds(4)));

        Assert.Same(stopTask, completed);
        await stopTask;
        Assert.False(fixture.Server.IsRunning);
    }

    private static async Task<AgentPairingResponse> PairAsync(
        AgentApiFixture fixture,
        DevicePermissions permissions,
        string deviceName)
    {
        var start = await fixture.Pairing.BeginPairingAsync(
            fixture.Endpoint,
            permissions,
            CancellationToken.None);
        using var response = await fixture.Client.PostAsJsonAsync(
            AgentDefaults.PairingCompletePath,
            new PairingCompleteRequest(start.Payload.PairingId, start.Payload.PairingCode, deviceName),
            AgentJson.Options,
            CancellationToken.None);

        Assert.Equal(HttpStatusCode.OK, response.StatusCode);
        var payload = await response.Content.ReadFromJsonAsync<AgentPairingResponse>(AgentJson.Options);
        Assert.NotNull(payload);
        return payload;
    }

    private static async Task<HttpResponseMessage> GetTelemetryAsync(
        AgentApiFixture fixture,
        string? token = null,
        string? query = null)
    {
        using var request = new HttpRequestMessage(
            HttpMethod.Get,
            AgentDefaults.TelemetryPath + query);

        if (token is not null)
        {
            request.Headers.Authorization = new AuthenticationHeaderValue("Bearer", token);
        }

        return await fixture.Client.SendAsync(request).ConfigureAwait(false);
    }
}
