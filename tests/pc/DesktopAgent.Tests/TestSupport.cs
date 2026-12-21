using System.Diagnostics;
using System.IO;
using System.Net;
using System.Security.Cryptography;
using System.Security.Cryptography.X509Certificates;
using ControlPc.DesktopAgent.Cleanup;
using ControlPc.DesktopAgent.Devices;
using ControlPc.DesktopAgent.Files;
using ControlPc.DesktopAgent.Pairing;
using ControlPc.DesktopAgent.Storage;

namespace ControlPc.DesktopAgent.Tests;

internal sealed class FakeTimeProvider : TimeProvider
{
    private DateTimeOffset _utcNow;

    public FakeTimeProvider(DateTimeOffset utcNow)
    {
        _utcNow = utcNow.ToUniversalTime();
    }

    public override DateTimeOffset GetUtcNow()
    {
        return _utcNow;
    }

    public void Advance(TimeSpan duration)
    {
        _utcNow += duration;
    }
}

internal sealed class TemporaryDirectory : IDisposable
{
    public TemporaryDirectory()
    {
        Path = System.IO.Path.Combine(
            System.IO.Path.GetTempPath(),
            "ControlPc.Tests",
            Guid.NewGuid().ToString("N"));
        Directory.CreateDirectory(Path);
    }

    public string Path { get; }

    public void Dispose()
    {
        try
        {
            Directory.Delete(Path, recursive: true);
        }
        catch (IOException)
        {
            // Un archivo todavía puede estar abierto por el sistema; el directorio temporal lo limpiará.
        }
        catch (UnauthorizedAccessException)
        {
            // Igual que en el caso anterior, no se oculta como un fallo funcional del test.
        }
    }
}

internal sealed class FakeRecycleBin : IRecycleBin
{
    public List<string> DeletedPaths { get; } = [];

    public bool Succeeds { get; set; } = true;

    public bool DeleteToRecycleBin(string fullPath)
    {
        DeletedPaths.Add(fullPath);
        return Succeeds;
    }
}

internal sealed class FakeRecycleBinMaintenance : IRecycleBinMaintenance
{
    public RecycleBinStats Stats { get; set; } = new(0, 0);

    public RecycleBinEmptyOutcome EmptyOutcome { get; set; } = new(true, 0, 0, 0, 0, null);

    public Exception? QueryFailure { get; set; }

    public Exception? EmptyFailure { get; set; }

    public int QueryCalls { get; private set; }

    public int EmptyCalls { get; private set; }

    public RecycleBinStats Query()
    {
        QueryCalls++;

        if (QueryFailure is not null)
        {
            throw QueryFailure;
        }

        return Stats;
    }

    public RecycleBinEmptyOutcome Empty()
    {
        EmptyCalls++;

        if (EmptyFailure is not null)
        {
            throw EmptyFailure;
        }

        return EmptyOutcome;
    }
}

internal sealed class FakeWindowsTempCleanup : IWindowsTempCleanup
{
    public WindowsTempPreview PreviewResult { get; set; } = new(true, 0, 0, null);

    public WindowsTempCleanupOutcome CleanOutcome { get; set; } = new(true, true, 0, 0, 0, 0, null);

    public int PreviewCalls { get; private set; }

    public int CleanCalls { get; private set; }

    public Task<WindowsTempPreview> PreviewAsync(CancellationToken cancellationToken)
    {
        PreviewCalls++;
        return Task.FromResult(PreviewResult);
    }

    public Task<WindowsTempCleanupOutcome> CleanAsync(CancellationToken cancellationToken)
    {
        CleanCalls++;
        return Task.FromResult(CleanOutcome);
    }
}

internal static class TestCertificate
{
    public static string Fingerprint(X509Certificate2 certificate)
    {
        ArgumentNullException.ThrowIfNull(certificate);
        return Convert.ToHexStringLower(SHA256.HashData(certificate.RawData));
    }
}

internal static class TestJunctions
{
    public static bool TryCreate(string linkPath, string targetPath)
    {
        var startInfo = new ProcessStartInfo("cmd.exe")
        {
            UseShellExecute = false,
            CreateNoWindow = true,
            RedirectStandardOutput = true,
            RedirectStandardError = true,
        };
        startInfo.ArgumentList.Add("/c");
        startInfo.ArgumentList.Add("mklink");
        startInfo.ArgumentList.Add("/J");
        startInfo.ArgumentList.Add(linkPath);
        startInfo.ArgumentList.Add(targetPath);

        try
        {
            using var process = Process.Start(startInfo);

            if (process is null)
            {
                return false;
            }

            if (!process.WaitForExit(5000))
            {
                process.Kill();
                return false;
            }

            return process.ExitCode == 0;
        }
        catch (Exception exception) when (exception is IOException or UnauthorizedAccessException or System.ComponentModel.Win32Exception)
        {
            return false;
        }
    }
}

internal sealed class PairingTestContext : IDisposable
{
    private readonly TemporaryDirectory _directory;

    private PairingTestContext(
        TemporaryDirectory directory,
        AgentStorage storage,
        DeviceService devices,
        PairingManager pairing,
        FakeTimeProvider time,
        AgentEndpoint endpoint)
    {
        _directory = directory;
        Storage = storage;
        Devices = devices;
        Pairing = pairing;
        Time = time;
        Endpoint = endpoint;
    }

    public AgentStorage Storage { get; }

    public DeviceService Devices { get; }

    public PairingManager Pairing { get; }

    public FakeTimeProvider Time { get; }

    public AgentEndpoint Endpoint { get; }

    public static async Task<PairingTestContext> CreateAsync()
    {
        var directory = new TemporaryDirectory();

        try
        {
            var storage = new AgentStorage(Path.Combine(directory.Path, "agent.db"));
            await storage.InitializeAsync(CancellationToken.None).ConfigureAwait(false);
            var time = new FakeTimeProvider(new DateTimeOffset(2026, 12, 15, 12, 0, 0, TimeSpan.Zero));
            var devices = new DeviceService(storage, time);
            var pairing = new PairingManager(devices, time);
            var endpoint = new AgentEndpoint(IPAddress.Loopback, 54444, new string('a', 64));

            return new PairingTestContext(directory, storage, devices, pairing, time, endpoint);
        }
        catch
        {
            directory.Dispose();
            throw;
        }
    }

    public void Dispose()
    {
        Pairing.Dispose();
        _directory.Dispose();
    }
}
