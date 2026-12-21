using System.IO;
using System.Net;
using System.Net.Http.Headers;
using System.Net.Http.Json;
using ControlPc.DesktopAgent.Api;
using ControlPc.DesktopAgent.Cleanup;
using ControlPc.DesktopAgent.Devices;

namespace ControlPc.DesktopAgent.Tests;

public sealed class CleanupApiTests
{
    private static readonly string[] DownloadsSelection = ["downloads"];

    [Fact]
    public async Task RequiresCleanupPermission()
    {
        await using var fixture = await AgentApiFixture.CreateAsync();
        fixture.Client.DefaultRequestHeaders.Authorization = null;
        using var anonymous = await fixture.Client.GetAsync(AgentDefaults.CleanupPreviewPath);
        await AssertErrorAsync(anonymous, HttpStatusCode.Unauthorized, "unauthorized");

        var monitor = await fixture.Devices.CreateDeviceAsync(
            "Solo monitor",
            DevicePermissions.Monitor,
            CancellationToken.None);
        SetToken(fixture, monitor.Token);
        using var forbidden = await fixture.Client.GetAsync(AgentDefaults.CleanupPreviewPath);
        await AssertErrorAsync(forbidden, HttpStatusCode.Forbidden, "forbidden");

        await AuthorizeCleanupAsync(fixture);
        using var allowed = await fixture.Client.GetAsync(AgentDefaults.CleanupPreviewPath);
        Assert.Equal(HttpStatusCode.OK, allowed.StatusCode);
    }

    [Fact]
    public async Task PreviewThenExecuteRemovesFilesAndAuditsTheDevice()
    {
        await using var fixture = await AgentApiFixture.CreateAsync();
        var registration = await AuthorizeCleanupAsync(fixture);
        var downloadFile = Path.Combine(fixture.CleanupPaths.DownloadsPath, "descarga.txt");
        File.WriteAllBytes(downloadFile, new byte[12]);
        fixture.CleanupRecycleBin.Stats = new RecycleBinStats(2, 200);
        fixture.CleanupWindowsTemp.PreviewResult = new WindowsTempPreview(true, 3, 300, null);

        var preview = await GetPreviewAsync(fixture);

        Assert.Equal(4, preview.Categories.Count);
        Assert.Equal(
            ["recycle_bin", "downloads", "user_temp", "windows_temp"],
            preview.Categories.Select(category => category.Id).ToArray());
        Assert.Equal("Papelera de reciclaje", preview.Categories[0].Name);
        Assert.Equal(2, preview.Categories[0].Files);
        Assert.Equal(1, preview.Categories[1].Files);
        Assert.Equal(12, preview.Categories[1].Bytes);
        Assert.Equal(3, preview.Categories[3].Files);

        using var response = await fixture.Client.PostAsJsonAsync(
            AgentDefaults.CleanupExecutePath,
            new
            {
                confirmationToken = preview.ConfirmationToken,
                categories = DownloadsSelection,
            });
        var result = await ReadAsync<AgentCleanupExecuteResponse>(response, HttpStatusCode.OK);
        var downloads = Assert.Single(result.Categories);

        Assert.Equal("downloads", downloads.Id);
        Assert.True(downloads.Success);
        Assert.Equal(1, downloads.DeletedFiles);
        Assert.Equal(12, downloads.DeletedBytes);
        Assert.False(File.Exists(downloadFile));
        Assert.Equal(0, fixture.CleanupWindowsTemp.CleanCalls);

        var audits = await fixture.Storage.ListAuditAsync(20, CancellationToken.None);
        var audit = Assert.Single(audits, entry => entry.EventType == "cleanup_completed");
        Assert.Equal(registration.DeviceId, audit.DeviceId);
        Assert.Contains("downloads:ok:1:12:0:0", audit.Detail);
        Assert.DoesNotContain(fixture.CleanupPaths.DownloadsPath, audit.Detail);

        using var reused = await fixture.Client.PostAsJsonAsync(
            AgentDefaults.CleanupExecutePath,
            new
            {
                confirmationToken = preview.ConfirmationToken,
                categories = DownloadsSelection,
            });
        await AssertErrorAsync(reused, HttpStatusCode.Conflict, CleanupErrorCodes.ConfirmationInvalid);
    }

    [Fact]
    public async Task ConfirmationExpiresAndCannotBeUsedByAnotherDevice()
    {
        await using var fixture = await AgentApiFixture.CreateAsync();
        var firstDevice = await AuthorizeCleanupAsync(fixture, "Primer dispositivo");
        var first = await GetPreviewAsync(fixture);
        fixture.Time.Advance(TimeSpan.FromMinutes(6));
        using var expired = await ExecuteAsync(fixture, first.ConfirmationToken, ["downloads"]);
        await AssertErrorAsync(expired, HttpStatusCode.Conflict, CleanupErrorCodes.ConfirmationInvalid);

        var fresh = await GetPreviewAsync(fixture);
        await AuthorizeCleanupAsync(fixture, "Segundo dispositivo");
        using var foreign = await ExecuteAsync(fixture, fresh.ConfirmationToken, ["downloads"]);
        await AssertErrorAsync(foreign, HttpStatusCode.Conflict, CleanupErrorCodes.ConfirmationInvalid);

        SetToken(fixture, firstDevice.Token);
        using var valid = await ExecuteAsync(fixture, fresh.ConfirmationToken, ["downloads"]);
        Assert.Equal(HttpStatusCode.OK, valid.StatusCode);
    }

    [Fact]
    public async Task RejectsInvalidRequestsAndUnavailableCategories()
    {
        await using var fixture = await AgentApiFixture.CreateAsync();
        await AuthorizeCleanupAsync(fixture);
        fixture.CleanupWindowsTemp.PreviewResult = new WindowsTempPreview(
            false,
            0,
            0,
            "El ayudante de limpieza no está disponible.");
        var preview = await GetPreviewAsync(fixture);

        using var unknown = await ExecuteAsync(fixture, preview.ConfirmationToken, ["no_existe"]);
        await AssertErrorAsync(unknown, HttpStatusCode.BadRequest, CleanupErrorCodes.InvalidCategory);

        using var unavailable = await ExecuteAsync(fixture, preview.ConfirmationToken, ["windows_temp"]);
        await AssertErrorAsync(unavailable, HttpStatusCode.Conflict, CleanupErrorCodes.CategoryUnavailable);

        using var empty = await ExecuteAsync(fixture, preview.ConfirmationToken, []);
        await AssertErrorAsync(empty, HttpStatusCode.BadRequest, CleanupErrorCodes.InvalidRequest);

        using var missingToken = await ExecuteAsync(fixture, null, ["downloads"]);
        await AssertErrorAsync(missingToken, HttpStatusCode.Conflict, CleanupErrorCodes.ConfirmationInvalid);

        using var valid = await ExecuteAsync(fixture, preview.ConfirmationToken, ["downloads"]);
        Assert.Equal(HttpStatusCode.OK, valid.StatusCode);
        Assert.Equal(0, fixture.CleanupWindowsTemp.CleanCalls);
    }

    private static async Task<DeviceRegistration> AuthorizeCleanupAsync(
        AgentApiFixture fixture,
        string name = "Dispositivo de limpieza")
    {
        var registration = await fixture.Devices.CreateDeviceAsync(
            name,
            DevicePermissions.Cleanup,
            CancellationToken.None);
        SetToken(fixture, registration.Token);
        return registration;
    }

    private static void SetToken(AgentApiFixture fixture, string token)
    {
        fixture.Client.DefaultRequestHeaders.Authorization = new AuthenticationHeaderValue("Bearer", token);
    }

    private static async Task<AgentCleanupPreviewResponse> GetPreviewAsync(AgentApiFixture fixture)
    {
        using var response = await fixture.Client.GetAsync(AgentDefaults.CleanupPreviewPath);
        return await ReadAsync<AgentCleanupPreviewResponse>(response, HttpStatusCode.OK);
    }

    private static Task<HttpResponseMessage> ExecuteAsync(
        AgentApiFixture fixture,
        string? token,
        string[] categories)
    {
        return fixture.Client.PostAsJsonAsync(
            AgentDefaults.CleanupExecutePath,
            new
            {
                confirmationToken = token,
                categories,
            });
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
}
