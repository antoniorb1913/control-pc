using System.Buffers;
using System.IO;
using System.Net.WebSockets;
using System.Security.Cryptography.X509Certificates;
using ControlPc.DesktopAgent.Telemetry;
using ControlPc.Protocol.V1;
using Google.Protobuf;
using CoreSensors = ControlPc.Core.Sensors;

namespace ControlPc.DesktopAgent.Tests;

internal sealed class FakeTelemetrySource : ITelemetrySource
{
    private readonly object _gate = new();
    private TelemetrySourceSample _sample = TelemetryTestData.Sample();
    private bool _unavailable;

    public void SetSample(TelemetrySourceSample sample)
    {
        lock (_gate)
        {
            _sample = sample;
            _unavailable = false;
        }
    }

    public void SetUnavailable()
    {
        lock (_gate)
        {
            _unavailable = true;
        }
    }

    public Task<TelemetrySourceSample> ReadAsync(CancellationToken cancellationToken)
    {
        cancellationToken.ThrowIfCancellationRequested();

        lock (_gate)
        {
            if (_unavailable)
            {
                throw new IOException("Servicio de sensores no disponible en la prueba.");
            }

            return Task.FromResult(_sample);
        }
    }

    public ValueTask DisposeAsync()
    {
        return ValueTask.CompletedTask;
    }
}

internal sealed class FakeLogicalVolumeSource : ILogicalVolumeSource
{
    private readonly object _gate = new();
    private IReadOnlyList<DiscoveredLogicalVolume> _volumes = [];
    private bool _fail;

    public void SetVolumes(params DiscoveredLogicalVolume[] volumes)
    {
        lock (_gate)
        {
            _volumes = volumes;
            _fail = false;
        }
    }

    public void SetUnavailable()
    {
        lock (_gate)
        {
            _fail = true;
        }
    }

    public Task<IReadOnlyList<DiscoveredLogicalVolume>> ReadAsync(CancellationToken cancellationToken)
    {
        cancellationToken.ThrowIfCancellationRequested();

        lock (_gate)
        {
            if (_fail)
            {
                throw new IOException("Volúmenes no disponibles en la prueba.");
            }

            return Task.FromResult(_volumes);
        }
    }
}

internal static class TelemetryTestData
{
    public static DateTimeOffset ObservedAt { get; } =
        new(2026, 12, 15, 12, 0, 0, TimeSpan.Zero);

    public static CoreSensors.SensorDescriptor Descriptor(
        string id,
        string name,
        string sensorType,
        string hardwareGroup,
        string? hardwareId = null,
        string? hardwareName = null)
    {
        return new CoreSensors.SensorDescriptor(
            id,
            name,
            sensorType,
            hardwareId ?? $"{hardwareGroup}-hardware",
            hardwareName ?? $"{hardwareGroup} hardware",
            hardwareGroup,
            hardwareGroup);
    }

    public static CoreSensors.SensorReading Reading(
        string id,
        float? value,
        CoreSensors.SensorState state = CoreSensors.SensorState.Ok)
    {
        return new CoreSensors.SensorReading(id, value, state, ObservedAt);
    }

    public static CoreSensors.SensorCatalog Catalog(params CoreSensors.SensorDescriptor[] descriptors)
    {
        return new CoreSensors.SensorCatalog(descriptors);
    }

    public static CoreSensors.SensorSnapshot Snapshot(params CoreSensors.SensorReading[] readings)
    {
        return new CoreSensors.SensorSnapshot(ObservedAt, readings);
    }

    public static TelemetrySourceSample Sample(
        CoreSensors.SensorCatalog catalog,
        params CoreSensors.SensorReading[] readings)
    {
        return new TelemetrySourceSample(catalog, Snapshot(readings));
    }

    public static TelemetrySourceSample Sample()
    {
        return Sample(Catalog());
    }
}

internal static class TelemetrySamples
{
    public const string CpuTemperatureId = "cpu-temp";
    public const string CpuLoadId = "cpu-load";
    public const string SsdTemperatureId = "ssd-temp";
    public const string GpuTemperatureId = "gpu-temp";
    public const string CpuFanId = "cpu-fan";
    public const string DiskModel = "Test NVMe";

    public static CoreSensors.SensorDescriptor CpuTemperature { get; } =
        TelemetryTestData.Descriptor(
            CpuTemperatureId,
            "CPU Package",
            "temperature",
            "cpu",
            hardwareId: "cpu-hardware",
            hardwareName: "Test CPU");

    public static CoreSensors.SensorDescriptor CpuLoad { get; } =
        TelemetryTestData.Descriptor(
            CpuLoadId,
            "CPU Total",
            "load",
            "cpu",
            hardwareId: "cpu-hardware",
            hardwareName: "Test CPU");

    public static CoreSensors.SensorDescriptor SsdTemperature { get; } =
        TelemetryTestData.Descriptor(
            SsdTemperatureId,
            "Composite Temperature",
            "temperature",
            "storage",
            hardwareId: "storage-hardware",
            hardwareName: DiskModel);

    public static CoreSensors.SensorDescriptor GpuTemperature { get; } =
        TelemetryTestData.Descriptor(
            GpuTemperatureId,
            "GPU Temperature",
            "temperature",
            "gpu",
            hardwareId: "gpu-hardware",
            hardwareName: "Test GPU");

    public static CoreSensors.SensorDescriptor CpuFan { get; } =
        TelemetryTestData.Descriptor(
            CpuFanId,
            "CPU Fan",
            "fan",
            "cpu",
            hardwareId: "cpu-hardware",
            hardwareName: "Test CPU");

    public static TelemetrySourceSample Standard(
        float cpuTemperature = 55,
        float cpuLoad = 20,
        float ssdTemperature = 42)
    {
        var catalog = TelemetryTestData.Catalog(
            CpuTemperature,
            CpuLoad,
            SsdTemperature);

        return TelemetryTestData.Sample(
            catalog,
            TelemetryTestData.Reading(CpuTemperatureId, cpuTemperature),
            TelemetryTestData.Reading(CpuLoadId, cpuLoad),
            TelemetryTestData.Reading(SsdTemperatureId, ssdTemperature));
    }

    public static DiscoveredLogicalVolume Volume(
        ulong usedBytes = 400,
        ulong freeBytes = 600,
        ulong totalBytes = 1000,
        string diskModel = DiskModel)
    {
        return new DiscoveredLogicalVolume(
            "C:",
            "Windows",
            "NTFS",
            usedBytes,
            freeBytes,
            totalBytes,
            diskModel);
    }
}

internal sealed class TelemetryTestClient : IAsyncDisposable
{
    private static readonly TimeSpan ReceiveTimeout = TimeSpan.FromSeconds(5);

    private readonly ClientWebSocket _socket = new();

    private TelemetryTestClient()
    {
    }

    public static async Task<TelemetryTestClient> ConnectAsync(
        AgentApiFixture fixture,
        string token,
        CancellationToken cancellationToken)
    {
        ArgumentNullException.ThrowIfNull(fixture);
        ArgumentException.ThrowIfNullOrWhiteSpace(token);

        var client = new TelemetryTestClient();
        var expectedFingerprint = fixture.Endpoint.CertificateFingerprintSha256;
        var baseAddress = fixture.Client.BaseAddress
            ?? throw new InvalidOperationException("La API de prueba no tiene dirección.");
        var uri = new UriBuilder(baseAddress)
        {
            Scheme = "wss",
            Path = AgentDefaults.TelemetryPath
        }.Uri;

        client._socket.Options.RemoteCertificateValidationCallback = (_, certificate, _, _) =>
            certificate is X509Certificate2 serverCertificate
            && string.Equals(
                TestCertificate.Fingerprint(serverCertificate),
                expectedFingerprint,
                StringComparison.Ordinal);
        client._socket.Options.SetRequestHeader("Authorization", $"Bearer {token}");

        try
        {
            await client._socket.ConnectAsync(uri, cancellationToken).ConfigureAwait(false);
            return client;
        }
        catch
        {
            client._socket.Dispose();
            throw;
        }
    }

    public async Task SendAsync(ClientMessage message, CancellationToken cancellationToken = default)
    {
        await _socket
            .SendAsync(message.ToByteArray(), WebSocketMessageType.Binary, true, cancellationToken)
            .ConfigureAwait(false);
    }

    public async Task<ServerMessage> ReceiveAsync(CancellationToken cancellationToken = default)
    {
        using var timeout = CancellationTokenSource.CreateLinkedTokenSource(cancellationToken);
        timeout.CancelAfter(ReceiveTimeout);
        var buffer = ArrayPool<byte>.Shared.Rent(128 * 1024);

        try
        {
            using var message = new MemoryStream();
            WebSocketReceiveResult result;

            do
            {
                result = await _socket
                    .ReceiveAsync(new ArraySegment<byte>(buffer), timeout.Token)
                    .ConfigureAwait(false);

                if (result.MessageType == WebSocketMessageType.Close)
                {
                    throw new InvalidOperationException(
                        $"El servidor cerró la conexión con estado {result.CloseStatus}.");
                }

                if (result.MessageType != WebSocketMessageType.Binary)
                {
                    throw new InvalidOperationException("El servidor envió un mensaje que no es binario.");
                }

                message.Write(buffer, 0, result.Count);
            }
            while (!result.EndOfMessage);

            return ServerMessage.Parser.ParseFrom(message.ToArray());
        }
        finally
        {
            ArrayPool<byte>.Shared.Return(buffer);
        }
    }

    public async Task<ServerMessage> WaitForAsync(
        Func<ServerMessage, bool> predicate,
        CancellationToken cancellationToken = default)
    {
        using var timeout = CancellationTokenSource.CreateLinkedTokenSource(cancellationToken);
        timeout.CancelAfter(ReceiveTimeout);

        while (true)
        {
            var message = await ReceiveAsync(timeout.Token).ConfigureAwait(false);

            if (predicate(message))
            {
                return message;
            }
        }
    }

    public async Task<WebSocketCloseStatus?> WaitForCloseAsync(
        CancellationToken cancellationToken = default)
    {
        using var timeout = CancellationTokenSource.CreateLinkedTokenSource(cancellationToken);
        timeout.CancelAfter(ReceiveTimeout);
        var buffer = ArrayPool<byte>.Shared.Rent(1024);

        try
        {
            while (true)
            {
                WebSocketReceiveResult result;

                try
                {
                    result = await _socket
                        .ReceiveAsync(new ArraySegment<byte>(buffer), timeout.Token)
                        .ConfigureAwait(false);
                }
                catch (WebSocketException)
                {
                    return null;
                }
                catch (IOException)
                {
                    return null;
                }

                if (result.MessageType == WebSocketMessageType.Close)
                {
                    return result.CloseStatus;
                }
            }
        }
        finally
        {
            ArrayPool<byte>.Shared.Return(buffer);
        }
    }

    public async ValueTask DisposeAsync()
    {
        if (_socket.State == WebSocketState.Open)
        {
            using var timeout = new CancellationTokenSource();
            timeout.CancelAfter(TimeSpan.FromSeconds(2));

            try
            {
                await _socket
                    .CloseAsync(WebSocketCloseStatus.NormalClosure, string.Empty, timeout.Token)
                    .ConfigureAwait(false);
            }
            catch (OperationCanceledException)
            {
                _socket.Abort();
            }
            catch (WebSocketException)
            {
                _socket.Abort();
            }
        }

        _socket.Dispose();
    }
}
