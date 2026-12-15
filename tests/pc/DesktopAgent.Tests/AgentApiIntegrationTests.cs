using System.Net.Http;
using System.Net.Http.Headers;
using System.Net.Http.Json;
using System.Text;
using System.Text.Json;
using ControlPc.DesktopAgent.Api;
using ControlPc.DesktopAgent.Devices;
using ControlPc.DesktopAgent.Pairing;

namespace ControlPc.DesktopAgent.Tests;

public sealed class AgentApiIntegrationTests
{
    private const string DeviceName = "Móvil de prueba";

    [Fact]
    public async Task PairingFlowIssuesTokenAndAuthenticatesProtectedRoutes()
    {
        await using var fixture = await AgentApiFixture.CreateAsync();
        var start = await fixture.Pairing.BeginPairingAsync(
            fixture.Endpoint,
            DevicePermissions.All,
            CancellationToken.None);
        var pairingResponse = await CompletePairingAsync(fixture, start, DeviceName);

        Assert.Equal(43, pairingResponse.Token.Length);
        Assert.Equal(22, pairingResponse.DeviceId.Length);
        Assert.Equal(["monitor", "files", "cleanup"], pairingResponse.Permissions);

        fixture.Client.DefaultRequestHeaders.Authorization = new AuthenticationHeaderValue(
            "Bearer",
            pairingResponse.Token);
        using var healthResponse = await fixture.Client.GetAsync(AgentDefaults.HealthPath);
        using var healthDocument = JsonDocument.Parse(await healthResponse.Content.ReadAsStringAsync());
        using var meResponse = await fixture.Client.GetAsync(AgentDefaults.MePath);
        var me = await meResponse.Content.ReadFromJsonAsync<AgentMeResponse>(AgentJson.Options);
        using var replayResponse = await PostPairingAsync(
            fixture,
            new PairingCompleteRequest(start.Payload.PairingId, start.Payload.PairingCode, DeviceName));
        var replayError = await replayResponse.Content.ReadFromJsonAsync<AgentApiError>(AgentJson.Options);

        Assert.Equal(System.Net.HttpStatusCode.OK, healthResponse.StatusCode);
        Assert.Equal("ok", healthDocument.RootElement.GetProperty("status").GetString());
        Assert.Equal("v1", healthDocument.RootElement.GetProperty("apiVersion").GetString());
        Assert.Contains("no-store", healthResponse.Headers.GetValues("Cache-Control").Single(), StringComparison.OrdinalIgnoreCase);
        Assert.Equal("nosniff", healthResponse.Headers.GetValues("X-Content-Type-Options").Single());
        Assert.Equal(System.Net.HttpStatusCode.OK, meResponse.StatusCode);
        Assert.NotNull(me);
        Assert.Equal(pairingResponse.DeviceId, me.DeviceId);
        Assert.Equal(DeviceName, me.DeviceName);
        Assert.Equal(["monitor", "files", "cleanup"], me.Permissions);
        Assert.Equal(System.Net.HttpStatusCode.Unauthorized, replayResponse.StatusCode);
        Assert.Equal("pairing_failed", replayError?.Error);
    }

    [Fact]
    public async Task ProtectedRoutesRequireBearerToken()
    {
        await using var fixture = await AgentApiFixture.CreateAsync();
        using var missingTokenResponse = await fixture.Client.GetAsync(AgentDefaults.MePath);
        fixture.Client.DefaultRequestHeaders.Authorization = new AuthenticationHeaderValue(
            "Bearer",
            new string('a', 43));
        using var wrongTokenResponse = await fixture.Client.GetAsync(AgentDefaults.MePath);

        Assert.Equal(System.Net.HttpStatusCode.Unauthorized, missingTokenResponse.StatusCode);
        Assert.Equal(
            "Bearer",
            missingTokenResponse.Headers.GetValues("WWW-Authenticate").Single());
        Assert.Equal(System.Net.HttpStatusCode.Unauthorized, wrongTokenResponse.StatusCode);
        var missingTokenError = await missingTokenResponse.Content.ReadFromJsonAsync<AgentApiError>(AgentJson.Options);
        Assert.Equal("unauthorized", missingTokenError?.Error);
    }

    [Fact]
    public async Task PermissionsAreEnforcedByProtectedRoutes()
    {
        await using var fixture = await AgentApiFixture.CreateAsync();
        var start = await fixture.Pairing.BeginPairingAsync(
            fixture.Endpoint,
            DevicePermissions.Files,
            CancellationToken.None);
        var pairingResponse = await CompletePairingAsync(fixture, start, DeviceName);

        fixture.Client.DefaultRequestHeaders.Authorization = new AuthenticationHeaderValue(
            "Bearer",
            pairingResponse.Token);
        using var healthResponse = await fixture.Client.GetAsync(AgentDefaults.HealthPath);
        using var meResponse = await fixture.Client.GetAsync(AgentDefaults.MePath);
        var me = await meResponse.Content.ReadFromJsonAsync<AgentMeResponse>(AgentJson.Options);
        var healthError = await healthResponse.Content.ReadFromJsonAsync<AgentApiError>(AgentJson.Options);

        Assert.Equal(System.Net.HttpStatusCode.Forbidden, healthResponse.StatusCode);
        Assert.Equal("forbidden", healthError?.Error);
        Assert.Equal(System.Net.HttpStatusCode.OK, meResponse.StatusCode);
        Assert.Equal(["files"], me?.Permissions);
    }

    [Fact]
    public async Task RevokedTokenIsRejectedByProtectedRoutes()
    {
        await using var fixture = await AgentApiFixture.CreateAsync();
        var start = await fixture.Pairing.BeginPairingAsync(
            fixture.Endpoint,
            DevicePermissions.All,
            CancellationToken.None);
        var pairingResponse = await CompletePairingAsync(fixture, start, DeviceName);

        Assert.True(await fixture.Devices.RevokeAsync(pairingResponse.DeviceId, CancellationToken.None));
        fixture.Client.DefaultRequestHeaders.Authorization = new AuthenticationHeaderValue(
            "Bearer",
            pairingResponse.Token);
        using var response = await fixture.Client.GetAsync(AgentDefaults.MePath);

        Assert.Equal(System.Net.HttpStatusCode.Unauthorized, response.StatusCode);
    }

    [Fact]
    public async Task PairingCompleteWrongCodeThenCorrectCodeSucceeds()
    {
        await using var fixture = await AgentApiFixture.CreateAsync();
        var start = await fixture.Pairing.BeginPairingAsync(
            fixture.Endpoint,
            DevicePermissions.All,
            CancellationToken.None);

        using var wrongResponse = await PostPairingAsync(
            fixture,
            new PairingCompleteRequest(start.Payload.PairingId, new string('x', 22), DeviceName));
        using var successResponse = await PostPairingAsync(
            fixture,
            new PairingCompleteRequest(start.Payload.PairingId, start.Payload.PairingCode, DeviceName));

        Assert.Equal(System.Net.HttpStatusCode.Unauthorized, wrongResponse.StatusCode);
        Assert.Equal(System.Net.HttpStatusCode.OK, successResponse.StatusCode);
    }

    [Fact]
    public async Task PairingCompleteInvalidDeviceNameKeepsQrAvailable()
    {
        await using var fixture = await AgentApiFixture.CreateAsync();
        var start = await fixture.Pairing.BeginPairingAsync(
            fixture.Endpoint,
            DevicePermissions.All,
            CancellationToken.None);

        using var invalidResponse = await PostPairingAsync(
            fixture,
            new PairingCompleteRequest(start.Payload.PairingId, start.Payload.PairingCode, new string('a', 81)));
        using var validResponse = await PostPairingAsync(
            fixture,
            new PairingCompleteRequest(start.Payload.PairingId, start.Payload.PairingCode, DeviceName));

        Assert.Equal(System.Net.HttpStatusCode.BadRequest, invalidResponse.StatusCode);
        Assert.Equal(System.Net.HttpStatusCode.OK, validResponse.StatusCode);
    }

    [Fact]
    public async Task PairingCompleteExpiredCodeIsRejected()
    {
        await using var fixture = await AgentApiFixture.CreateAsync();
        var start = await fixture.Pairing.BeginPairingAsync(
            fixture.Endpoint,
            DevicePermissions.All,
            CancellationToken.None);
        fixture.Time.Advance(TimeSpan.FromSeconds(AgentDefaults.PairingLifetimeSeconds));

        using var response = await PostPairingAsync(
            fixture,
            new PairingCompleteRequest(start.Payload.PairingId, start.Payload.PairingCode, DeviceName));

        Assert.Equal(System.Net.HttpStatusCode.Unauthorized, response.StatusCode);
        var error = await response.Content.ReadFromJsonAsync<AgentApiError>(AgentJson.Options);
        Assert.Equal("pairing_failed", error?.Error);
    }

    [Fact]
    public async Task PairingCompleteWithoutActivePairingIsRejected()
    {
        await using var fixture = await AgentApiFixture.CreateAsync();

        using var response = await PostPairingAsync(
            fixture,
            new PairingCompleteRequest(new string('p', 22), new string('c', 22), DeviceName));

        Assert.Equal(System.Net.HttpStatusCode.Unauthorized, response.StatusCode);
    }

    [Fact]
    public async Task PairingCompleteRejectsMalformedJsonAndMissingFields()
    {
        await using var fixture = await AgentApiFixture.CreateAsync();
        using var malformedContent = new StringContent("{not-json", Encoding.UTF8, "application/json");
        using var malformedResponse = await fixture.Client.PostAsync(
            AgentDefaults.PairingCompletePath,
            malformedContent);
        using var emptyRequestResponse = await PostPairingAsync(
            fixture,
            new PairingCompleteRequest(null, null, null));

        Assert.Equal(System.Net.HttpStatusCode.BadRequest, malformedResponse.StatusCode);
        Assert.Equal(System.Net.HttpStatusCode.BadRequest, emptyRequestResponse.StatusCode);
    }

    [Fact]
    public async Task ApiUsesSelfSignedCertificateThatIsRejectedWithoutPinning()
    {
        await using var fixture = await AgentApiFixture.CreateAsync();
        using var defaultHandler = new HttpClientHandler();
        using var unpinnedClient = new HttpClient(defaultHandler)
        {
            BaseAddress = fixture.Client.BaseAddress,
            Timeout = TimeSpan.FromSeconds(10)
        };

        await Assert.ThrowsAsync<HttpRequestException>(
            () => unpinnedClient.GetAsync(AgentDefaults.HealthPath));
    }

    private static async Task<AgentPairingResponse> CompletePairingAsync(
        AgentApiFixture fixture,
        PairingStartResult start,
        string deviceName)
    {
        using var response = await PostPairingAsync(
            fixture,
            new PairingCompleteRequest(start.Payload.PairingId, start.Payload.PairingCode, deviceName));

        Assert.Equal(System.Net.HttpStatusCode.OK, response.StatusCode);
        var payload = await response.Content.ReadFromJsonAsync<AgentPairingResponse>(AgentJson.Options);
        Assert.NotNull(payload);
        return payload;
    }

    private static Task<HttpResponseMessage> PostPairingAsync(
        AgentApiFixture fixture,
        PairingCompleteRequest request)
    {
        return fixture.Client.PostAsJsonAsync(
            AgentDefaults.PairingCompletePath,
            request,
            AgentJson.Options,
            CancellationToken.None);
    }
}
