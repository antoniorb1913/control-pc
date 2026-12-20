using System.IO;
using ControlPc.DesktopAgent.Files;
using ControlPc.DesktopAgent.Storage;

namespace ControlPc.DesktopAgent.Tests;

public sealed class FileRootAndCatalogTests
{
    private static readonly DateTimeOffset BaseTime = new(2026, 12, 15, 12, 0, 0, TimeSpan.Zero);

    [Fact]
    public async Task AddsListsAndRemovesAuthorizedRootsWithAudit()
    {
        using var directory = new TemporaryDirectory();
        var rootDirectory = Path.Combine(directory.Path, "Mis Archivos");
        Directory.CreateDirectory(rootDirectory);
        var (storage, service) = await CreateRootServiceAsync(directory.Path);
        var time = new FakeTimeProvider(BaseTime);
        service = new AuthorizedRootService(storage, time);

        var root = await service.AddAsync(rootDirectory, CancellationToken.None);
        var roots = await service.ListAsync(CancellationToken.None);
        var stored = Assert.Single(roots);

        Assert.Equal(Path.GetFullPath(rootDirectory), root.Path);
        Assert.Equal("Mis Archivos", root.Name);
        Assert.Equal(BaseTime, root.CreatedAtUtc);
        Assert.Equal(root, stored);

        var removed = await service.RemoveAsync(root.Id, CancellationToken.None);
        var removedAgain = await service.RemoveAsync(root.Id, CancellationToken.None);
        var audits = await storage.ListAuditAsync(10, CancellationToken.None);

        Assert.True(removed);
        Assert.False(removedAgain);
        Assert.Empty(await service.ListAsync(CancellationToken.None));
        Assert.Equal(
            ["file_root_removed", "file_root_added"],
            audits.Select(entry => entry.EventType).ToArray());
        Assert.All(audits, entry => Assert.Null(entry.DeviceId));
    }

    [Fact]
    public async Task RejectsDuplicatePathsAndUnsupportedLocations()
    {
        using var directory = new TemporaryDirectory();
        var rootDirectory = Path.Combine(directory.Path, "Datos");
        Directory.CreateDirectory(rootDirectory);
        var filePath = Path.Combine(directory.Path, "archivo.txt");
        await File.WriteAllTextAsync(filePath, "contenido");
        var (_, service) = await CreateRootServiceAsync(directory.Path);

        await service.AddAsync(rootDirectory, CancellationToken.None);
        var duplicate = await Assert.ThrowsAsync<FileOperationException>(
            () => service.AddAsync(rootDirectory.ToUpperInvariant(), CancellationToken.None));
        var relative = await Assert.ThrowsAsync<FileOperationException>(
            () => service.AddAsync("datos", CancellationToken.None));
        var file = await Assert.ThrowsAsync<FileOperationException>(
            () => service.AddAsync(filePath, CancellationToken.None));
        var missing = await Assert.ThrowsAsync<FileOperationException>(
            () => service.AddAsync(Path.Combine(directory.Path, "no-existe"), CancellationToken.None));
        var network = await Assert.ThrowsAsync<FileOperationException>(
            () => service.AddAsync(@"\\servidor\recurso", CancellationToken.None));

        Assert.Equal(FileErrorCodes.RootExists, duplicate.ErrorCode);
        Assert.Equal(FileErrorCodes.InvalidRootPath, relative.ErrorCode);
        Assert.Equal(FileErrorCodes.InvalidRootPath, file.ErrorCode);
        Assert.Equal(FileErrorCodes.InvalidRootPath, missing.ErrorCode);
        Assert.Equal(FileErrorCodes.UnsupportedRootDrive, network.ErrorCode);
    }

    [Fact]
    public async Task RejectsARootThatIsAReparsePoint()
    {
        using var directory = new TemporaryDirectory();
        var target = Path.Combine(directory.Path, "destino");
        var link = Path.Combine(directory.Path, "enlace");
        Directory.CreateDirectory(target);

        if (!TestJunctions.TryCreate(link, target))
        {
            return;
        }

        var (_, service) = await CreateRootServiceAsync(directory.Path);
        var exception = await Assert.ThrowsAsync<FileOperationException>(
            () => service.AddAsync(link, CancellationToken.None));

        Assert.Equal(FileErrorCodes.InvalidRootPath, exception.ErrorCode);
        Directory.Delete(link);
    }

    [Fact]
    public async Task ListsAndReadsMetadataWithoutExposingReservedOrJunctionEntries()
    {
        using var directory = new TemporaryDirectory();
        var rootDirectory = Path.Combine(directory.Path, "raiz");
        var subdirectory = Path.Combine(rootDirectory, "subcarpeta");
        var filePath = Path.Combine(rootDirectory, "archivo.txt");
        var nestedFilePath = Path.Combine(subdirectory, "archivo.txt");
        var reservedPath = Path.Combine(rootDirectory, ".controlpc-upload-test.part");
        var outsideDirectory = Path.Combine(directory.Path, "fuera");
        var secretPath = Path.Combine(outsideDirectory, "secreto.txt");
        var junctionPath = Path.Combine(rootDirectory, "enlace");
        Directory.CreateDirectory(subdirectory);
        Directory.CreateDirectory(outsideDirectory);
        await File.WriteAllTextAsync(filePath, "hola");
        await File.WriteAllTextAsync(nestedFilePath, "hola");
        await File.WriteAllTextAsync(reservedPath, "temporal");
        await File.WriteAllTextAsync(secretPath, "fuera de la raíz");
        var hasJunction = TestJunctions.TryCreate(junctionPath, outsideDirectory);
        var (_, service) = await CreateRootServiceAsync(directory.Path);
        var root = await service.AddAsync(rootDirectory, CancellationToken.None);
        var catalog = new FileCatalogService(service);

        var rootListing = await catalog.ListAsync(root.Id, null, CancellationToken.None);
        var listing = await catalog.ListAsync(root.Id, "subcarpeta", CancellationToken.None);
        var metadata = await catalog.GetMetadataAsync(root.Id, "archivo.txt", CancellationToken.None);
        var folderMetadata = await catalog.GetMetadataAsync(root.Id, "subcarpeta", CancellationToken.None);
        var nestedMetadata = await catalog.GetMetadataAsync(root.Id, "subcarpeta/archivo.txt", CancellationToken.None);

        Assert.Equal(
            ["subcarpeta", "archivo.txt"],
            rootListing.Entries.Select(entry => entry.Name).ToArray());
        Assert.True(rootListing.Entries[0].IsDirectory);
        var nestedEntry = Assert.Single(listing.Entries);
        Assert.Equal("archivo.txt", nestedEntry.Name);
        Assert.False(metadata.Entry.IsDirectory);
        Assert.Equal(4, metadata.Entry.SizeBytes);
        Assert.True(folderMetadata.Entry.IsDirectory);
        Assert.Null(folderMetadata.Entry.SizeBytes);
        Assert.Equal(4, nestedMetadata.Entry.SizeBytes);
        var missing = await Assert.ThrowsAsync<FileOperationException>(
            () => catalog.GetMetadataAsync(root.Id, "subcarpeta/no-existe.txt", CancellationToken.None));
        Assert.Equal(FileErrorCodes.FileNotFound, missing.ErrorCode);
        Assert.DoesNotContain(rootListing.Entries, entry => entry.Name == ".controlpc-upload-test.part");

        if (hasJunction)
        {
            Assert.DoesNotContain(rootListing.Entries, entry => entry.Name == "enlace");
            var exception = await Assert.ThrowsAsync<FileOperationException>(
                () => catalog.GetMetadataAsync(root.Id, "enlace/secreto.txt", CancellationToken.None));
            Assert.Equal(FileErrorCodes.InvalidPath, exception.ErrorCode);
            Directory.Delete(junctionPath);
        }

    }

    [Fact]
    public async Task RejectsTraversalAndAbsolutePaths()
    {
        using var directory = new TemporaryDirectory();
        var rootDirectory = Path.Combine(directory.Path, "raiz");
        Directory.CreateDirectory(rootDirectory);
        var outside = Path.Combine(directory.Path, "fuera.txt");
        await File.WriteAllTextAsync(outside, "fuera");
        var (_, service) = await CreateRootServiceAsync(directory.Path);
        var root = await service.AddAsync(rootDirectory, CancellationToken.None);
        var catalog = new FileCatalogService(service);

        var relative = await Assert.ThrowsAsync<FileOperationException>(
            () => catalog.GetMetadataAsync(root.Id, "../fuera.txt", CancellationToken.None));
        var absolute = await Assert.ThrowsAsync<FileOperationException>(
            () => catalog.ListAsync(root.Id, outside, CancellationToken.None));

        Assert.Equal(FileErrorCodes.InvalidPath, relative.ErrorCode);
        Assert.Equal(FileErrorCodes.InvalidPath, absolute.ErrorCode);
    }

    private static async Task<(AgentStorage Storage, AuthorizedRootService Service)> CreateRootServiceAsync(
        string directory)
    {
        var storage = new AgentStorage(Path.Combine(directory, "agent.db"));
        await storage.InitializeAsync(CancellationToken.None);
        return (storage, new AuthorizedRootService(storage, new FakeTimeProvider(BaseTime)));
    }
}
