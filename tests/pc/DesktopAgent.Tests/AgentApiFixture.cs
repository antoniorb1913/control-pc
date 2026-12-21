using System.Net;
using System.Net.Http;
using ControlPc.DesktopAgent.Alerts;
using ControlPc.DesktopAgent.Api;
using ControlPc.DesktopAgent.Cleanup;
using ControlPc.DesktopAgent.Devices;
using ControlPc.DesktopAgent.Files;
using ControlPc.DesktopAgent.History;
using ControlPc.DesktopAgent.Pairing;
using ControlPc.DesktopAgent.Security;
using ControlPc.DesktopAgent.Telemetry;
using AgentStorage = ControlPc.DesktopAgent.Storage.AgentStorage;

namespace ControlPc.DesktopAgent.Tests;

internal sealed class AgentApiFixture : IAsyncDisposable
{
    private readonly TemporaryDirectory _directory;
    private readonly HttpClientHandler _handler;
    private readonly AgentCertificate _certificate;

    private AgentApiFixture(
        TemporaryDirectory directory,
        AgentStorage storage,
        FakeTimeProvider time,
        DeviceService devices,
        HistoryQueryService history,
        PairingManager pairing,
        FakeTelemetrySource telemetrySource,
        FakeLogicalVolumeSource telemetryVolumes,
        TelemetryHub telemetryHub,
        AgentCertificate certificate,
        FileServices files,
        FakeRecycleBin recycleBin,
        CleanupService cleanup,
        CleanupPaths cleanupPaths,
        FakeRecycleBinMaintenance cleanupRecycleBin,
        FakeWindowsTempCleanup cleanupWindowsTemp,
        AgentApiServer server,
        HttpClientHandler handler,
        HttpClient client,
        AgentEndpoint endpoint)
    {
        _directory = directory;
        Storage = storage;
        Time = time;
        Devices = devices;
        History = history;
        Files = files;
        RecycleBin = recycleBin;
        Cleanup = cleanup;
        CleanupPaths = cleanupPaths;
        CleanupRecycleBin = cleanupRecycleBin;
        CleanupWindowsTemp = cleanupWindowsTemp;
        Pairing = pairing;
        TelemetrySource = telemetrySource;
        TelemetryVolumes = telemetryVolumes;
        TelemetryHub = telemetryHub;
        _certificate = certificate;
        Server = server;
        _handler = handler;
        Client = client;
        Endpoint = endpoint;
    }

    public AgentStorage Storage { get; }

    public DeviceService Devices { get; }

    public HistoryQueryService History { get; }

    public FileServices Files { get; }

    public FakeRecycleBin RecycleBin { get; }

    public CleanupService Cleanup { get; }

    public CleanupPaths CleanupPaths { get; }

    public FakeRecycleBinMaintenance CleanupRecycleBin { get; }

    public FakeWindowsTempCleanup CleanupWindowsTemp { get; }

    public string WorkingDirectory => _directory.Path;

    public PairingManager Pairing { get; }

    public FakeTelemetrySource TelemetrySource { get; }

    public FakeLogicalVolumeSource TelemetryVolumes { get; }

    public TelemetryHub TelemetryHub { get; }

    public FakeTimeProvider Time { get; }

    public AgentApiServer Server { get; }

    public HttpClient Client { get; }

    public AgentEndpoint Endpoint { get; }

    public static async Task<AgentApiFixture> CreateAsync(FileTransferOptions? fileOptions = null)
    {
        var directory = new TemporaryDirectory();
        var handler = new HttpClientHandler();
        HttpClient? client = null;
        AgentCertificate? certificate = null;
        PairingManager? pairing = null;
        TelemetryHub? telemetryHub = null;
        AgentApiServer? server = null;

        try
        {
            var storage = new AgentStorage(Path.Combine(directory.Path, "agent.db"));
            await storage.InitializeAsync(CancellationToken.None).ConfigureAwait(false);
            var time = new FakeTimeProvider(new DateTimeOffset(2026, 12, 15, 12, 0, 0, TimeSpan.Zero));
            var devices = new DeviceService(storage, time);
            var history = new HistoryQueryService(storage, time);
            var alerts = new AlertQueryService(storage);
            var recycleBin = new FakeRecycleBin();
            var files = new FileServices(storage, time, fileOptions, recycleBin);
            var downloadsPath = Path.Combine(directory.Path, "Downloads");
            var userTempPath = Path.Combine(directory.Path, "UserTemp");
            Directory.CreateDirectory(downloadsPath);
            Directory.CreateDirectory(userTempPath);
            var cleanupPaths = new CleanupPaths(downloadsPath, userTempPath);
            var cleanupRecycleBin = new FakeRecycleBinMaintenance();
            var cleanupWindowsTemp = new FakeWindowsTempCleanup();
            var cleanup = new CleanupService(
                storage,
                time,
                cleanupPaths,
                cleanupRecycleBin,
                cleanupWindowsTemp);
            pairing = new PairingManager(devices, time);
            var telemetrySource = new FakeTelemetrySource();
            var telemetryVolumes = new FakeLogicalVolumeSource();
            var hub = new TelemetryHub(
                telemetrySource,
                telemetryVolumes,
                time,
                TimeSpan.FromMilliseconds(100));
            telemetryHub = hub;
            devices.DeviceRevoked += (_, deviceId) => hub.DisconnectDevice(deviceId);
            var certificateStore = new AgentCertificateStore(Path.Combine(directory.Path, "agent.pfx.dpapi"));
            certificate = await certificateStore.LoadOrCreateAsync(CancellationToken.None).ConfigureAwait(false);
            server = new AgentApiServer(
                IPAddress.Loopback,
                port: 0,
                certificate.Certificate,
                pairing,
                devices,
                telemetryHub,
                history,
                alerts,
                files,
                cleanup);
            var baseAddress = await server.StartAsync(CancellationToken.None).ConfigureAwait(false);
            var expectedFingerprint = certificate.FingerprintSha256;

            handler.ServerCertificateCustomValidationCallback = (_, presentedCertificate, _, _) =>
                presentedCertificate is not null
                && string.Equals(
                    TestCertificate.Fingerprint(presentedCertificate),
                    expectedFingerprint,
                    StringComparison.Ordinal);

            client = new HttpClient(handler)
            {
                BaseAddress = baseAddress,
                Timeout = TimeSpan.FromSeconds(10)
            };
            var endpoint = new AgentEndpoint(IPAddress.Loopback, baseAddress.Port, certificate.FingerprintSha256);

            return new AgentApiFixture(
                directory,
                storage,
                time,
                devices,
                history,
                pairing,
                telemetrySource,
                telemetryVolumes,
                telemetryHub,
                certificate,
                files,
                recycleBin,
                cleanup,
                cleanupPaths,
                cleanupRecycleBin,
                cleanupWindowsTemp,
                server,
                handler,
                client,
                endpoint);
        }
        catch
        {
            client?.Dispose();
            handler.Dispose();
            if (server is not null)
            {
                await server.DisposeAsync().ConfigureAwait(false);
            }

            if (telemetryHub is not null)
            {
                await telemetryHub.DisposeAsync().ConfigureAwait(false);
            }

            pairing?.Dispose();
            certificate?.Dispose();
            directory.Dispose();
            throw;
        }
    }

    public async ValueTask DisposeAsync()
    {
        Client.Dispose();
        _handler.Dispose();
        await Server.DisposeAsync().ConfigureAwait(false);
        await TelemetryHub.DisposeAsync().ConfigureAwait(false);
        Pairing.Dispose();
        _certificate.Dispose();
        _directory.Dispose();
    }
}
