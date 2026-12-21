using System.Net.Sockets;
using ControlPc.Core;
using ControlPc.DesktopAgent.Alerts;
using ControlPc.DesktopAgent.Api;
using ControlPc.DesktopAgent.Cleanup;
using ControlPc.DesktopAgent.Devices;
using ControlPc.DesktopAgent.Files;
using ControlPc.DesktopAgent.History;
using ControlPc.DesktopAgent.Network;
using ControlPc.DesktopAgent.Pairing;
using ControlPc.DesktopAgent.Security;
using ControlPc.DesktopAgent.Storage;
using ControlPc.DesktopAgent.Telemetry;

namespace ControlPc.DesktopAgent;

internal sealed class AgentRuntime : IAsyncDisposable
{
    private readonly AgentPaths _paths;
    private readonly TimeProvider _timeProvider;
    private readonly Func<AgentNetworkEvaluation> _networkProbe;
    private readonly TimeSpan _networkCheckInterval;
    private readonly int _apiPort;
    private readonly bool _enableMdns;
    private readonly HistoryOptions _historyOptions;
    private readonly AlertOptions _alertOptions;
    private readonly SemaphoreSlim _lifecycleGate = new(1, 1);

    private AgentCertificateStore? _certificateStore;
    private DeviceService? _devices;
    private PairingManager? _pairing;
    private AgentCertificate? _certificate;
    private AgentApiServer? _api;
    private TelemetryHub? _telemetry;
    private HistoryRecorder? _historyRecorder;
    private HistoryQueryService? _historyQuery;
    private AlertEngine? _alertEngine;
    private AlertQueryService? _alertQuery;
    private FileServices? _files;
    private CleanupService? _cleanup;
    private AgentMdnsAdvertiser? _mdns;
    private AgentNetworkEvaluation? _network;
    private AgentEndpoint? _endpoint;
    private string? _exposureInterfaceId;
    private string? _errorMessage;
    private string? _mdnsWarning;
    private CancellationTokenSource? _networkMonitorCts;
    private Task? _networkMonitorTask;
    private bool _started;
    private bool _disposed;

    public AgentRuntime(
        AgentPaths? paths = null,
        TimeProvider? timeProvider = null,
        Func<AgentNetworkEvaluation>? networkProbe = null,
        TimeSpan? networkCheckInterval = null,
        int apiPort = AgentDefaults.ApiPort,
        bool enableMdns = true,
        HistoryOptions? historyOptions = null,
        AlertOptions? alertOptions = null)
    {
        if (apiPort is < 0 or > 65535)
        {
            throw new ArgumentOutOfRangeException(nameof(apiPort), apiPort, "El puerto de la API no es válido.");
        }

        if (networkCheckInterval is { } interval && interval <= TimeSpan.Zero)
        {
            throw new ArgumentOutOfRangeException(
                nameof(networkCheckInterval),
                networkCheckInterval,
                "El intervalo de comprobación de red debe ser positivo.");
        }

        _paths = paths ?? AgentPaths.Default;
        _timeProvider = timeProvider ?? TimeProvider.System;
        _networkProbe = networkProbe ?? AgentNetworkProbe.Evaluate;
        _networkCheckInterval = networkCheckInterval ?? TimeSpan.FromSeconds(5);
        _apiPort = apiPort;
        _enableMdns = enableMdns;
        _historyOptions = (historyOptions ?? HistoryOptions.Default).Validate();
        _alertOptions = (alertOptions ?? AlertOptions.Default).Validate();
    }

    public AgentNetworkEvaluation? Network => _network;

    public AgentEndpoint? Endpoint => _endpoint;

    public Uri? ApiBaseAddress => _api?.BaseAddress;

    public bool IsApiRunning => _api?.IsRunning == true;

    public bool IsMdnsRunning => _mdns is not null;

    public string? ErrorMessage => _errorMessage;

    public string? MdnsWarning => _mdnsWarning;

    public string? HistoryError => _historyRecorder?.LastError;

    public string? CertificateFingerprint => _certificate?.FingerprintSha256;

    public DateTimeOffset? CertificateNotAfterUtc => _certificate is null
        ? null
        : new DateTimeOffset(_certificate.Certificate.NotAfter.ToUniversalTime());

    public event EventHandler? StatusChanged;

    public async Task StartAsync(CancellationToken cancellationToken)
    {
        ObjectDisposedException.ThrowIf(_disposed, this);

        RuntimeState before;
        RuntimeState after;

        await _lifecycleGate.WaitAsync(cancellationToken).ConfigureAwait(false);

        try
        {
            if (_started)
            {
                return;
            }

            await InitializeServicesAsync(cancellationToken).ConfigureAwait(false);
            before = CaptureState();
            await ApplyNetworkEvaluationCoreAsync(EvaluateNetworkSafely(), cancellationToken).ConfigureAwait(false);
            _started = true;
            StartNetworkMonitor();
            after = CaptureState();
        }
        finally
        {
            _lifecycleGate.Release();
        }

        if (before != after)
        {
            RaiseStatusChanged();
        }
    }

    public async Task RefreshNetworkAsync(CancellationToken cancellationToken)
    {
        ObjectDisposedException.ThrowIf(_disposed, this);

        RuntimeState before;
        RuntimeState after;

        await _lifecycleGate.WaitAsync(cancellationToken).ConfigureAwait(false);

        try
        {
            if (!_started)
            {
                throw new InvalidOperationException("El agente todavía no está iniciado.");
            }

            before = CaptureState();
            await ApplyNetworkEvaluationCoreAsync(EvaluateNetworkSafely(), cancellationToken).ConfigureAwait(false);
            after = CaptureState();
        }
        finally
        {
            _lifecycleGate.Release();
        }

        if (before != after)
        {
            RaiseStatusChanged();
        }
    }

    public async Task RotateCertificateAsync(CancellationToken cancellationToken)
    {
        ObjectDisposedException.ThrowIf(_disposed, this);

        RuntimeState before;
        RuntimeState after;

        await _lifecycleGate.WaitAsync(cancellationToken).ConfigureAwait(false);

        try
        {
            if (!_started || _devices is null || _certificateStore is null)
            {
                throw new InvalidOperationException("El agente todavía no está iniciado.");
            }

            before = CaptureState();
            await StopExposureCoreAsync(cancellationToken).ConfigureAwait(false);

            var devices = await _devices.ListDevicesAsync(cancellationToken).ConfigureAwait(false);

            foreach (var device in devices.Where(device => device.RevokedAtUtc is null))
            {
                await _devices.RevokeAsync(device.Id, cancellationToken).ConfigureAwait(false);
            }

            _certificate?.Dispose();
            _certificate = null;
            _certificateStore.DeleteCertificate();

            await ApplyNetworkEvaluationCoreAsync(EvaluateNetworkSafely(), cancellationToken).ConfigureAwait(false);
            after = CaptureState();
        }
        finally
        {
            _lifecycleGate.Release();
        }

        if (before != after)
        {
            RaiseStatusChanged();
        }
    }

    public async Task<PairingStartResult> BeginPairingAsync(
        DevicePermissions permissions,
        CancellationToken cancellationToken)
    {
        await _lifecycleGate.WaitAsync(cancellationToken).ConfigureAwait(false);

        try
        {
            if (!IsApiRunning || _endpoint is null || _pairing is null)
            {
                throw new InvalidOperationException(
                    "La API local no está activa. Comprueba que el PC esté en una red privada y que el firewall esté activado.");
            }

            return await _pairing.BeginPairingAsync(_endpoint, permissions, cancellationToken).ConfigureAwait(false);
        }
        finally
        {
            _lifecycleGate.Release();
        }
    }

    public async Task CancelPairingAsync(CancellationToken cancellationToken)
    {
        await _lifecycleGate.WaitAsync(cancellationToken).ConfigureAwait(false);

        try
        {
            if (_pairing is not null)
            {
                await _pairing.CancelPairingAsync(cancellationToken).ConfigureAwait(false);
            }
        }
        finally
        {
            _lifecycleGate.Release();
        }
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

    public async Task<IReadOnlyList<AuthorizedRoot>> ListFileRootsAsync(CancellationToken cancellationToken)
    {
        return await RequireFiles().Roots.ListAsync(cancellationToken).ConfigureAwait(false);
    }

    public async Task<AuthorizedRoot> AddFileRootAsync(string selectedPath, CancellationToken cancellationToken)
    {
        return await RequireFiles().Roots.AddAsync(selectedPath, cancellationToken).ConfigureAwait(false);
    }

    public async Task<bool> RemoveFileRootAsync(string id, CancellationToken cancellationToken)
    {
        return await RequireFiles().Roots.RemoveAsync(id, cancellationToken).ConfigureAwait(false);
    }

    public async Task<CleanupPreview> PreviewCleanupAsync(CancellationToken cancellationToken)
    {
        return await RequireCleanup().PreviewAsync(null, cancellationToken).ConfigureAwait(false);
    }

    public async Task<CleanupExecutionResult> ExecuteCleanupAsync(
        CleanupExecutionRequest request,
        CancellationToken cancellationToken)
    {
        return await RequireCleanup().ExecuteAsync(null, request, cancellationToken).ConfigureAwait(false);
    }

    public async Task StopAsync(CancellationToken cancellationToken)
    {
        ObjectDisposedException.ThrowIf(_disposed, this);
        await StopCoreAsync(cancellationToken).ConfigureAwait(false);
    }

    public async ValueTask DisposeAsync()
    {
        if (_disposed)
        {
            return;
        }

        _disposed = true;
        await StopCoreAsync(CancellationToken.None).ConfigureAwait(false);
        _lifecycleGate.Dispose();
    }

    private async Task StopCoreAsync(CancellationToken cancellationToken)
    {
        RuntimeState before;
        RuntimeState after;

        await StopNetworkMonitorAsync().ConfigureAwait(false);

        await _lifecycleGate.WaitAsync(cancellationToken).ConfigureAwait(false);

        try
        {
            before = CaptureState();
            await StopExposureCoreAsync(cancellationToken).ConfigureAwait(false);
            var telemetry = _telemetry;
            _telemetry = null;

            if (telemetry is not null)
            {
                await telemetry.DisposeAsync().ConfigureAwait(false);
            }

            var historyRecorder = _historyRecorder;
            _historyRecorder = null;
            _historyQuery = null;
            var alertEngine = _alertEngine;
            _alertEngine = null;
            _alertQuery = null;
            _files = null;
            _cleanup = null;

            try
            {
                if (historyRecorder is not null)
                {
                    await historyRecorder.DisposeAsync().ConfigureAwait(false);
                }
            }
            finally
            {
                if (alertEngine is not null)
                {
                    await alertEngine.DisposeAsync().ConfigureAwait(false);
                }
            }

            if (_devices is not null)
            {
                _devices.DeviceRevoked -= HandleDeviceRevoked;
            }

            _pairing?.Dispose();
            _pairing = null;
            _certificate?.Dispose();
            _certificate = null;
            _network = null;
            _errorMessage = null;
            _mdnsWarning = null;
            _started = false;
            after = CaptureState();
        }
        finally
        {
            _lifecycleGate.Release();
        }

        if (before != after)
        {
            RaiseStatusChanged();
        }
    }

    private async Task InitializeServicesAsync(CancellationToken cancellationToken)
    {
        var storage = new AgentStorage(_paths.DatabasePath);
        await storage.InitializeAsync(cancellationToken).ConfigureAwait(false);
        _devices = new DeviceService(storage, _timeProvider);
        _devices.DeviceRevoked += HandleDeviceRevoked;
        _pairing = new PairingManager(_devices, _timeProvider);
        _certificateStore = new AgentCertificateStore(_paths.CertificatePath);
        _historyRecorder = new HistoryRecorder(storage, _historyOptions, _timeProvider);
        await _historyRecorder.InitializeAsync(cancellationToken).ConfigureAwait(false);
        _historyQuery = new HistoryQueryService(storage, _timeProvider);
        _alertEngine = new AlertEngine(storage, _alertOptions, _timeProvider);
        _alertQuery = new AlertQueryService(storage);
        _files = new FileServices(storage, _timeProvider);
        _cleanup = new CleanupService(storage, _timeProvider);
        _telemetry = new TelemetryHub(
            new SensorPipeTelemetrySource(),
            new WindowsLogicalVolumeSource(_timeProvider),
            _timeProvider,
            sampleRecorder: new CompositeTelemetrySampleRecorder(_historyRecorder, _alertEngine));
        _telemetry.StartSampling();
    }

    private async Task ApplyNetworkEvaluationCoreAsync(
        AgentNetworkEvaluation network,
        CancellationToken cancellationToken)
    {
        var address = network.Address;
        var interfaceId = network.InterfaceId;
        var canExpose = network.CanExposeApi && address is not null && interfaceId is not null;

        if (!canExpose)
        {
            await StopExposureCoreAsync(cancellationToken).ConfigureAwait(false);
            _network = network;
            _errorMessage = network.Message;
            _mdnsWarning = null;
            return;
        }

        var listenAddress = address!;
        var selectedInterfaceId = interfaceId!;

        var alreadyExposed = IsApiRunning
            && _endpoint is not null
            && _endpoint.Address.Equals(listenAddress)
            && string.Equals(_exposureInterfaceId, selectedInterfaceId, StringComparison.OrdinalIgnoreCase);

        if (alreadyExposed)
        {
            _network = network;
            _errorMessage = null;
            return;
        }

        await StopExposureCoreAsync(cancellationToken).ConfigureAwait(false);

        AgentCertificate certificate;

        try
        {
            certificate = await EnsureCertificateAsync(cancellationToken).ConfigureAwait(false);
        }
        catch (OperationCanceledException)
        {
            throw;
        }
        catch (Exception exception)
        {
            _network = network;
            _errorMessage = exception.Message;
            _mdnsWarning = null;
            return;
        }

        _network = network;
        _errorMessage = null;
        _mdnsWarning = null;

        AgentApiServer? api = null;
        var telemetry = _telemetry
            ?? throw new InvalidOperationException("La telemetría no está inicializada.");

        try
        {
            api = new AgentApiServer(
                listenAddress,
                _apiPort,
                certificate.Certificate,
                _pairing!,
                _devices!,
                telemetry,
                _historyQuery!,
                _alertQuery!,
                _files!,
                _cleanup!);
            var baseAddress = await api.StartAsync(cancellationToken).ConfigureAwait(false);
            _api = api;
            _endpoint = new AgentEndpoint(listenAddress, baseAddress.Port, certificate.FingerprintSha256);
            _exposureInterfaceId = selectedInterfaceId;

            if (_enableMdns)
            {
                await StartMdnsAsync(listenAddress, selectedInterfaceId, baseAddress.Port, cancellationToken).ConfigureAwait(false);
            }
        }
        catch (OperationCanceledException)
        {
            await StopExposureCoreAsync(CancellationToken.None).ConfigureAwait(false);
            throw;
        }
        catch (Exception exception)
        {
            await StopExposureCoreAsync(CancellationToken.None).ConfigureAwait(false);
            _errorMessage = BuildApiStartErrorMessage(exception, _apiPort);
        }
    }

    private async Task StopExposureCoreAsync(CancellationToken cancellationToken)
    {
        var mdns = _mdns;
        var api = _api;
        _mdns = null;
        _api = null;
        _endpoint = null;
        _exposureInterfaceId = null;

        try
        {
            mdns?.Dispose();
        }
        finally
        {
            try
            {
                if (api is not null)
                {
                    await api.DisposeAsync().ConfigureAwait(false);
                }
            }
            finally
            {
                if (_pairing is not null)
                {
                    await _pairing.CancelPairingAsync(cancellationToken).ConfigureAwait(false);
                }
            }
        }
    }

    private async Task<AgentCertificate> EnsureCertificateAsync(CancellationToken cancellationToken)
    {
        if (_certificate is not null)
        {
            return _certificate;
        }

        if (_certificateStore is null)
        {
            throw new InvalidOperationException("El almacén del certificado no está inicializado.");
        }

        _certificate = await _certificateStore.LoadOrCreateAsync(cancellationToken).ConfigureAwait(false);
        return _certificate;
    }

    private async Task StartMdnsAsync(
        System.Net.IPAddress address,
        string interfaceId,
        int port,
        CancellationToken cancellationToken)
    {
        if (_certificate is null)
        {
            return;
        }

        var shortId = _certificate.FingerprintSha256[..8];
        var instanceName = $"{ProductInfo.DisplayName} {shortId}";
        var hostName = $"controlpc-{shortId}.local";
        var mdns = new AgentMdnsAdvertiser(
            address,
            interfaceId,
            port,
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
            _mdnsWarning = "No se pudo publicar el servicio mDNS. El emparejamiento por QR sigue disponible.";
        }
    }

    private AgentNetworkEvaluation EvaluateNetworkSafely()
    {
        try
        {
            return _networkProbe();
        }
        catch (Exception)
        {
            return NetworkUnavailable();
        }
    }

    private static AgentNetworkEvaluation NetworkUnavailable()
    {
        return new AgentNetworkEvaluation(
            CanExposeApi: false,
            Address: null,
            InterfaceId: null,
            InterfaceIndex: 0,
            InterfaceName: null,
            AgentNetworkCategory.Unknown,
            FirewallEnabled: false,
            "No se pudo comprobar el perfil de red de Windows. La API local no se expone.");
    }

    private static string BuildApiStartErrorMessage(Exception exception, int port)
    {
        for (var current = exception; current is not null; current = current.InnerException)
        {
            if (current is SocketException { SocketErrorCode: SocketError.AddressAlreadyInUse })
            {
                return $"No se pudo iniciar la API local porque el puerto {port} está ocupado.";
            }
        }

        return "No se pudo iniciar la API local. Comprueba que la red privada siga activa y que el puerto esté libre.";
    }

    private void StartNetworkMonitor()
    {
        if (_networkMonitorTask is not null)
        {
            return;
        }

        _networkMonitorCts = new CancellationTokenSource();
        _networkMonitorTask = Task.Run(() => MonitorNetworkAsync(_networkMonitorCts.Token));
    }

    private async Task MonitorNetworkAsync(CancellationToken cancellationToken)
    {
        try
        {
            using var timer = new PeriodicTimer(_networkCheckInterval);

            while (await timer.WaitForNextTickAsync(cancellationToken).ConfigureAwait(false))
            {
                try
                {
                    await RefreshNetworkAsync(cancellationToken).ConfigureAwait(false);
                }
                catch (OperationCanceledException) when (cancellationToken.IsCancellationRequested)
                {
                    break;
                }
                catch (Exception)
                {
                    await HandleNetworkMonitoringFailureAsync().ConfigureAwait(false);
                }
            }
        }
        catch (OperationCanceledException) when (cancellationToken.IsCancellationRequested)
        {
        }
    }

    private async Task HandleNetworkMonitoringFailureAsync()
    {
        RuntimeState before;
        RuntimeState after;

        await _lifecycleGate.WaitAsync(CancellationToken.None).ConfigureAwait(false);

        try
        {
            if (!_started)
            {
                return;
            }

            before = CaptureState();
            await StopExposureCoreAsync(CancellationToken.None).ConfigureAwait(false);
            _network = NetworkUnavailable();
            _errorMessage = _network.Message;
            _mdnsWarning = null;
            after = CaptureState();
        }
        finally
        {
            _lifecycleGate.Release();
        }

        if (before != after)
        {
            RaiseStatusChanged();
        }
    }

    private async Task StopNetworkMonitorAsync()
    {
        var cts = _networkMonitorCts;
        var task = _networkMonitorTask;
        _networkMonitorCts = null;
        _networkMonitorTask = null;
        cts?.Cancel();

        if (task is not null)
        {
            try
            {
                await task.ConfigureAwait(false);
            }
            catch (OperationCanceledException)
            {
            }
            catch (Exception)
            {
                // El fallo del vigilante no debe impedir liberar la API y la base.
            }
        }

        cts?.Dispose();
    }

    private RuntimeState CaptureState()
    {
        return new RuntimeState(
            _network,
            _endpoint,
            _errorMessage,
            _mdnsWarning,
            IsApiRunning,
            IsMdnsRunning,
            CertificateFingerprint);
    }

    private void RaiseStatusChanged()
    {
        StatusChanged?.Invoke(this, EventArgs.Empty);
    }

    private void HandleDeviceRevoked(object? sender, string deviceId)
    {
        _telemetry?.DisconnectDevice(deviceId);
    }

    private sealed record RuntimeState(
        AgentNetworkEvaluation? Network,
        AgentEndpoint? Endpoint,
        string? ErrorMessage,
        string? MdnsWarning,
        bool IsApiRunning,
        bool IsMdnsRunning,
        string? CertificateFingerprint);

    private FileServices RequireFiles()
    {
        return _files ?? throw new InvalidOperationException("El agente todavía no está iniciado.");
    }

    private CleanupService RequireCleanup()
    {
        return _cleanup ?? throw new InvalidOperationException("El agente todavía no está iniciado.");
    }
}
