using System.IO;
using System.Security.Cryptography;
using System.Text;
using ControlPc.DesktopAgent.Files;
using ControlPc.DesktopAgent.Storage;

namespace ControlPc.DesktopAgent.Tests;

public sealed class FileUploadServiceTests
{
    [Fact]
    public async Task ResumesAnUploadAfterTheServicesAreRecreated()
    {
        using var directory = new TemporaryDirectory();
        var rootDirectory = Path.Combine(directory.Path, "raiz");
        Directory.CreateDirectory(rootDirectory);
        var storage = new AgentStorage(Path.Combine(directory.Path, "agent.db"));
        await storage.InitializeAsync(CancellationToken.None);
        var time = new FakeTimeProvider(new DateTimeOffset(2026, 12, 20, 21, 0, 0, TimeSpan.Zero));
        var root = await new AuthorizedRootService(storage, time).AddAsync(rootDirectory, CancellationToken.None);
        var data = Encoding.UTF8.GetBytes("reanudar");
        var sha256 = Convert.ToHexStringLower(SHA256.HashData(data));
        var firstServices = new FileServices(storage, time);
        var upload = await firstServices.Uploads.CreateAsync(
            "device-1",
            root.Id,
            "archivo.txt",
            data.Length,
            sha256,
            overwrite: false,
            CancellationToken.None);
        await using (var firstChunk = new MemoryStream(data, 0, 3, writable: false))
        {
            var updated = await firstServices.Uploads.AppendChunkAsync(
                "device-1",
                upload.Id,
                $"bytes 0-2/{data.Length}",
                firstChunk,
                firstChunk.Length,
                CancellationToken.None);
            Assert.Equal(3, updated.TransferredBytes);
        }

        var secondServices = new FileServices(storage, time);
        var resumed = await secondServices.Uploads.GetAsync("device-1", upload.Id, CancellationToken.None);
        Assert.Equal(FileTransferStatus.InProgress, resumed.Status);
        Assert.Equal(3, resumed.TransferredBytes);

        await using (var secondChunk = new MemoryStream(data, 3, data.Length - 3, writable: false))
        {
            var completed = await secondServices.Uploads.AppendChunkAsync(
                "device-1",
                upload.Id,
                $"bytes 3-{data.Length - 1}/{data.Length}",
                secondChunk,
                secondChunk.Length,
                CancellationToken.None);
            Assert.Equal(FileTransferStatus.Completed, completed.Status);
        }

        Assert.Equal(data, await File.ReadAllBytesAsync(Path.Combine(rootDirectory, "archivo.txt")));
        Assert.Empty(Directory.GetFiles(rootDirectory, ".controlpc-*"));
    }
}
