using System.Diagnostics;
using System.Text.Json;
using ControlPc.DesktopAgent.Cleanup;
using ControlPc.DesktopAgent.Devices;
using Microsoft.AspNetCore.Builder;
using Microsoft.AspNetCore.Http;

namespace ControlPc.DesktopAgent.Api;

internal static class CleanupApi
{
    public static void Map(WebApplication application, CleanupService cleanup)
    {
        ArgumentNullException.ThrowIfNull(application);
        ArgumentNullException.ThrowIfNull(cleanup);

        application.MapGet(
            AgentDefaults.CleanupPreviewPath,
            (HttpContext context) => PreviewAsync(context, cleanup));
        application.MapPost(
            AgentDefaults.CleanupExecutePath,
            (HttpContext context) => ExecuteAsync(context, cleanup));
    }

    private static async Task PreviewAsync(HttpContext context, CleanupService cleanup)
    {
        var device = await AuthorizeAsync(context).ConfigureAwait(false);

        if (device is null)
        {
            return;
        }

        await RunAsync(
                context,
                async () =>
                {
                    var preview = await cleanup
                        .PreviewAsync(device.Id, context.RequestAborted)
                        .ConfigureAwait(false);
                    var response = new AgentCleanupPreviewResponse(
                        preview.ConfirmationToken,
                        preview.ExpiresAtUtc,
                        preview.Categories.Select(ToPreview).ToArray());
                    await Results.Json(response, AgentJson.Options).ExecuteAsync(context).ConfigureAwait(false);
                })
            .ConfigureAwait(false);
    }

    private static async Task ExecuteAsync(HttpContext context, CleanupService cleanup)
    {
        var device = await AuthorizeAsync(context).ConfigureAwait(false);

        if (device is null)
        {
            return;
        }

        await RunAsync(
                context,
                async () =>
                {
                    var request = await ReadJsonAsync<AgentCleanupExecuteRequest>(context).ConfigureAwait(false);

                    if (request is null)
                    {
                        throw CleanupErrors.InvalidRequest("El cuerpo de la petición no es un JSON válido.");
                    }

                    if (request.Categories is null)
                    {
                        throw CleanupErrors.InvalidRequest("Indica las categorías que quieres limpiar.");
                    }

                    var categories = new List<CleanupCategory>(request.Categories.Count);

                    foreach (var id in request.Categories)
                    {
                        if (!CleanupCategories.TryParse(id, out var category))
                        {
                            throw CleanupErrors.InvalidCategory($"La categoría «{id}» no existe.");
                        }

                        categories.Add(category);
                    }

                    var result = await cleanup
                        .ExecuteAsync(
                            device.Id,
                            new CleanupExecutionRequest(request.ConfirmationToken, categories),
                            context.RequestAborted)
                        .ConfigureAwait(false);
                    var response = new AgentCleanupExecuteResponse(
                        result.CompletedAtUtc,
                        result.Categories.Select(ToResult).ToArray());
                    await Results.Json(response, AgentJson.Options).ExecuteAsync(context).ConfigureAwait(false);
                })
            .ConfigureAwait(false);
    }

    private static AgentCleanupCategoryPreview ToPreview(CleanupCategoryPreview preview)
    {
        return new AgentCleanupCategoryPreview(
            CleanupCategories.Id(preview.Category),
            CleanupCategories.Name(preview.Category),
            preview.Available,
            preview.Files,
            preview.Bytes,
            preview.UnavailableReason);
    }

    private static AgentCleanupCategoryCleanup ToResult(CleanupCategoryResult result)
    {
        return new AgentCleanupCategoryCleanup(
            CleanupCategories.Id(result.Category),
            CleanupCategories.Name(result.Category),
            result.Success,
            result.DeletedFiles,
            result.DeletedBytes,
            result.SkippedFiles,
            result.SkippedBytes,
            result.Message);
    }

    private static async Task<AuthenticatedDevice?> AuthorizeAsync(HttpContext context)
    {
        if (!AgentApiResponses.TryGetAuthenticatedDevice(context, out var device))
        {
            await AgentApiResponses.WriteUnauthorizedAsync(context).ConfigureAwait(false);
            return null;
        }

        if (!device.HasPermission(DevicePermissions.Cleanup))
        {
            await AgentApiResponses.Forbidden().ExecuteAsync(context).ConfigureAwait(false);
            return null;
        }

        return device;
    }

    private static async Task RunAsync(HttpContext context, Func<Task> action)
    {
        try
        {
            await action().ConfigureAwait(false);
        }
        catch (CleanupOperationException exception)
        {
            if (!context.Response.HasStarted)
            {
                await AgentApiResponses
                    .Error(exception.StatusCode, exception.ErrorCode, exception.Message)
                    .ExecuteAsync(context)
                    .ConfigureAwait(false);
            }
        }
        catch (OperationCanceledException) when (context.RequestAborted.IsCancellationRequested)
        {
            throw;
        }
        catch (Exception exception)
        {
            Trace.TraceError("Error en la API de limpieza: {0}", exception.GetType().Name);

            if (!context.Response.HasStarted)
            {
                var failure = CleanupErrors.CleanupFailed();
                await AgentApiResponses
                    .Error(failure.StatusCode, failure.ErrorCode, failure.Message)
                    .ExecuteAsync(context)
                    .ConfigureAwait(false);
            }
            else
            {
                context.Abort();
            }
        }
    }

    private static async Task<T?> ReadJsonAsync<T>(HttpContext context)
        where T : class
    {
        try
        {
            return await context.Request
                .ReadFromJsonAsync<T>(AgentJson.Options, context.RequestAborted)
                .ConfigureAwait(false);
        }
        catch (Exception exception) when (exception is JsonException or NotSupportedException or InvalidOperationException)
        {
            return null;
        }
    }
}
