using System.IO;
using ControlPc.DesktopAgent.Cleanup;
using ControlPc.DesktopAgent.Storage;

namespace ControlPc.DesktopAgent.Tests;

public sealed class CleanupServiceTests
{
    [Fact]
    public async Task PreviewReportsCategoriesWithoutDeletingAnything()
    {
        using var context = await CleanupTestContext.CreateAsync();
        var firstDownload = Path.Combine(context.Paths.DownloadsPath, "primero.txt");
        var secondDownload = Path.Combine(context.Paths.DownloadsPath, "subcarpeta", "segundo.txt");
        var userTempFile = Path.Combine(context.Paths.UserTempPath, "temporal.tmp");
        Directory.CreateDirectory(Path.GetDirectoryName(secondDownload)!);
        WriteBytes(firstDownload, 3);
        WriteBytes(secondDownload, 4);
        WriteBytes(userTempFile, 5);
        context.RecycleBin.Stats = new RecycleBinStats(2, 200);
        context.WindowsTemp.PreviewResult = new WindowsTempPreview(true, 4, 400, null);

        var preview = await context.Service.PreviewAsync("device-a", CancellationToken.None);

        Assert.NotEmpty(preview.ConfirmationToken);
        Assert.True(preview.ExpiresAtUtc > context.Time.GetUtcNow());
        Assert.Equal(
            [
                CleanupCategory.RecycleBin,
                CleanupCategory.Downloads,
                CleanupCategory.UserTemp,
                CleanupCategory.WindowsTemp,
            ],
            preview.Categories.Select(category => category.Category).ToArray());
        var recycleBin = Find(preview, CleanupCategory.RecycleBin);
        var downloads = Find(preview, CleanupCategory.Downloads);
        var userTemp = Find(preview, CleanupCategory.UserTemp);
        var windowsTemp = Find(preview, CleanupCategory.WindowsTemp);
        Assert.Equal(new RecycleBinStats(2, 200), new RecycleBinStats(recycleBin.Files, recycleBin.Bytes));
        Assert.Equal(2, downloads.Files);
        Assert.Equal(7, downloads.Bytes);
        Assert.True(downloads.Available);
        Assert.Equal(1, userTemp.Files);
        Assert.Equal(5, userTemp.Bytes);
        Assert.Equal(4, windowsTemp.Files);
        Assert.Equal(400, windowsTemp.Bytes);
        Assert.True(File.Exists(firstDownload));
        Assert.True(File.Exists(secondDownload));
        Assert.True(File.Exists(userTempFile));
    }

    [Fact]
    public async Task ExecuteCleansSelectedCategoriesAndRecordsAudit()
    {
        using var context = await CleanupTestContext.CreateAsync();
        var downloadFile = Path.Combine(context.Paths.DownloadsPath, "descarga.txt");
        var tempFile = Path.Combine(context.Paths.UserTempPath, "temporal.tmp");
        WriteBytes(downloadFile, 6);
        WriteBytes(tempFile, 7);
        var preview = await context.Service.PreviewAsync("device-a", CancellationToken.None);

        var result = await context.Service.ExecuteAsync(
            "device-a",
            new CleanupExecutionRequest(
                preview.ConfirmationToken,
                [CleanupCategory.Downloads, CleanupCategory.UserTemp]),
            CancellationToken.None);

        Assert.Equal(2, result.Categories.Count);
        Assert.All(result.Categories, category => Assert.True(category.Success));
        var downloads = result.Categories.Single(category => category.Category == CleanupCategory.Downloads);
        var userTemp = result.Categories.Single(category => category.Category == CleanupCategory.UserTemp);
        Assert.Equal(1, downloads.DeletedFiles);
        Assert.Equal(6, downloads.DeletedBytes);
        Assert.Equal(1, userTemp.DeletedFiles);
        Assert.Equal(7, userTemp.DeletedBytes);
        Assert.False(File.Exists(downloadFile));
        Assert.False(File.Exists(tempFile));
        Assert.True(Directory.Exists(context.Paths.DownloadsPath));
        Assert.True(Directory.Exists(context.Paths.UserTempPath));
        Assert.Equal(0, context.RecycleBin.EmptyCalls);
        Assert.Equal(0, context.WindowsTemp.CleanCalls);

        var audits = await context.Storage.ListAuditAsync(10, CancellationToken.None);
        var audit = Assert.Single(audits, entry => entry.EventType == "cleanup_completed");
        Assert.Equal("device-a", audit.DeviceId);
        Assert.Contains("downloads:ok:1:6:0:0", audit.Detail);
        Assert.Contains("user_temp:ok:1:7:0:0", audit.Detail);
        Assert.DoesNotContain(context.Paths.DownloadsPath, audit.Detail);

        var exception = await Assert.ThrowsAsync<CleanupOperationException>(
            () => context.Service.ExecuteAsync(
                "device-a",
                new CleanupExecutionRequest(preview.ConfirmationToken, [CleanupCategory.Downloads]),
                CancellationToken.None));
        Assert.Equal(CleanupErrorCodes.ConfirmationInvalid, exception.ErrorCode);
    }

    [Fact]
    public async Task PreviewTokenExpiresAndIsBoundToTheDevice()
    {
        using var context = await CleanupTestContext.CreateAsync();
        var expiredPreview = await context.Service.PreviewAsync("device-a", CancellationToken.None);
        context.Time.Advance(TimeSpan.FromMinutes(6));

        var expired = await Assert.ThrowsAsync<CleanupOperationException>(
            () => context.Service.ExecuteAsync(
                "device-a",
                new CleanupExecutionRequest(
                    expiredPreview.ConfirmationToken,
                    [CleanupCategory.Downloads]),
                CancellationToken.None));
        Assert.Equal(CleanupErrorCodes.ConfirmationInvalid, expired.ErrorCode);

        var boundPreview = await context.Service.PreviewAsync("device-a", CancellationToken.None);
        var foreign = await Assert.ThrowsAsync<CleanupOperationException>(
            () => context.Service.ExecuteAsync(
                "device-b",
                new CleanupExecutionRequest(
                    boundPreview.ConfirmationToken,
                    [CleanupCategory.Downloads]),
                CancellationToken.None));
        Assert.Equal(CleanupErrorCodes.ConfirmationInvalid, foreign.ErrorCode);

        var valid = await context.Service.ExecuteAsync(
            "device-a",
            new CleanupExecutionRequest(
                boundPreview.ConfirmationToken,
                [CleanupCategory.Downloads]),
            CancellationToken.None);
        Assert.True(Assert.Single(valid.Categories).Success);
    }

    [Fact]
    public async Task RejectsEmptyDuplicatedUnknownOrUnavailableSelections()
    {
        using var context = await CleanupTestContext.CreateAsync();
        context.WindowsTemp.PreviewResult = new WindowsTempPreview(
            false,
            0,
            0,
            "El ayudante de limpieza no está disponible.");
        var preview = await context.Service.PreviewAsync("device-a", CancellationToken.None);

        var empty = await Assert.ThrowsAsync<CleanupOperationException>(
            () => context.Service.ExecuteAsync(
                "device-a",
                new CleanupExecutionRequest(preview.ConfirmationToken, []),
                CancellationToken.None));
        Assert.Equal(CleanupErrorCodes.InvalidRequest, empty.ErrorCode);

        var duplicated = await Assert.ThrowsAsync<CleanupOperationException>(
            () => context.Service.ExecuteAsync(
                "device-a",
                new CleanupExecutionRequest(
                    preview.ConfirmationToken,
                    [CleanupCategory.Downloads, CleanupCategory.Downloads]),
                CancellationToken.None));
        Assert.Equal(CleanupErrorCodes.InvalidRequest, duplicated.ErrorCode);

        var unavailable = await Assert.ThrowsAsync<CleanupOperationException>(
            () => context.Service.ExecuteAsync(
                "device-a",
                new CleanupExecutionRequest(
                    preview.ConfirmationToken,
                    [CleanupCategory.WindowsTemp]),
                CancellationToken.None));
        Assert.Equal(CleanupErrorCodes.CategoryUnavailable, unavailable.ErrorCode);

        var unknown = await Assert.ThrowsAsync<CleanupOperationException>(
            () => context.Service.ExecuteAsync(
                "device-a",
                new CleanupExecutionRequest(
                    preview.ConfirmationToken,
                    [(CleanupCategory)99]),
                CancellationToken.None));
        Assert.Equal(CleanupErrorCodes.InvalidCategory, unknown.ErrorCode);

        var valid = await context.Service.ExecuteAsync(
            "device-a",
            new CleanupExecutionRequest(
                preview.ConfirmationToken,
                [CleanupCategory.Downloads]),
            CancellationToken.None);
        Assert.True(Assert.Single(valid.Categories).Success);
        Assert.Equal(0, context.WindowsTemp.CleanCalls);
    }

    [Fact]
    public async Task CategoryFailuresDoNotStopOtherSelectedCategories()
    {
        using var context = await CleanupTestContext.CreateAsync();
        var downloadFile = Path.Combine(context.Paths.DownloadsPath, "descarga.txt");
        WriteBytes(downloadFile, 3);
        context.RecycleBin.EmptyOutcome = new RecycleBinEmptyOutcome(
            false,
            0,
            0,
            2,
            20,
            "No se pudo vaciar la papelera de reciclaje.");
        context.WindowsTemp.CleanOutcome = new WindowsTempCleanupOutcome(
            false,
            true,
            0,
            0,
            1,
            10,
            "No se pudieron borrar todos los temporales.");
        var preview = await context.Service.PreviewAsync("device-a", CancellationToken.None);

        var result = await context.Service.ExecuteAsync(
            "device-a",
            new CleanupExecutionRequest(
                preview.ConfirmationToken,
                [
                    CleanupCategory.RecycleBin,
                    CleanupCategory.Downloads,
                    CleanupCategory.WindowsTemp,
                ]),
            CancellationToken.None);

        var recycleBin = result.Categories.Single(category => category.Category == CleanupCategory.RecycleBin);
        var downloads = result.Categories.Single(category => category.Category == CleanupCategory.Downloads);
        var windowsTemp = result.Categories.Single(category => category.Category == CleanupCategory.WindowsTemp);
        Assert.False(recycleBin.Success);
        Assert.Equal("No se pudo vaciar la papelera de reciclaje.", recycleBin.Message);
        Assert.True(downloads.Success);
        Assert.False(File.Exists(downloadFile));
        Assert.False(windowsTemp.Success);
        Assert.Equal(1, windowsTemp.SkippedFiles);
        Assert.Equal("No se pudieron borrar todos los temporales.", windowsTemp.Message);
        var audits = await context.Storage.ListAuditAsync(10, CancellationToken.None);
        var audit = Assert.Single(audits, entry => entry.EventType == "cleanup_completed");
        Assert.Contains("recycle_bin:failed", audit.Detail);
        Assert.Contains("downloads:ok", audit.Detail);
        Assert.Contains("windows_temp:failed", audit.Detail);
    }

    [Fact]
    public async Task LockedFilesAreReportedAsSkippedAndKeepTheFolderAvailable()
    {
        using var context = await CleanupTestContext.CreateAsync();
        var lockedPath = Path.Combine(context.Paths.DownloadsPath, "bloqueado.txt");
        var freePath = Path.Combine(context.Paths.DownloadsPath, "libre.txt");
        WriteBytes(lockedPath, 4);
        WriteBytes(freePath, 5);
        var preview = await context.Service.PreviewAsync(null, CancellationToken.None);

        using (new FileStream(lockedPath, FileMode.Open, FileAccess.Read, FileShare.None))
        {
            var result = await context.Service.ExecuteAsync(
                null,
                new CleanupExecutionRequest(
                    preview.ConfirmationToken,
                    [CleanupCategory.Downloads]),
                CancellationToken.None);
            var downloads = Assert.Single(result.Categories);

            Assert.True(downloads.Success);
            Assert.Equal(1, downloads.DeletedFiles);
            Assert.Equal(1, downloads.SkippedFiles);
            Assert.Equal(5, downloads.DeletedBytes);
            Assert.Equal(4, downloads.SkippedBytes);
        }

        Assert.True(File.Exists(lockedPath));
        Assert.False(File.Exists(freePath));

        var nextPreview = await context.Service.PreviewAsync(null, CancellationToken.None);
        var next = Find(nextPreview, CleanupCategory.Downloads);
        Assert.True(next.Available);
        Assert.Equal(1, next.Files);
    }

    [Fact]
    public async Task MissingFoldersAndHelperAvailabilityAreReportedInPreview()
    {
        using var context = await CleanupTestContext.CreateAsync();
        Directory.Delete(context.Paths.DownloadsPath, recursive: true);
        context.WindowsTemp.PreviewResult = new WindowsTempPreview(
            false,
            0,
            0,
            "El ayudante de limpieza no está disponible.");

        var preview = await context.Service.PreviewAsync(null, CancellationToken.None);

        var downloads = Find(preview, CleanupCategory.Downloads);
        var windowsTemp = Find(preview, CleanupCategory.WindowsTemp);
        Assert.False(downloads.Available);
        Assert.False(string.IsNullOrWhiteSpace(downloads.UnavailableReason));
        Assert.False(windowsTemp.Available);
        Assert.Equal("El ayudante de limpieza no está disponible.", windowsTemp.UnavailableReason);
        var recycleBin = Find(preview, CleanupCategory.RecycleBin);
        Assert.True(recycleBin.Available);
    }

    private static CleanupCategoryPreview Find(CleanupPreview preview, CleanupCategory category)
    {
        return preview.Categories.Single(entry => entry.Category == category);
    }

    private static void WriteBytes(string path, int bytes)
    {
        File.WriteAllBytes(path, new byte[bytes]);
    }

    private sealed class CleanupTestContext : IDisposable
    {
        private readonly TemporaryDirectory _directory;

        private CleanupTestContext(
            TemporaryDirectory directory,
            AgentStorage storage,
            FakeTimeProvider time,
            CleanupPaths paths,
            FakeRecycleBinMaintenance recycleBin,
            FakeWindowsTempCleanup windowsTemp,
            CleanupService service)
        {
            _directory = directory;
            Storage = storage;
            Time = time;
            Paths = paths;
            RecycleBin = recycleBin;
            WindowsTemp = windowsTemp;
            Service = service;
        }

        public AgentStorage Storage { get; }

        public FakeTimeProvider Time { get; }

        public CleanupPaths Paths { get; }

        public FakeRecycleBinMaintenance RecycleBin { get; }

        public FakeWindowsTempCleanup WindowsTemp { get; }

        public CleanupService Service { get; }

        public static async Task<CleanupTestContext> CreateAsync()
        {
            var directory = new TemporaryDirectory();
            var storage = new AgentStorage(Path.Combine(directory.Path, "agent.db"));
            await storage.InitializeAsync(CancellationToken.None);
            var time = new FakeTimeProvider(new DateTimeOffset(2026, 12, 21, 12, 0, 0, TimeSpan.Zero));
            var downloads = Path.Combine(directory.Path, "Downloads");
            var userTemp = Path.Combine(directory.Path, "UserTemp");
            Directory.CreateDirectory(downloads);
            Directory.CreateDirectory(userTemp);
            var paths = new CleanupPaths(downloads, userTemp);
            var recycleBin = new FakeRecycleBinMaintenance();
            var windowsTemp = new FakeWindowsTempCleanup();
            var service = new CleanupService(storage, time, paths, recycleBin, windowsTemp);
            return new CleanupTestContext(directory, storage, time, paths, recycleBin, windowsTemp, service);
        }

        public void Dispose()
        {
            _directory.Dispose();
        }
    }
}
