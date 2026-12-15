using ControlPc.DesktopAgent.Devices;
using ControlPc.DesktopAgent.Security;

namespace ControlPc.DesktopAgent.Tests;

public sealed class DeviceServiceTests
{
    [Fact]
    public async Task CreateDeviceStoresOnlyHashAndAuthenticatesWithBearerToken()
    {
        using var context = await PairingTestContext.CreateAsync();
        var registration = await context.Devices.CreateDeviceAsync(
            "  Móvil   de   prueba ",
            DevicePermissions.Monitor | DevicePermissions.Files,
            CancellationToken.None);

        var devices = await context.Devices.ListDevicesAsync(CancellationToken.None);
        var stored = Assert.Single(devices);

        Assert.Equal("Móvil de prueba", stored.Name);
        Assert.Equal(registration.DeviceId, stored.Id);
        Assert.Equal(registration.Permissions, stored.Permissions);
        Assert.Equal(SecretHash.CreateHex(registration.Token), stored.TokenHash);
        Assert.NotEqual(registration.Token, stored.TokenHash);
        Assert.Equal(64, stored.TokenHash.Length);

        var authenticated = await context.Devices.AuthenticateAsync(
            $"Bearer {registration.Token}",
            CancellationToken.None);

        Assert.NotNull(authenticated);
        Assert.Equal(stored.Id, authenticated.Id);
        Assert.Equal(stored.Name, authenticated.Name);
        Assert.Equal(stored.Permissions, authenticated.Permissions);
        Assert.True(authenticated.HasPermission(DevicePermissions.Monitor));
        Assert.True(authenticated.HasPermission(DevicePermissions.Files));
        Assert.False(authenticated.HasPermission(DevicePermissions.Cleanup));
    }

    [Fact]
    public async Task AuthenticateAcceptsBearerSchemeCaseInsensitively()
    {
        using var context = await PairingTestContext.CreateAsync();
        var registration = await context.Devices.CreateDeviceAsync(
            "Móvil",
            DevicePermissions.Monitor,
            CancellationToken.None);

        var authenticated = await context.Devices.AuthenticateAsync(
            $"bearer {registration.Token}",
            CancellationToken.None);

        Assert.NotNull(authenticated);
        Assert.Equal(registration.DeviceId, authenticated.Id);
    }

    [Fact]
    public async Task AuthenticateRejectsMissingOrMalformedBearerToken()
    {
        using var context = await PairingTestContext.CreateAsync();
        var registration = await context.Devices.CreateDeviceAsync(
            "Móvil",
            DevicePermissions.Monitor,
            CancellationToken.None);
        var invalidHeaders = new[]
        {
            null,
            string.Empty,
            "Bearer",
            "Basic " + registration.Token,
            "Bearer " + registration.Token[..^1],
            "Bearer " + registration.Token + "x",
            "Bearer " + new string('!', 43)
        };

        foreach (var header in invalidHeaders)
        {
            var authenticated = await context.Devices.AuthenticateAsync(header, CancellationToken.None);
            Assert.Null(authenticated);
        }
    }

    [Fact]
    public async Task RevokeMakesTokenUnauthorizedAndWritesAudit()
    {
        using var context = await PairingTestContext.CreateAsync();
        var registration = await context.Devices.CreateDeviceAsync(
            "Móvil",
            DevicePermissions.All,
            CancellationToken.None);

        var revoked = await context.Devices.RevokeAsync(registration.DeviceId, CancellationToken.None);
        var secondRevoke = await context.Devices.RevokeAsync(registration.DeviceId, CancellationToken.None);
        var devices = await context.Devices.ListDevicesAsync(CancellationToken.None);
        var audit = await context.Storage.ListAuditAsync(10, CancellationToken.None);

        Assert.True(revoked);
        Assert.False(secondRevoke);
        Assert.Null(await context.Devices.AuthenticateAsync(
            $"Bearer {registration.Token}",
            CancellationToken.None));
        var stored = Assert.Single(devices);
        Assert.NotNull(stored.RevokedAtUtc);
        Assert.Equal(context.Time.GetUtcNow(), stored.RevokedAtUtc);
        Assert.Contains(audit, entry => entry.EventType == "device_revoked" && entry.DeviceId == registration.DeviceId);
    }

    [Fact]
    public async Task CreateDeviceRejectsInvalidNamesAndPermissions()
    {
        using var context = await PairingTestContext.CreateAsync();

        await Assert.ThrowsAsync<ArgumentException>(
            () => context.Devices.CreateDeviceAsync("   ", DevicePermissions.Monitor, CancellationToken.None));
        await Assert.ThrowsAsync<ArgumentException>(
            () => context.Devices.CreateDeviceAsync(new string('a', 81), DevicePermissions.Monitor, CancellationToken.None));
        await Assert.ThrowsAsync<ArgumentOutOfRangeException>(
            () => context.Devices.CreateDeviceAsync("Móvil", DevicePermissions.None, CancellationToken.None));
        await Assert.ThrowsAsync<ArgumentOutOfRangeException>(
            () => context.Devices.CreateDeviceAsync("Móvil", (DevicePermissions)128, CancellationToken.None));
    }

    [Fact]
    public async Task CreateDeviceAcceptsSurrogatePairsAndRejectsUnpairedSurrogates()
    {
        using var context = await PairingTestContext.CreateAsync();

        await context.Devices.CreateDeviceAsync("Móvil 😀", DevicePermissions.Monitor, CancellationToken.None);

        await Assert.ThrowsAsync<ArgumentException>(
            () => context.Devices.CreateDeviceAsync("Móvil " + '\uD800', DevicePermissions.Monitor, CancellationToken.None));
    }
}
