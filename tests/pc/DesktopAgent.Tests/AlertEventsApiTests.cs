using System.Net;
using System.Net.Http.Headers;
using System.Net.Http.Json;
using ControlPc.DesktopAgent.Alerts;
using ControlPc.DesktopAgent.Api;
using ControlPc.DesktopAgent.Devices;
using ControlPc.DesktopAgent.Pairing;

namespace ControlPc.DesktopAgent.Tests;

public sealed class AlertEventsApiTests
{
    private const string DeviceName = "Móvil de alertas";
    private static readonly DateTimeOffset BaseTime = new(2026, 12, 15, 12, 0, 0, TimeSpan.Zero);

    [Fact]
    public async Task ReturnsEventsAfterIdWithLimitAndLatestEventId()
    {
        await using var fixture = await AgentApiFixture.CreateAsync();
        await SeedEventsAsync(fixture);
        await AuthorizeAsync(fixture, DevicePermissions.Monitor);
        var seeded = await fixture.Storage.ReadAlertEventsAsync(0, 10, CancellationToken.None);

        using var response = await fixture.Client.GetAsync(
            $"{AgentDefaults.AlertsEventsPath}?afterId={seeded[0].Id}&limit=1");
        var body = await response.Content.ReadFromJsonAsync<AgentAlertEventsResponse>(AgentJson.Options);

        Assert.Equal(HttpStatusCode.OK, response.StatusCode);
        Assert.NotNull(body);
        var alertEvent = Assert.Single(body.Events);
        Assert.Equal(2, alertEvent.Id);
        Assert.Equal("disk-low", alertEvent.RuleId);
        Assert.Equal("Disco casi lleno", alertEvent.RuleName);
        Assert.Equal("monitoring-volume:C:free_percent", alertEvent.SensorId);
        Assert.Equal("raised", alertEvent.Kind);
        Assert.Equal("below", alertEvent.Comparison);
        Assert.Equal(20, alertEvent.Threshold);
        Assert.Equal(18, alertEvent.Value);
        Assert.Equal(BaseTime.AddSeconds(1), alertEvent.OccurredAtUtc);
        Assert.False(alertEvent.QuietHours);
        Assert.Equal(3, body.LatestEventId);
    }

    [Fact]
    public async Task ReturnsEmptyPageWhenThereAreNoNewEvents()
    {
        await using var fixture = await AgentApiFixture.CreateAsync();
        await AuthorizeAsync(fixture, DevicePermissions.Monitor);

        using var response = await fixture.Client.GetAsync(AgentDefaults.AlertsEventsPath);
        var body = await response.Content.ReadFromJsonAsync<AgentAlertEventsResponse>(AgentJson.Options);

        Assert.Equal(HttpStatusCode.OK, response.StatusCode);
        Assert.NotNull(body);
        Assert.Empty(body.Events);
        Assert.Equal(0, body.LatestEventId);
    }

    [Fact]
    public async Task RejectsInvalidAlertQueries()
    {
        await using var fixture = await AgentApiFixture.CreateAsync();
        await AuthorizeAsync(fixture, DevicePermissions.Monitor);
        var queries = new[]
        {
            "afterId=-1",
            "limit=0",
            "limit=101",
            "afterId=1&afterId=2",
        };

        foreach (var query in queries)
        {
            using var response =
                await fixture.Client.GetAsync($"{AgentDefaults.AlertsEventsPath}?{query}");
            var error = await response.Content.ReadFromJsonAsync<AgentApiError>(AgentJson.Options);

            Assert.Equal(HttpStatusCode.BadRequest, response.StatusCode);
            Assert.Equal("invalid_alert_query", error?.Error);
        }
    }

    [Fact]
    public async Task RequiresAuthenticationAndMonitorPermission()
    {
        await using var fixture = await AgentApiFixture.CreateAsync();

        using var unauthenticated = await fixture.Client.GetAsync(AgentDefaults.AlertsEventsPath);
        await AuthorizeAsync(fixture, DevicePermissions.Files);
        using var forbidden = await fixture.Client.GetAsync(AgentDefaults.AlertsEventsPath);

        Assert.Equal(HttpStatusCode.Unauthorized, unauthenticated.StatusCode);
        Assert.Equal(HttpStatusCode.Forbidden, forbidden.StatusCode);
    }

    private static async Task SeedEventsAsync(AgentApiFixture fixture)
    {
        await fixture.Storage.SaveAlertEventsAsync(
            [
                new AlertEvent(
                    0,
                    "cpu-high",
                    "Temperatura de CPU alta",
                    "cpu-temp",
                    AlertEventKind.Raised,
                    AlertComparison.Above,
                    80,
                    86,
                    BaseTime,
                    true),
                new AlertEvent(
                    0,
                    "disk-low",
                    "Disco casi lleno",
                    "monitoring-volume:C:free_percent",
                    AlertEventKind.Raised,
                    AlertComparison.Below,
                    20,
                    18,
                    BaseTime.AddSeconds(1),
                    false),
                new AlertEvent(
                    0,
                    "cpu-high",
                    "Temperatura de CPU alta",
                    "cpu-temp",
                    AlertEventKind.Cleared,
                    AlertComparison.Above,
                    80,
                    70,
                    BaseTime.AddSeconds(2),
                    false),
            ],
            CancellationToken.None);
    }

    private static async Task AuthorizeAsync(AgentApiFixture fixture, DevicePermissions permissions)
    {
        var start = await fixture.Pairing.BeginPairingAsync(
            fixture.Endpoint,
            permissions,
            CancellationToken.None);
        using var response = await fixture.Client.PostAsJsonAsync(
            AgentDefaults.PairingCompletePath,
            new PairingCompleteRequest(start.Payload.PairingId, start.Payload.PairingCode, DeviceName),
            AgentJson.Options,
            CancellationToken.None);
        Assert.Equal(HttpStatusCode.OK, response.StatusCode);
        var pairing = await response.Content.ReadFromJsonAsync<AgentPairingResponse>(AgentJson.Options);
        Assert.NotNull(pairing);
        fixture.Client.DefaultRequestHeaders.Authorization =
            new AuthenticationHeaderValue("Bearer", pairing.Token);
    }
}
