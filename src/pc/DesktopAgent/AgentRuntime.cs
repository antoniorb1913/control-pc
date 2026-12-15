using ControlPc.Core;
using ControlPc.DesktopAgent.Api;
using ControlPc.DesktopAgent.Devices;
using ControlPc.DesktopAgent.Network;
using ControlPc.DesktopAgent.Pairing;
using ControlPc.DesktopAgent.Security;
using ControlPc.DesktopAgent.Storage;

namespace ControlPc.DesktopAgent;

internal sealed class AgentRuntime : IAsyncDisposable
{
    private readonly AgentPaths _paths;
    private readonly TimeProvider _timeProvider;
    private readonly SemaphoreSlim _lifecycleGate = new(1, 1);
    private DeviceService? _devices;
    private PairingManager? _pairing;
    private AgentCertificate? _certificate;
    private AgentApiServer? _api;
    private AgentMdnsAdvertiser? _mdns;
    private bool _started;
    private bool _disposed;

    public AgentRuntime(AgentPaths? paths = null, TimeProvider? timeProvider = null)
    {
        _paths = paths ?? AgentPaths.Default;
        _timeProvider = timeProvider ?? TimeProvider.System;
    }

    public AgentNetworkEvaluation? Network { get; private set; }

    public AgentEndpoint? Endpoint { get; private set; }

    public Uri? ApiBaseAddress => _api?.BaseAddress;

    public bool IsApiRunning => _api?.IsRunning == true;

    public string? ErrorMessage { get; private set; }

    public string? MdnsWarning { get; private set; }

    public async Task StartAsync(CancellationToken cancellationToken)
    {
        ObjectDisposedException.ThrowIf(_disposed, this);

        await _lifecycleGate.WaitAsync(cancellationToken).ConfigureAwait(false);

        try
        {
            if (_started)
            {
                return;
            }

            var storage = new AgentStorage(_paths.DatabasePath);
            await storage.InitializeAsync(cancellationToken).ConfigureAwait(false);
            var devices = new DeviceService(storage, _timeProvider);
            var pairing = new PairingManager(devices, _timeProvider);
            _devices = devices;
            _pairing = pairing;

            var network = AgentNetworkProbe.Evaluate();
            Network = network;

            if (!network.CanExposeApi || network.Address is null || network.InterfaceId is null)
            {
                ErrorMessage = network.Message;
                _started = true;
                return;
            }

            var certificateStore = new AgentCertificateStore(_paths.CertificatePath);
            _certificate = await certificateStore.LoadOrCreateAsync(cancellationToken).ConfigureAwait(false);

            var api = new AgentApiServer(
                network.Address,
                AgentDefaults.ApiPort,
                _certificate.Certificate,
                pairing,
                devices);
            await api.StartAsync(cancellationToken).ConfigureAwait(false);
            _api = api;
            Endpoint = new AgentEndpoint(
                network.Address,
                AgentDefaults.ApiPort,
                _certificate.FingerprintSha256);

            await StartMdnsAsync(network, cancellationToken).ConfigureAwait(false);
            _started = true;
        }
        finally
        {
            _lifecycleGate.Release();
        }
    }

    public async Task<PairingStartResult> BeginPairingAsync(
        DevicePermissions permissions,
        CancellationToken cancellationToken)
    {
        if (!IsApiRunning || Endpoint is null || _pairing is null)
        {
            throw new InvalidOperationException(
                "La API local no está activa. Comprueba que el PC esté en una red privada y que el firewall esté activado.");
        }

        return await _pairing.BeginPairingAsync(Endpoint, permissions, cancellationToken).ConfigureAwait(false);
    }

    public async Task CancelPairingAsync(CancellationToken cancellationToken)
    {
        var pairing = _pairing;

        if (pairing is null)
        {
            return;
        }

        await pairing.CancelPairingAsync(cancellationToken).ConfigureAwait(false);
    }

    public async Task<IReadOnlyList<DeviceRecord>> ListDevicesAsync(CancellationToken cancellationToken)
    {
        var devices = _devices
            ?? throw new InvalidOperationException("El agente todavía no está iniciado.");

        return await devices.ListDevicesAsync(cancellationToken).ConfigureAwait(false);
    }

    public async Task<bool> RevokeDeviceAsync(string deviceId, CancellationToken cancellationToken)
    {
        var devices = _devices
            ?? throw new InvalidOperationException("El agente todavía no está iniciado.");

        return await devices.RevokeAsync(deviceId, cancellationToken).ConfigureAwait(false);
    }

    public async Task StopAsync(CancellationToken cancellationToken)
    {
        await _lifecycleGate.WaitAsync(cancellationToken).ConfigureAwait(false);

        try
        {
            if (!_started && _api is null && _mdns is null)
            {
                return;
            }

            var mdns = _mdns;
            _mdns = null;

            if (mdns is not null)
            {
                mdns.Dispose();
            }

            var api = _api;
            _api = null;

            if (api is not null)
            {
                await api.DisposeAsync().ConfigureAwait(false);
            }

            Endpoint = null;
            _pairing?.Dispose();
            _pairing = null;
            _certificate?.Dispose();
            _certificate = null;
            _started = false;
        }
        finally
        {
            _lifecycleGate.Release();
        }
    }

    public async ValueTask DisposeAsync()
    {
        if (_disposed)
        {
            return;
        }

        _disposed = true;
        await StopAsync(CancellationToken.None).ConfigureAwait(false);
        _lifecycleGate.Dispose();
    }

    private async Task StartMdnsAsync(
        AgentNetworkEvaluation network,
        CancellationToken cancellationToken)
    {
        if (network.Address is null || network.InterfaceId is null || _certificate is null)
        {
            return;
        }

        var shortId = _certificate.FingerprintSha256[..8];
        var instanceName = $"{ProductInfo.DisplayName} {shortId}";
        var hostName = $"controlpc-{shortId}.local";
        var mdns = new AgentMdnsAdvertiser(
            network.Address,
            network.InterfaceId,
            AgentDefaults.ApiPort,
            instanceName,
            hostName);

        try
        {
            await Task.Run(mdns.Start, cancellationToken).ConfigureAwait(false);
            _mdns = mdns;
        }
        catch (OperationCanceledException)
        {
            mdns.Dispose();
            throw;
        }
        catch (Exception)
        {
            mdns.Dispose();
            MdnsWarning = "No se pudo publicar el servicio mDNS. El emparejamiento por QR sigue disponible.";
        }
    }
}
