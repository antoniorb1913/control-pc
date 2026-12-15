using System.Net;
using System.Net.Http.Json;
using ControlPc.Core;
using ControlPc.DesktopAgent.Api;
using ControlPc.DesktopAgent.Devices;
using ControlPc.DesktopAgent.Network;
using ControlPc.DesktopAgent.Pairing;

namespace ControlPc.DesktopAgent.Tests;

public sealed class AgentRuntimeTests
{
    [Fact]
    public async Task RefreshNetworkStartsAndStopsTheApiAsNetworkChanges()
    {
        using var directory = new TemporaryDirectory();
        var current = BlockedNetwork();
        var runtime = CreateRuntime(directory, () => current, TimeSpan.FromMinutes(10));

        try
        {
            await runtime.StartAsync(CancellationToken.None);

            Assert.False(runtime.IsApiRunning);
            Assert.Null(runtime.Endpoint);
            Assert.Equal(current.Message, runtime.ErrorMessage);

            current = AllowedNetwork();
            await runtime.RefreshNetworkAsync(CancellationToken.None);

            Assert.True(runtime.IsApiRunning);
            Assert.NotNull(runtime.Endpoint);
            Assert.NotNull(runtime.ApiBaseAddress);
            Assert.Equal(IPAddress.Loopback, runtime.Endpoint.Address);
            Assert.Equal(runtime.ApiBaseAddress.Port, runtime.Endpoint.Port);
            Assert.Null(runtime.ErrorMessage);

            current = BlockedNetwork();
            await runtime.RefreshNetworkAsync(CancellationToken.None);

            Assert.False(runtime.IsApiRunning);
            Assert.Null(runtime.Endpoint);
            Assert.Null(runtime.ApiBaseAddress);
            Assert.Equal(current.Message, runtime.ErrorMessage);

            current = AllowedNetwork();
            await runtime.RefreshNetworkAsync(CancellationToken.None);

            Assert.True(runtime.IsApiRunning);
            Assert.NotNull(runtime.Endpoint);
        }
        finally
        {
            await runtime.StopAsync(CancellationToken.None);
        }
    }

    [Fact]
    public async Task NetworkMonitorReactsToChangesWithoutManualRefresh()
    {
        using var directory = new TemporaryDirectory();
        var current = AllowedNetwork();
        var runtime = CreateRuntime(directory, () => current, TimeSpan.FromMilliseconds(100));

        try
        {
            await runtime.StartAsync(CancellationToken.None);
            Assert.True(runtime.IsApiRunning);

            current = BlockedNetwork();
            await WaitUntilAsync(() => !runtime.IsApiRunning);

            current = AllowedNetwork();
            await WaitUntilAsync(() => runtime.IsApiRunning);
        }
        finally
        {
            await runtime.StopAsync(CancellationToken.None);
        }
    }

    [Fact]
    public async Task NetworkMonitorStopsTheApiWhenTheProbeFails()
    {
        using var directory = new TemporaryDirectory();
        var probe = new SwitchableNetworkProbe();
        var runtime = CreateRuntime(directory, probe.Evaluate, TimeSpan.FromMilliseconds(100));

        try
        {
            await runtime.StartAsync(CancellationToken.None);
            Assert.True(runtime.IsApiRunning);

            probe.Throw = true;
            await WaitUntilAsync(() => !runtime.IsApiRunning);

            Assert.False(runtime.IsApiRunning);
            Assert.Null(runtime.Endpoint);
            Assert.Contains("No se pudo comprobar", runtime.ErrorMessage, StringComparison.Ordinal);

            probe.Throw = false;
            await WaitUntilAsync(() => runtime.IsApiRunning);

            Assert.True(runtime.IsApiRunning);
            Assert.Null(runtime.ErrorMessage);
        }
        finally
        {
            await runtime.StopAsync(CancellationToken.None);
        }
    }

    [Fact]
    public async Task RotateCertificateRevokesPairedDevicesAndReplacesCertificate()
    {
        using var directory = new TemporaryDirectory();
        var runtime = CreateRuntime(directory, AllowedNetwork, TimeSpan.FromMinutes(10));

        try
        {
            await runtime.StartAsync(CancellationToken.None);
            var oldFingerprint = runtime.CertificateFingerprint;
            Assert.NotNull(oldFingerprint);

            var pairing = await runtime.BeginPairingAsync(DevicePermissions.Monitor, CancellationToken.None);
            await CompletePairingAsync(runtime, oldFingerprint, pairing);
            Assert.Single(await runtime.ListDevicesAsync(CancellationToken.None));

            await runtime.RotateCertificateAsync(CancellationToken.None);

            var devices = await runtime.ListDevicesAsync(CancellationToken.None);
            var revokedDevice = Assert.Single(devices);
            Assert.NotNull(revokedDevice.RevokedAtUtc);
            Assert.NotNull(runtime.CertificateFingerprint);
            Assert.NotEqual(oldFingerprint, runtime.CertificateFingerprint);
            Assert.True(runtime.IsApiRunning);
            Assert.Equal(runtime.CertificateFingerprint, runtime.Endpoint?.CertificateFingerprintSha256);
        }
        finally
        {
            await runtime.StopAsync(CancellationToken.None);
        }
    }

    private static AgentRuntime CreateRuntime(
        TemporaryDirectory directory,
        Func<AgentNetworkEvaluation> networkProbe,
        TimeSpan checkInterval)
    {
        return new AgentRuntime(
            new AgentPaths(directory.Path),
            networkProbe: networkProbe,
            networkCheckInterval: checkInterval,
            apiPort: 0,
            enableMdns: false);
    }

    private static AgentNetworkEvaluation AllowedNetwork()
    {
        return new AgentNetworkEvaluation(
            true,
            IPAddress.Loopback,
            "test-interface",
            1,
            "Loopback",
            AgentNetworkCategory.Private,
            true,
            "Red privada de prueba.");
    }

    private static AgentNetworkEvaluation BlockedNetwork()
    {
        return new AgentNetworkEvaluation(
            false,
            null,
            null,
            0,
            null,
            AgentNetworkCategory.Public,
            true,
            "La red de prueba es pública. La API local no se expone.");
    }

    private static async Task WaitUntilAsync(Func<bool> condition)
    {
        var deadline = DateTime.UtcNow.AddSeconds(5);

        while (!condition() && DateTime.UtcNow < deadline)
        {
            await Task.Delay(50).ConfigureAwait(false);
        }

        Assert.True(condition(), "La condición no se cumplió en el tiempo esperado.");
    }

    private static async Task CompletePairingAsync(
        AgentRuntime runtime,
        string fingerprint,
        PairingStartResult pairing)
    {
        using var handler = new HttpClientHandler
        {
            ServerCertificateCustomValidationCallback = (_, certificate, _, _) =>
                certificate is not null
                && string.Equals(
                    TestCertificate.Fingerprint(certificate),
                    fingerprint,
                    StringComparison.Ordinal)
        };
        using var client = new HttpClient(handler)
        {
            BaseAddress = runtime.ApiBaseAddress,
            Timeout = TimeSpan.FromSeconds(10)
        };
        var request = new PairingCompleteRequest(
            pairing.Payload.PairingId,
            pairing.Payload.PairingCode,
            "Móvil de prueba");
        using var response = await client.PostAsJsonAsync(
            AgentDefaults.PairingCompletePath,
            request,
            AgentJson.Options,
            CancellationToken.None).ConfigureAwait(false);

        Assert.Equal(HttpStatusCode.OK, response.StatusCode);
    }

    private sealed class SwitchableNetworkProbe
    {
        public bool Throw { get; set; }

        public AgentNetworkEvaluation Evaluate()
        {
            if (Throw)
            {
                throw new InvalidOperationException("Fallo simulado de la sonda de red.");
            }

            return AllowedNetwork();
        }
    }
}
