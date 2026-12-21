using System.IO;
using System.Net;
using System.Net.Http.Headers;
using System.Net.Http.Json;
using System.Security.Cryptography;
using System.Text;
using ControlPc.DesktopAgent.Api;
using ControlPc.DesktopAgent.Devices;
using ControlPc.DesktopAgent.Files;

namespace ControlPc.DesktopAgent.Tests;

public sealed class FilesApiTests
{
    [Fact]
    public async Task RequiresFilesPermissionAndListsLimits()
    {
        await using var fixture = await AgentApiFixture.CreateAsync();
        using var anonymous = await fixture.Client.GetAsync(AgentDefaults.FileRootsPath);
        Assert.Equal(HttpStatusCode.Unauthorized, anonymous.StatusCode);

        await AuthorizeAsync(fixture, DevicePermissions.Monitor, "Solo monitor");
        using var forbidden = await fixture.Client.GetAsync(AgentDefaults.FileRootsPath);
        await AssertErrorAsync(forbidden, HttpStatusCode.Forbidden, "forbidden");

        await AuthorizeFilesAsync(fixture);
        var root = await AddRootAsync(fixture);
        using var response = await fixture.Client.GetAsync(AgentDefaults.FileRootsPath);
        var body = await ReadAsync<AgentFileRootsResponse>(response, HttpStatusCode.OK);
        var listedRoot = Assert.Single(body.Roots);

        Assert.Equal(root.Root.Id, listedRoot.Id);
        Assert.Equal(root.Root.Name, listedRoot.Name);
        Assert.Equal(root.Root.Path, listedRoot.Path);
        Assert.Equal(FileTransferOptions.DefaultMaxUploadBytes, body.MaxUploadBytes);
        Assert.Equal(FileTransferOptions.DefaultMaxChunkBytes, body.MaxChunkBytes);
    }

    [Fact]
    public async Task ListsEntriesAndMetadataAndRejectsUnsafePaths()
    {
        await using var fixture = await AgentApiFixture.CreateAsync();
        await AuthorizeFilesAsync(fixture);
        var root = await AddRootAsync(fixture);
        var subdirectory = Path.Combine(root.RootPath, "subcarpeta");
        Directory.CreateDirectory(subdirectory);
        await File.WriteAllTextAsync(Path.Combine(root.RootPath, "archivo.txt"), "hola");
        await File.WriteAllTextAsync(Path.Combine(subdirectory, "nieto.txt"), "mundo");
        await File.WriteAllTextAsync(Path.Combine(root.RootPath, ".controlpc-upload-test.part"), "temporal");

        using var rootResponse = await fixture.Client.GetAsync(EntriesUrl(root.Root));
        var rootListing = await ReadAsync<AgentFileListingResponse>(rootResponse, HttpStatusCode.OK);
        using var subResponse = await fixture.Client.GetAsync(EntriesUrl(root.Root, "subcarpeta"));
        var subListing = await ReadAsync<AgentFileListingResponse>(subResponse, HttpStatusCode.OK);
        using var fileResponse = await fixture.Client.GetAsync(MetadataUrl(root.Root, "subcarpeta/nieto.txt"));
        var fileMetadata = await ReadAsync<AgentFileMetadataResponse>(fileResponse, HttpStatusCode.OK);
        using var directoryResponse = await fixture.Client.GetAsync(MetadataUrl(root.Root, "subcarpeta"));
        var directoryMetadata = await ReadAsync<AgentFileMetadataResponse>(directoryResponse, HttpStatusCode.OK);
        using var missingResponse = await fixture.Client.GetAsync(MetadataUrl(root.Root, "no-existe.txt"));
        await AssertErrorAsync(missingResponse, HttpStatusCode.NotFound, "file_not_found");
        using var traversalResponse = await fixture.Client.GetAsync(MetadataUrl(root.Root, "../fuera.txt"));
        await AssertErrorAsync(traversalResponse, HttpStatusCode.BadRequest, "invalid_path");
        using var absoluteResponse = await fixture.Client.GetAsync(MetadataUrl(root.Root, @"C:\Windows\win.ini"));
        await AssertErrorAsync(absoluteResponse, HttpStatusCode.BadRequest, "invalid_path");
        using var reservedResponse = await fixture.Client.GetAsync(
            MetadataUrl(root.Root, ".controlpc-upload-test.part"));
        await AssertErrorAsync(reservedResponse, HttpStatusCode.BadRequest, "invalid_path");
        using var directoryDownload = await fixture.Client.GetAsync(ContentUrl(root.Root, "subcarpeta"));
        await AssertErrorAsync(directoryDownload, HttpStatusCode.BadRequest, "not_a_file");

        Assert.Equal(string.Empty, rootListing.Path);
        Assert.Equal(["subcarpeta", "archivo.txt"], rootListing.Entries.Select(entry => entry.Name).ToArray());
        Assert.Equal("subcarpeta", subListing.Path);
        var nestedEntry = Assert.Single(subListing.Entries);
        Assert.Equal("nieto.txt", nestedEntry.Name);
        Assert.Equal("subcarpeta/nieto.txt", nestedEntry.Path);
        Assert.Equal("file", nestedEntry.Kind);
        Assert.Equal(5, nestedEntry.SizeBytes);
        Assert.Equal("file", fileMetadata.Entry.Kind);
        Assert.Equal(5, fileMetadata.Entry.SizeBytes);
        Assert.Equal("directory", directoryMetadata.Entry.Kind);
        Assert.Null(directoryMetadata.Entry.SizeBytes);
    }

    [Fact]
    public async Task DownloadsFilesWithRangesAndRecordsTransferHistory()
    {
        await using var fixture = await AgentApiFixture.CreateAsync();
        await AuthorizeFilesAsync(fixture);
        var root = await AddRootAsync(fixture);
        var data = Encoding.UTF8.GetBytes("0123456789");
        await File.WriteAllBytesAsync(Path.Combine(root.RootPath, "archivo.bin"), data);

        using var fullResponse = await fixture.Client.GetAsync(ContentUrl(root.Root, "archivo.bin"));
        var fullData = await fullResponse.Content.ReadAsByteArrayAsync();

        Assert.Equal(HttpStatusCode.OK, fullResponse.StatusCode);
        Assert.Equal(data, fullData);
        Assert.Equal(10, fullResponse.Content.Headers.ContentLength);
        Assert.Equal("bytes", Assert.Single(fullResponse.Headers.GetValues("Accept-Ranges")));

        var afterFull = await GetTransfersAsync(fixture);
        var fullTransfer = Assert.Single(afterFull.Transfers);
        Assert.Equal("download", fullTransfer.Direction);
        Assert.Equal("completed", fullTransfer.Status);
        Assert.Equal("archivo.bin", fullTransfer.Name);
        Assert.Equal("archivo.bin", fullTransfer.Path);
        Assert.Equal(10, fullTransfer.TotalBytes);
        Assert.Equal(10, fullTransfer.TransferredBytes);

        using var rangeRequest = new HttpRequestMessage(HttpMethod.Get, ContentUrl(root.Root, "archivo.bin"));
        rangeRequest.Headers.Range = new RangeHeaderValue(2, 5);
        using var rangeResponse = await fixture.Client.SendAsync(rangeRequest);
        var rangeData = await rangeResponse.Content.ReadAsByteArrayAsync();

        Assert.Equal(HttpStatusCode.PartialContent, rangeResponse.StatusCode);
        Assert.Equal("2345", Encoding.UTF8.GetString(rangeData));
        Assert.Equal("bytes 2-5/10", rangeResponse.Content.Headers.ContentRange?.ToString());

        var afterRange = await GetTransfersAsync(fixture);
        Assert.Equal(2, afterRange.Transfers.Count);
        Assert.Contains(afterRange.Transfers, transfer =>
            transfer.Direction == "download"
            && transfer.Status == "completed"
            && transfer.TransferredBytes == 4
            && transfer.TotalBytes == 4);

        using var invalidRequest = new HttpRequestMessage(HttpMethod.Get, ContentUrl(root.Root, "archivo.bin"));
        invalidRequest.Headers.Range = new RangeHeaderValue(20, 30);
        using var invalidResponse = await fixture.Client.SendAsync(invalidRequest);
        var invalidError = await AssertErrorAsync(
            invalidResponse,
            HttpStatusCode.RequestedRangeNotSatisfiable,
            "range_not_satisfiable");

        Assert.Equal("bytes */10", invalidResponse.Content.Headers.ContentRange?.ToString());
        Assert.False(string.IsNullOrWhiteSpace(invalidError.Message));
        Assert.Equal(2, (await GetTransfersAsync(fixture)).Transfers.Count);

        var audits = await fixture.Storage.ListAuditAsync(50, CancellationToken.None);
        Assert.Equal(2, audits.Count(entry => entry.EventType == "file_downloaded"));
    }

    [Fact]
    public async Task UploadsFileInChunksAndResumesFromTransferredOffset()
    {
        await using var fixture = await AgentApiFixture.CreateAsync();
        var registration = await AuthorizeFilesAsync(fixture);
        var root = await AddRootAsync(fixture);
        var subdirectory = Path.Combine(root.RootPath, "carpeta");
        Directory.CreateDirectory(subdirectory);
        var data = Encoding.UTF8.GetBytes("hola mundo");

        var created = await CreateUploadAsync(fixture, root.Root, "carpeta/archivo.txt", data);
        Assert.Equal("in_progress", created.Status);
        Assert.Equal("upload", created.Direction);
        Assert.Equal("archivo.txt", created.Name);
        Assert.Equal("carpeta/archivo.txt", created.Path);
        Assert.Equal(data.Length, created.TotalBytes);
        Assert.Equal(0, created.TransferredBytes);

        var firstChunk = await UploadChunkAsync(fixture, created.Id, data, 0, 5, data.Length);
        Assert.Equal("in_progress", firstChunk.Status);
        Assert.Equal(5, firstChunk.TransferredBytes);

        using var entriesResponse = await fixture.Client.GetAsync(EntriesUrl(root.Root, "carpeta"));
        var entries = await ReadAsync<AgentFileListingResponse>(entriesResponse, HttpStatusCode.OK);
        Assert.Empty(entries.Entries);

        using var conflictingChunkContent = CreateChunkContent(data, 0, 5, data.Length);
        using var conflictingChunkResponse = await fixture.Client.PutAsync(
            UploadUrl(created.Id),
            conflictingChunkContent);
        await AssertErrorAsync(conflictingChunkResponse, HttpStatusCode.Conflict, "upload_conflict");

        var secondChunk = await UploadChunkAsync(fixture, created.Id, data, 5, 5, data.Length);
        Assert.Equal("completed", secondChunk.Status);
        Assert.Equal(data.Length, secondChunk.TransferredBytes);
        Assert.NotNull(secondChunk.CompletedAtUtc);

        var completedFile = await File.ReadAllBytesAsync(Path.Combine(subdirectory, "archivo.txt"));
        Assert.Equal(data, completedFile);
        Assert.Empty(Directory.GetFiles(subdirectory, ".controlpc-*"));

        var transfers = await GetTransfersAsync(fixture);
        var transfer = Assert.Single(transfers.Transfers);
        Assert.Equal("upload", transfer.Direction);
        Assert.Equal("completed", transfer.Status);
        Assert.Equal(Sha256Hex(data), transfer.Sha256);

        var audits = await fixture.Storage.ListAuditAsync(50, CancellationToken.None);
        Assert.Contains(audits, entry => entry.EventType == "file_uploaded" && entry.DeviceId == registration.DeviceId);
    }

    [Fact]
    public async Task RejectsInvalidUploadsAndOnlyOverwritesWhenAllowed()
    {
        await using var fixture = await AgentApiFixture.CreateAsync();
        await AuthorizeFilesAsync(fixture);
        var root = await AddRootAsync(fixture);
        var targetPath = Path.Combine(root.RootPath, "destino.txt");
        await File.WriteAllTextAsync(targetPath, "original");
        var invalidHash = new AgentUploadCreateRequest(root.Root.Id, "destino.txt", 5, "abc", false);

        using var invalidResponse = await fixture.Client.PostAsJsonAsync(
            AgentDefaults.FileUploadsPath,
            invalidHash,
            AgentJson.Options);
        await AssertErrorAsync(invalidResponse, HttpStatusCode.BadRequest, "invalid_sha256");

        var data = Encoding.UTF8.GetBytes("nuevo");
        using var conflictResponse = await PostUploadAsync(fixture, root.Root, "destino.txt", data, overwrite: false);
        await AssertErrorAsync(conflictResponse, HttpStatusCode.Conflict, "file_conflict");

        var created = await CreateUploadAsync(fixture, root.Root, "destino.txt", data, overwrite: true);
        var completed = await UploadChunkAsync(fixture, created.Id, data, 0, data.Length, data.Length);

        Assert.Equal("completed", completed.Status);
        Assert.Equal("nuevo", await File.ReadAllTextAsync(targetPath));
    }

    [Fact]
    public async Task FailsUploadsWithMismatchedHashWithoutPublishingTarget()
    {
        await using var fixture = await AgentApiFixture.CreateAsync();
        await AuthorizeFilesAsync(fixture);
        var root = await AddRootAsync(fixture);
        var data = Encoding.UTF8.GetBytes("dato");
        var expectedHash = Sha256Hex(Encoding.UTF8.GetBytes("otro"));
        var request = new AgentUploadCreateRequest(root.Root.Id, "malo.bin", data.Length, expectedHash, false);
        using var createResponse = await fixture.Client.PostAsJsonAsync(
            AgentDefaults.FileUploadsPath,
            request,
            AgentJson.Options);
        var created = await ReadAsync<AgentFileTransfer>(createResponse, HttpStatusCode.Created);
        using var chunkContent = CreateChunkContent(data, 0, data.Length, data.Length);
        using var chunkResponse = await fixture.Client.PutAsync(UploadUrl(created.Id), chunkContent);

        await AssertErrorAsync(chunkResponse, HttpStatusCode.UnprocessableEntity, "hash_mismatch");
        Assert.False(File.Exists(Path.Combine(root.RootPath, "malo.bin")));
        Assert.Empty(Directory.GetFiles(root.RootPath, ".controlpc-*"));

        var transfers = await GetTransfersAsync(fixture);
        var failed = Assert.Single(transfers.Transfers);
        Assert.Equal("failed", failed.Status);
        Assert.Equal("hash_mismatch", failed.Error);
    }

    [Fact]
    public async Task CompletesEmptyFileUploadsImmediately()
    {
        await using var fixture = await AgentApiFixture.CreateAsync();
        await AuthorizeFilesAsync(fixture);
        var root = await AddRootAsync(fixture);
        var created = await CreateUploadAsync(fixture, root.Root, "vacio.txt", []);

        Assert.Equal("completed", created.Status);
        var targetPath = Path.Combine(root.RootPath, "vacio.txt");
        Assert.True(File.Exists(targetPath));
        Assert.Empty(await File.ReadAllBytesAsync(targetPath));
    }

    [Fact]
    public async Task CancellingUploadRemovesTheSession()
    {
        await using var fixture = await AgentApiFixture.CreateAsync();
        await AuthorizeFilesAsync(fixture);
        var root = await AddRootAsync(fixture);
        var data = Encoding.UTF8.GetBytes("cancelar");
        var created = await CreateUploadAsync(fixture, root.Root, "cancelar.txt", data);
        _ = await UploadChunkAsync(fixture, created.Id, data, 0, 3, data.Length);

        using var cancelResponse = await fixture.Client.DeleteAsync(UploadUrl(created.Id));
        Assert.Equal(HttpStatusCode.NoContent, cancelResponse.StatusCode);

        using var statusResponse = await fixture.Client.GetAsync(UploadUrl(created.Id));
        var cancelled = await ReadAsync<AgentFileTransfer>(statusResponse, HttpStatusCode.OK);
        Assert.Equal("cancelled", cancelled.Status);
        Assert.Empty(Directory.GetFiles(root.RootPath, ".controlpc-*"));

        using var chunkContent = CreateChunkContent(data, 3, 3, data.Length);
        using var chunkResponse = await fixture.Client.PutAsync(UploadUrl(created.Id), chunkContent);
        await AssertErrorAsync(chunkResponse, HttpStatusCode.Conflict, "upload_conflict");
    }

    [Fact]
    public async Task EnforcesConfiguredUploadAndChunkLimits()
    {
        var options = new FileTransferOptions
        {
            MaxUploadBytes = 4,
            MaxChunkBytes = 2,
        };
        await using var fixture = await AgentApiFixture.CreateAsync(options);
        await AuthorizeFilesAsync(fixture);
        var root = await AddRootAsync(fixture);
        var data = Encoding.UTF8.GetBytes("abcd");
        var oversizedRequest = new AgentUploadCreateRequest(
            root.Root.Id,
            "grande.bin",
            5,
            Sha256Hex(data),
            false);
        using var oversizedResponse = await fixture.Client.PostAsJsonAsync(
            AgentDefaults.FileUploadsPath,
            oversizedRequest,
            AgentJson.Options);
        await AssertErrorAsync(
            oversizedResponse,
            HttpStatusCode.RequestEntityTooLarge,
            "file_too_large");

        var created = await CreateUploadAsync(fixture, root.Root, "limitado.bin", data);
        using var tooLargeChunkContent = CreateChunkContent(data, 0, 3, data.Length);
        using var tooLargeChunkResponse = await fixture.Client.PutAsync(
            UploadUrl(created.Id),
            tooLargeChunkContent);
        await AssertErrorAsync(
            tooLargeChunkResponse,
            HttpStatusCode.BadRequest,
            "invalid_content_range");
        var unchanged = await GetUploadAsync(fixture, created.Id);
        Assert.Equal(0, unchanged.TransferredBytes);

        _ = await UploadChunkAsync(fixture, created.Id, data, 0, 2, data.Length);
        var completed = await UploadChunkAsync(fixture, created.Id, data, 2, 2, data.Length);
        Assert.Equal("completed", completed.Status);
    }

    [Fact]
    public async Task AcceptsChunksLargerThanTheGlobalRequestLimit()
    {
        await using var fixture = await AgentApiFixture.CreateAsync();
        await AuthorizeFilesAsync(fixture);
        var root = await AddRootAsync(fixture);
        var data = new byte[1_100_000];
        for (var index = 0; index < data.Length; index++)
        {
            data[index] = (byte)(index % 251);
        }

        var created = await CreateUploadAsync(fixture, root.Root, "grande.bin", data);
        var completed = await UploadChunkAsync(fixture, created.Id, data, 0, data.Length, data.Length);

        Assert.Equal("completed", completed.Status);
        Assert.Equal(data.Length, new FileInfo(Path.Combine(root.RootPath, "grande.bin")).Length);
    }

    [Fact]
    public async Task KeepsTransfersIsolatedPerDevice()
    {
        await using var fixture = await AgentApiFixture.CreateAsync();
        var first = await AuthorizeFilesAsync(fixture, "Primer dispositivo");
        var root = await AddRootAsync(fixture);
        var data = Encoding.UTF8.GetBytes("privado");
        var created = await CreateUploadAsync(fixture, root.Root, "privado.txt", data);

        _ = await AuthorizeFilesAsync(fixture, "Segundo dispositivo");
        using var foreignResponse = await fixture.Client.GetAsync(UploadUrl(created.Id));
        await AssertErrorAsync(foreignResponse, HttpStatusCode.NotFound, "upload_not_found");
        Assert.Empty((await GetTransfersAsync(fixture)).Transfers);

        SetToken(fixture, first.Token);
        var transfers = await GetTransfersAsync(fixture);
        var ownUpload = Assert.Single(transfers.Transfers);
        Assert.Equal(created.Id, ownUpload.Id);
    }

    [Fact]
    public async Task ClearsFinishedHistoryWhileKeepingActiveTransfersAndOtherDevices()
    {
        await using var fixture = await AgentApiFixture.CreateAsync();
        var first = await AuthorizeFilesAsync(fixture, "Primer dispositivo");
        var root = await AddRootAsync(fixture);
        await File.WriteAllTextAsync(Path.Combine(root.RootPath, "historial.txt"), "completa");

        using (var downloaded = await fixture.Client.GetAsync(ContentUrl(root.Root, "historial.txt")))
        {
            Assert.Equal(HttpStatusCode.OK, downloaded.StatusCode);
        }

        var active = await CreateUploadAsync(
            fixture,
            root.Root,
            "activo.txt",
            Encoding.UTF8.GetBytes("en curso"));

        var second = await AuthorizeFilesAsync(fixture, "Segundo dispositivo");
        using (var downloadedBySecond = await fixture.Client.GetAsync(ContentUrl(root.Root, "historial.txt")))
        {
            Assert.Equal(HttpStatusCode.OK, downloadedBySecond.StatusCode);
        }

        SetToken(fixture, first.Token);
        using (var clearResponse = await fixture.Client.DeleteAsync(AgentDefaults.FileTransfersPath))
        {
            Assert.Equal(HttpStatusCode.NoContent, clearResponse.StatusCode);
        }

        var ownTransfers = await GetTransfersAsync(fixture);
        var remaining = Assert.Single(ownTransfers.Transfers);
        Assert.Equal(active.Id, remaining.Id);
        Assert.Equal("in_progress", remaining.Status);

        SetToken(fixture, second.Token);
        var otherTransfers = await GetTransfersAsync(fixture);
        var other = Assert.Single(otherTransfers.Transfers);
        Assert.Equal("completed", other.Status);
        Assert.Equal("historial.txt", other.Name);
    }

    [Fact]
    public async Task DeletesFinishedTransferAndRejectsActiveOrForeignTransfers()
    {
        await using var fixture = await AgentApiFixture.CreateAsync();
        var first = await AuthorizeFilesAsync(fixture, "Primer dispositivo");
        var root = await AddRootAsync(fixture);
        await File.WriteAllTextAsync(Path.Combine(root.RootPath, "historial.txt"), "completa");

        using (var downloaded = await fixture.Client.GetAsync(ContentUrl(root.Root, "historial.txt")))
        {
            Assert.Equal(HttpStatusCode.OK, downloaded.StatusCode);
        }

        var active = await CreateUploadAsync(
            fixture,
            root.Root,
            "activo.txt",
            Encoding.UTF8.GetBytes("en curso"));
        var beforeDelete = await GetTransfersAsync(fixture);
        var finished = Assert.Single(beforeDelete.Transfers, transfer => transfer.Status == "completed");

        using (var deleteResponse = await fixture.Client.DeleteAsync(
                   $"{AgentDefaults.FileTransfersPath}/{finished.Id}"))
        {
            Assert.Equal(HttpStatusCode.NoContent, deleteResponse.StatusCode);
        }

        var afterDelete = await GetTransfersAsync(fixture);
        var remaining = Assert.Single(afterDelete.Transfers);
        Assert.Equal(active.Id, remaining.Id);

        using (var activeResponse = await fixture.Client.DeleteAsync(
                   $"{AgentDefaults.FileTransfersPath}/{active.Id}"))
        {
            await AssertErrorAsync(activeResponse, HttpStatusCode.Conflict, "file_transfer_in_progress");
        }

        _ = await AuthorizeFilesAsync(fixture, "Segundo dispositivo");
        using (var foreignResponse = await fixture.Client.DeleteAsync(
                   $"{AgentDefaults.FileTransfersPath}/{active.Id}"))
        {
            await AssertErrorAsync(foreignResponse, HttpStatusCode.NotFound, "file_transfer_not_found");
        }

        SetToken(fixture, first.Token);
        using (var missingResponse = await fixture.Client.DeleteAsync(
                   $"{AgentDefaults.FileTransfersPath}/no-existe"))
        {
            await AssertErrorAsync(missingResponse, HttpStatusCode.NotFound, "file_transfer_not_found");
        }
    }

    [Fact]
    public async Task DeletesEntriesThroughTheRecycleBinAndAuditsThem()
    {
        await using var fixture = await AgentApiFixture.CreateAsync();
        var registration = await AuthorizeFilesAsync(fixture);
        var root = await AddRootAsync(fixture);
        var filePath = Path.Combine(root.RootPath, "borrar.txt");
        var secondPath = Path.Combine(root.RootPath, "no-borrar.txt");
        await File.WriteAllTextAsync(filePath, "borrar");
        await File.WriteAllTextAsync(secondPath, "no borrar");

        using var deleteResponse = await fixture.Client.DeleteAsync(EntriesUrl(root.Root, "borrar.txt"));
        Assert.Equal(HttpStatusCode.NoContent, deleteResponse.StatusCode);
        Assert.Equal([filePath], fixture.RecycleBin.DeletedPaths);

        var audits = await fixture.Storage.ListAuditAsync(20, CancellationToken.None);
        var audit = Assert.Single(audits, entry => entry.EventType == "file_deleted");
        Assert.Equal(registration.DeviceId, audit.DeviceId);

        fixture.RecycleBin.Succeeds = false;
        using var failedDeleteResponse = await fixture.Client.DeleteAsync(EntriesUrl(root.Root, "no-borrar.txt"));
        await AssertErrorAsync(failedDeleteResponse, HttpStatusCode.ServiceUnavailable, "file_delete_failed");
    }

    private static async Task<DeviceRegistration> AuthorizeAsync(
        AgentApiFixture fixture,
        DevicePermissions permissions,
        string name)
    {
        var registration = await fixture.Devices.CreateDeviceAsync(name, permissions, CancellationToken.None);
        SetToken(fixture, registration.Token);
        return registration;
    }

    private static async Task<DeviceRegistration> AuthorizeFilesAsync(
        AgentApiFixture fixture,
        string name = "Dispositivo de archivos")
    {
        return await AuthorizeAsync(fixture, DevicePermissions.Files, name);
    }

    private static void SetToken(AgentApiFixture fixture, string token)
    {
        fixture.Client.DefaultRequestHeaders.Authorization = new AuthenticationHeaderValue("Bearer", token);
    }

    private static async Task<(AuthorizedRoot Root, string RootPath)> AddRootAsync(AgentApiFixture fixture)
    {
        var rootPath = Path.Combine(fixture.WorkingDirectory, "raiz");
        Directory.CreateDirectory(rootPath);
        var root = await fixture.Files.Roots.AddAsync(rootPath, CancellationToken.None);
        return (root, rootPath);
    }

    private static async Task<AgentFileTransfer> CreateUploadAsync(
        AgentApiFixture fixture,
        AuthorizedRoot root,
        string path,
        byte[] data,
        bool overwrite = false)
    {
        using var response = await PostUploadAsync(fixture, root, path, data, overwrite);
        return await ReadAsync<AgentFileTransfer>(response, HttpStatusCode.Created);
    }

    private static Task<HttpResponseMessage> PostUploadAsync(
        AgentApiFixture fixture,
        AuthorizedRoot root,
        string path,
        byte[] data,
        bool overwrite)
    {
        var request = new AgentUploadCreateRequest(root.Id, path, data.Length, Sha256Hex(data), overwrite);
        return fixture.Client.PostAsJsonAsync(AgentDefaults.FileUploadsPath, request, AgentJson.Options);
    }

    private static async Task<AgentFileTransfer> UploadChunkAsync(
        AgentApiFixture fixture,
        string uploadId,
        byte[] data,
        int offset,
        int count,
        long totalLength)
    {
        using var content = CreateChunkContent(data, offset, count, totalLength);
        using var response = await fixture.Client.PutAsync(UploadUrl(uploadId), content);
        return await ReadAsync<AgentFileTransfer>(response, HttpStatusCode.OK);
    }

    private static ByteArrayContent CreateChunkContent(
        byte[] data,
        int offset,
        int count,
        long totalLength)
    {
        var content = new ByteArrayContent(data, offset, count);
        content.Headers.ContentRange = new ContentRangeHeaderValue(offset, offset + count - 1, totalLength);
        return content;
    }

    private static async Task<AgentFileTransfer> GetUploadAsync(AgentApiFixture fixture, string uploadId)
    {
        using var response = await fixture.Client.GetAsync(UploadUrl(uploadId));
        return await ReadAsync<AgentFileTransfer>(response, HttpStatusCode.OK);
    }

    private static async Task<AgentFileTransfersResponse> GetTransfersAsync(AgentApiFixture fixture)
    {
        using var response = await fixture.Client.GetAsync(AgentDefaults.FileTransfersPath);
        return await ReadAsync<AgentFileTransfersResponse>(response, HttpStatusCode.OK);
    }

    private static async Task<T> ReadAsync<T>(HttpResponseMessage response, HttpStatusCode statusCode)
    {
        Assert.Equal(statusCode, response.StatusCode);
        return Assert.IsType<T>(await response.Content.ReadFromJsonAsync<T>(AgentJson.Options));
    }

    private static async Task<AgentApiError> AssertErrorAsync(
        HttpResponseMessage response,
        HttpStatusCode statusCode,
        string errorCode)
    {
        var error = await ReadAsync<AgentApiError>(response, statusCode);
        Assert.Equal(errorCode, error.Error);
        Assert.False(string.IsNullOrWhiteSpace(error.Message));
        return error;
    }

    private static string EntriesUrl(AuthorizedRoot root, string? path = null)
    {
        return $"{AgentDefaults.FileRootsPath}/{root.Id}/entries{PathQuery(path)}";
    }

    private static string MetadataUrl(AuthorizedRoot root, string? path = null)
    {
        return $"{AgentDefaults.FileRootsPath}/{root.Id}/metadata{PathQuery(path)}";
    }

    private static string ContentUrl(AuthorizedRoot root, string path)
    {
        return $"{AgentDefaults.FileRootsPath}/{root.Id}/content{PathQuery(path)}";
    }

    private static string PathQuery(string? path)
    {
        return path is null ? string.Empty : $"?path={Uri.EscapeDataString(path)}";
    }

    private static string UploadUrl(string uploadId)
    {
        return $"{AgentDefaults.FileUploadsPath}/{uploadId}";
    }

    private static string Sha256Hex(byte[] data)
    {
        return Convert.ToHexStringLower(SHA256.HashData(data));
    }
}
