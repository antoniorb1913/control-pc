using System.Net;
using System.Net.Http.Headers;
using System.Net.Http.Json;
using ControlPc.DesktopAgent.Api;
using ControlPc.DesktopAgent.Devices;
using ControlPc.DesktopAgent.History;
using ControlPc.DesktopAgent.Pairing;

namespace ControlPc.DesktopAgent.Tests;

public sealed class HistoryApiTests
{
    private const string DeviceName = "Móvil de historial";

    [Fact]
    public async Task ReturnsRequestedSeriesWithAggregates()
    {
        await using var fixture = await AgentApiFixture.CreateAsync();
        var start = new DateTimeOffset(2026, 12, 15, 12, 0, 0, TimeSpan.Zero);
        await fixture.Storage.SaveHistoryBucketsAsync(
            [
                new HistoryBucket("cpu-temp", start, 60, 2, 40, 44, 84),
                new HistoryBucket("cpu-temp", start.AddMinutes(1), 60, 1, 50, 50, 50),
                new HistoryBucket("cpu-load", start, 60, 4, 10, 30, 80),
            ],
            CancellationToken.None);
        await AuthorizeAsync(fixture, DevicePermissions.Monitor);

        using var response = await fixture.Client.GetAsync(
            HistoryUrl(
                "fromUtc=2026-12-15T12:00:00Z" +
                "&toUtc=2026-12-15T12:03:00Z" +
                "&resolutionSeconds=60" +
                "&seriesId=cpu-load" +
                "&seriesId=cpu-temp"));
        var body = await response.Content.ReadFromJsonAsync<AgentHistoryResponse>(AgentJson.Options);

        Assert.Equal(HttpStatusCode.OK, response.StatusCode);
        Assert.NotNull(body);
        Assert.Equal(start, body.FromUtc);
        Assert.Equal(start.AddMinutes(3), body.ToUtc);
        Assert.Equal(60, body.ResolutionSeconds);
        Assert.Equal(["cpu-load", "cpu-temp"], body.Series.Select(series => series.Id).ToArray());
        var load = Assert.Single(body.Series[0].Points);
        Assert.Equal(4, load.SampleCount);
        Assert.Equal(10, load.Minimum, 6);
        Assert.Equal(30, load.Maximum, 6);
        Assert.Equal(20, load.Average, 6);
        Assert.Collection(
            body.Series[1].Points,
            point =>
            {
                Assert.Equal(2, point.SampleCount);
                Assert.Equal(40, point.Minimum, 6);
                Assert.Equal(44, point.Maximum, 6);
                Assert.Equal(42, point.Average, 6);
            },
            point =>
            {
                Assert.Equal(1, point.SampleCount);
                Assert.Equal(50, point.Average, 6);
            });
    }

    [Fact]
    public async Task RejectsInvalidHistoryQueries()
    {
        await using var fixture = await AgentApiFixture.CreateAsync();
        await AuthorizeAsync(fixture, DevicePermissions.Monitor);

        using var missingSeries = await fixture.Client.GetAsync(HistoryUrl("fromUtc=2026-12-15T12:00:00Z"));
        using var badTimestamp = await fixture.Client.GetAsync(
            HistoryUrl("seriesId=cpu-temp&fromUtc=no-es-una-fecha"));
        using var badResolution = await fixture.Client.GetAsync(
            HistoryUrl(
                "seriesId=cpu-temp&fromUtc=2026-12-15T12:00:00Z" +
                "&toUtc=2026-12-15T12:01:00Z&resolutionSeconds=61"));
        var missingSeriesError =
            await missingSeries.Content.ReadFromJsonAsync<AgentApiError>(AgentJson.Options);
        var badTimestampError =
            await badTimestamp.Content.ReadFromJsonAsync<AgentApiError>(AgentJson.Options);
        var badResolutionError =
            await badResolution.Content.ReadFromJsonAsync<AgentApiError>(AgentJson.Options);

        Assert.Equal(HttpStatusCode.BadRequest, missingSeries.StatusCode);
        Assert.Equal("invalid_history_query", missingSeriesError?.Error);
        Assert.Equal(HttpStatusCode.BadRequest, badTimestamp.StatusCode);
        Assert.Equal("invalid_history_query", badTimestampError?.Error);
        Assert.Equal(HttpStatusCode.BadRequest, badResolution.StatusCode);
        Assert.Equal("invalid_history_query", badResolutionError?.Error);
    }

    [Fact]
    public async Task RequiresAuthenticationAndMonitorPermission()
    {
        await using var fixture = await AgentApiFixture.CreateAsync();

        using var unauthenticated = await fixture.Client.GetAsync(HistoryUrl("seriesId=cpu-temp"));
        await AuthorizeAsync(fixture, DevicePermissions.Files);
        using var forbidden = await fixture.Client.GetAsync(HistoryUrl("seriesId=cpu-temp"));

        Assert.Equal(HttpStatusCode.Unauthorized, unauthenticated.StatusCode);
        Assert.Equal(HttpStatusCode.Forbidden, forbidden.StatusCode);
    }

    private static string HistoryUrl(string query)
    {
        return $"{AgentDefaults.HistoryPath}?{query}";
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
