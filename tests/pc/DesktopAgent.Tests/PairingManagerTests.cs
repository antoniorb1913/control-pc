using System.Text.Json;
using ControlPc.Core;
using ControlPc.DesktopAgent.Api;
using ControlPc.DesktopAgent.Devices;
using ControlPc.DesktopAgent.Pairing;
using ControlPc.DesktopAgent.Security;

namespace ControlPc.DesktopAgent.Tests;

public sealed class PairingManagerTests
{
    [Fact]
    public async Task BeginPairingCreatesTemporaryQrPayload()
    {
        using var context = await PairingTestContext.CreateAsync();
        var now = context.Time.GetUtcNow();

        var result = await context.Pairing.BeginPairingAsync(
            context.Endpoint,
            DevicePermissions.All,
            CancellationToken.None);

        Assert.Equal(now.AddSeconds(120), result.ExpiresAtUtc);
        Assert.Equal(AgentDefaults.QrPayloadVersion, result.Payload.Version);
        Assert.Equal(ProductInfo.ApiVersion, result.Payload.ApiVersion);
        Assert.Equal(context.Endpoint.Address.ToString(), result.Payload.Host);
        Assert.Equal(context.Endpoint.Port, result.Payload.Port);
        Assert.Equal(context.Endpoint.CertificateFingerprintSha256, result.Payload.CertificateFingerprintSha256);
        Assert.Equal(ProductInfo.DisplayName, result.Payload.Name);
        Assert.Matches("^[A-Za-z0-9_-]{22}$", result.Payload.PairingId);
        Assert.Matches("^[A-Za-z0-9_-]{22}$", result.Payload.PairingCode);

        using var document = JsonDocument.Parse(result.QrPayloadJson);
        var root = document.RootElement;

        Assert.Equal("1", root.GetProperty("v").GetString());
        Assert.Equal(ProductInfo.ApiVersion, root.GetProperty("api").GetString());
        Assert.Equal(context.Endpoint.Address.ToString(), root.GetProperty("host").GetString());
        Assert.Equal(context.Endpoint.Port, root.GetProperty("port").GetInt32());
        Assert.Equal(result.Payload.PairingId, root.GetProperty("pairingId").GetString());
        Assert.Equal(result.Payload.PairingCode, root.GetProperty("code").GetString());
        Assert.False(root.TryGetProperty("permissions", out _));
        Assert.DoesNotContain("permissions", result.QrPayloadJson, StringComparison.OrdinalIgnoreCase);
    }

    [Fact]
    public async Task CompletePairingCreatesOneDeviceAndConsumesSession()
    {
        using var context = await PairingTestContext.CreateAsync();
        var start = await context.Pairing.BeginPairingAsync(
            context.Endpoint,
            DevicePermissions.Monitor | DevicePermissions.Files,
            CancellationToken.None);
        var request = new PairingCompleteRequest(
            start.Payload.PairingId,
            start.Payload.PairingCode,
            "Móvil de prueba");

        var result = await context.Pairing.CompletePairingAsync(request, CancellationToken.None);
        var replay = await context.Pairing.CompletePairingAsync(request, CancellationToken.None);
        var devices = await context.Devices.ListDevicesAsync(CancellationToken.None);
        var stored = Assert.Single(devices);
        var audit = await context.Storage.ListAuditAsync(10, CancellationToken.None);

        Assert.Equal(PairingResultStatus.Success, result.Status);
        Assert.NotNull(result.Registration);
        Assert.Equal(stored.Id, result.Registration.DeviceId);
        Assert.Equal(stored.Permissions, result.Registration.Permissions);
        Assert.Equal(SecretHash.CreateHex(result.Registration.Token), stored.TokenHash);
        Assert.Equal(PairingResultStatus.InvalidOrExpired, replay.Status);
        Assert.Contains(audit, entry => entry.EventType == "pairing_started");
        Assert.Contains(audit, entry => entry.EventType == "pairing_succeeded" && entry.DeviceId == stored.Id);
    }

    [Fact]
    public async Task CompletePairingInvalidCodeCountsAttemptsThenAllowsCorrectCode()
    {
        using var context = await PairingTestContext.CreateAsync();
        var start = await context.Pairing.BeginPairingAsync(
            context.Endpoint,
            DevicePermissions.All,
            CancellationToken.None);
        var wrongCode = new string('x', 22);

        for (var attempt = 0; attempt < 4; attempt++)
        {
            var failed = await context.Pairing.CompletePairingAsync(
                new PairingCompleteRequest(start.Payload.PairingId, wrongCode, "Móvil"),
                CancellationToken.None);
            Assert.Equal(PairingResultStatus.InvalidOrExpired, failed.Status);
        }

        var success = await context.Pairing.CompletePairingAsync(
            new PairingCompleteRequest(start.Payload.PairingId, start.Payload.PairingCode, "Móvil"),
            CancellationToken.None);

        Assert.Equal(PairingResultStatus.Success, success.Status);
    }

    [Fact]
    public async Task CompletePairingFiveInvalidCodesInvalidateSession()
    {
        using var context = await PairingTestContext.CreateAsync();
        var start = await context.Pairing.BeginPairingAsync(
            context.Endpoint,
            DevicePermissions.All,
            CancellationToken.None);
        var wrongRequest = new PairingCompleteRequest(
            start.Payload.PairingId,
            new string('x', 22),
            "Móvil");

        for (var attempt = 0; attempt < 5; attempt++)
        {
            var failed = await context.Pairing.CompletePairingAsync(wrongRequest, CancellationToken.None);
            Assert.Equal(PairingResultStatus.InvalidOrExpired, failed.Status);
        }

        var correctAfterLimit = await context.Pairing.CompletePairingAsync(
            new PairingCompleteRequest(start.Payload.PairingId, start.Payload.PairingCode, "Móvil"),
            CancellationToken.None);
        var devices = await context.Devices.ListDevicesAsync(CancellationToken.None);
        var audit = await context.Storage.ListAuditAsync(20, CancellationToken.None);

        Assert.Equal(PairingResultStatus.InvalidOrExpired, correctAfterLimit.Status);
        Assert.Empty(devices);
        Assert.Equal(5, audit.Count(entry => entry.EventType == "pairing_failed"));
    }

    [Fact]
    public async Task CompletePairingExpiredCodeIsRejected()
    {
        using var context = await PairingTestContext.CreateAsync();
        var start = await context.Pairing.BeginPairingAsync(
            context.Endpoint,
            DevicePermissions.All,
            CancellationToken.None);
        context.Time.Advance(TimeSpan.FromSeconds(AgentDefaults.PairingLifetimeSeconds));

        var result = await context.Pairing.CompletePairingAsync(
            new PairingCompleteRequest(start.Payload.PairingId, start.Payload.PairingCode, "Móvil"),
            CancellationToken.None);

        Assert.Equal(PairingResultStatus.InvalidOrExpired, result.Status);
        Assert.Empty(await context.Devices.ListDevicesAsync(CancellationToken.None));
    }

    [Fact]
    public async Task CompletePairingInvalidDeviceNameKeepsSessionAvailable()
    {
        using var context = await PairingTestContext.CreateAsync();
        var start = await context.Pairing.BeginPairingAsync(
            context.Endpoint,
            DevicePermissions.All,
            CancellationToken.None);

        var invalid = await context.Pairing.CompletePairingAsync(
            new PairingCompleteRequest(start.Payload.PairingId, start.Payload.PairingCode, new string('a', 81)),
            CancellationToken.None);
        var success = await context.Pairing.CompletePairingAsync(
            new PairingCompleteRequest(start.Payload.PairingId, start.Payload.PairingCode, "Móvil"),
            CancellationToken.None);

        Assert.Equal(PairingResultStatus.InvalidDeviceName, invalid.Status);
        Assert.Equal(PairingResultStatus.Success, success.Status);
    }

    [Fact]
    public async Task CompletePairingWrongPairingIdDoesNotConsumeAttempts()
    {
        using var context = await PairingTestContext.CreateAsync();
        var start = await context.Pairing.BeginPairingAsync(
            context.Endpoint,
            DevicePermissions.All,
            CancellationToken.None);

        var withWrongId = await context.Pairing.CompletePairingAsync(
            new PairingCompleteRequest(new string('y', 22), start.Payload.PairingCode, "Móvil"),
            CancellationToken.None);
        var success = await context.Pairing.CompletePairingAsync(
            new PairingCompleteRequest(start.Payload.PairingId, start.Payload.PairingCode, "Móvil"),
            CancellationToken.None);

        Assert.Equal(PairingResultStatus.InvalidOrExpired, withWrongId.Status);
        Assert.Equal(PairingResultStatus.Success, success.Status);
    }

    [Fact]
    public async Task CompletePairingConcurrentRequestsOnlyOneSucceeds()
    {
        using var context = await PairingTestContext.CreateAsync();
        var start = await context.Pairing.BeginPairingAsync(
            context.Endpoint,
            DevicePermissions.All,
            CancellationToken.None);
        var request = new PairingCompleteRequest(start.Payload.PairingId, start.Payload.PairingCode, "Móvil");

        var results = await Task.WhenAll(
            context.Pairing.CompletePairingAsync(request, CancellationToken.None),
            context.Pairing.CompletePairingAsync(request, CancellationToken.None));

        Assert.Equal(1, results.Count(result => result.Status == PairingResultStatus.Success));
        Assert.Equal(1, results.Count(result => result.Status == PairingResultStatus.InvalidOrExpired));
        Assert.Single(await context.Devices.ListDevicesAsync(CancellationToken.None));
    }

    [Fact]
    public async Task CancelPairingInvalidatesActiveSession()
    {
        using var context = await PairingTestContext.CreateAsync();
        var start = await context.Pairing.BeginPairingAsync(
            context.Endpoint,
            DevicePermissions.All,
            CancellationToken.None);

        await context.Pairing.CancelPairingAsync(CancellationToken.None);
        var result = await context.Pairing.CompletePairingAsync(
            new PairingCompleteRequest(start.Payload.PairingId, start.Payload.PairingCode, "Móvil"),
            CancellationToken.None);
        var audit = await context.Storage.ListAuditAsync(10, CancellationToken.None);

        Assert.Equal(PairingResultStatus.InvalidOrExpired, result.Status);
        Assert.Contains(audit, entry => entry.EventType == "pairing_cancelled");
    }

    [Fact]
    public async Task BeginPairingRejectsMissingPermissions()
    {
        using var context = await PairingTestContext.CreateAsync();

        await Assert.ThrowsAsync<ArgumentOutOfRangeException>(
            () => context.Pairing.BeginPairingAsync(
                context.Endpoint,
                DevicePermissions.None,
                CancellationToken.None));
    }
}
