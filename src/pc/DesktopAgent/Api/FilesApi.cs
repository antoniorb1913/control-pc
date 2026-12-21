using System.Buffers;
using System.Diagnostics;
using System.Diagnostics.CodeAnalysis;
using System.Globalization;
using System.IO;
using System.Text.Json;
using ControlPc.DesktopAgent.Devices;
using ControlPc.DesktopAgent.Files;
using Microsoft.AspNetCore.Builder;
using Microsoft.AspNetCore.Http;
using Microsoft.AspNetCore.Http.Features;

namespace ControlPc.DesktopAgent.Api;

internal static class FilesApi
{
    public static void Map(WebApplication application, FileServices files)
    {
        ArgumentNullException.ThrowIfNull(application);
        ArgumentNullException.ThrowIfNull(files);

        application.MapGet(AgentDefaults.FileRootsPath, (HttpContext context) => ListRootsAsync(context, files));
        application.MapGet(AgentDefaults.FileRootEntriesPath, (HttpContext context) => ListEntriesAsync(context, files));
        application.MapGet(AgentDefaults.FileRootMetadataPath, (HttpContext context) => GetMetadataAsync(context, files));
        application.MapGet(AgentDefaults.FileRootContentPath, (HttpContext context) => DownloadAsync(context, files));
        application.MapDelete(AgentDefaults.FileRootEntriesPath, (HttpContext context) => DeleteAsync(context, files));
        application.MapPost(AgentDefaults.FileUploadsPath, (HttpContext context) => CreateUploadAsync(context, files));
        application.MapGet(AgentDefaults.FileUploadPath, (HttpContext context) => GetUploadAsync(context, files));
        application.MapPut(AgentDefaults.FileUploadPath, (HttpContext context) => AppendChunkAsync(context, files));
        application.MapDelete(AgentDefaults.FileUploadPath, (HttpContext context) => CancelUploadAsync(context, files));
        application.MapGet(AgentDefaults.FileTransfersPath, (HttpContext context) => ListTransfersAsync(context, files));
        application.MapDelete(AgentDefaults.FileTransfersPath, (HttpContext context) => ClearTransfersAsync(context, files));
        application.MapDelete(AgentDefaults.FileTransferPath, (HttpContext context) => DeleteTransferAsync(context, files));
    }

    private static async Task ListRootsAsync(HttpContext context, FileServices files)
    {
        if (await AuthorizeAsync(context).ConfigureAwait(false) is null)
        {
            return;
        }

        await RunAsync(
                context,
                async () =>
                {
                    var roots = await files.Roots.ListAsync(context.RequestAborted).ConfigureAwait(false);
                    var response = new AgentFileRootsResponse(
                        roots.Select(root => new AgentFileRoot(root.Id, root.Name, root.Path)).ToArray(),
                        files.Options.MaxUploadBytes,
                        files.Options.MaxChunkBytes);
                    await Results.Json(response, AgentJson.Options).ExecuteAsync(context).ConfigureAwait(false);
                })
            .ConfigureAwait(false);
    }

    private static async Task ListEntriesAsync(HttpContext context, FileServices files)
    {
        if (await AuthorizeAsync(context).ConfigureAwait(false) is null)
        {
            return;
        }

        await RunAsync(
                context,
                async () =>
                {
                    var rootId = GetRouteValue(context, "rootId") ?? string.Empty;
                    var requestedPath = ReadPathQuery(context.Request.Query, required: false);
                    var listing = await files.Catalog
                        .ListAsync(rootId, requestedPath, context.RequestAborted)
                        .ConfigureAwait(false);
                    var response = new AgentFileListingResponse(
                        listing.RootId,
                        listing.Path,
                        listing.Entries.Select(ToApiEntry).ToArray());
                    await Results.Json(response, AgentJson.Options).ExecuteAsync(context).ConfigureAwait(false);
                })
            .ConfigureAwait(false);
    }

    private static async Task GetMetadataAsync(HttpContext context, FileServices files)
    {
        if (await AuthorizeAsync(context).ConfigureAwait(false) is null)
        {
            return;
        }

        await RunAsync(
                context,
                async () =>
                {
                    var rootId = GetRouteValue(context, "rootId") ?? string.Empty;
                    var requestedPath = ReadPathQuery(context.Request.Query, required: false);
                    var resolved = await files.Catalog
                        .GetMetadataAsync(rootId, requestedPath, context.RequestAborted)
                        .ConfigureAwait(false);
                    var response = new AgentFileMetadataResponse(rootId, ToApiEntry(resolved.Entry));
                    await Results.Json(response, AgentJson.Options).ExecuteAsync(context).ConfigureAwait(false);
                })
            .ConfigureAwait(false);
    }

    private static async Task DeleteAsync(HttpContext context, FileServices files)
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
                    var rootId = GetRouteValue(context, "rootId") ?? string.Empty;
                    var requestedPath = ReadPathQuery(context.Request.Query, required: true);
                    await files.Deletions
                        .DeleteAsync(device.Id, rootId, requestedPath, context.RequestAborted)
                        .ConfigureAwait(false);
                    await Results.NoContent().ExecuteAsync(context).ConfigureAwait(false);
                })
            .ConfigureAwait(false);
    }

    private static async Task DownloadAsync(HttpContext context, FileServices files)
    {
        var device = await AuthorizeAsync(context).ConfigureAwait(false);

        if (device is null)
        {
            return;
        }

        FileDownloadPlan? plan = null;
        long bytesSent = 0;

        try
        {
            var rootId = GetRouteValue(context, "rootId") ?? string.Empty;
            var requestedPath = ReadPathQuery(context.Request.Query, required: true);
            var rangeHeader = context.Request.Headers["Range"].ToString();
            plan = await files.Downloads
                .PrepareAsync(device.Id, rootId, requestedPath, rangeHeader, context.RequestAborted)
                .ConfigureAwait(false);
            context.Response.StatusCode = plan.RangeRequested
                ? StatusCodes.Status206PartialContent
                : StatusCodes.Status200OK;
            context.Response.ContentType = "application/octet-stream";
            context.Response.ContentLength = plan.Length;
            context.Response.Headers["Accept-Ranges"] = "bytes";
            context.Response.Headers["Cache-Control"] = "no-store";

            if (plan.RangeRequested)
            {
                context.Response.Headers["Content-Range"] = FormattableString.Invariant(
                    $"bytes {plan.Start}-{plan.End}/{plan.TotalLength}");
            }

            bytesSent = await CopyAsync(context.Response.Body, plan, context.RequestAborted).ConfigureAwait(false);
            await files.Downloads.CompleteAsync(plan, bytesSent, CancellationToken.None).ConfigureAwait(false);
        }
        catch (FileOperationException exception) when (plan is null && !context.Response.HasStarted)
        {
            await WriteFileErrorAsync(context, exception).ConfigureAwait(false);
        }
        catch (OperationCanceledException) when (context.RequestAborted.IsCancellationRequested)
        {
            if (plan is not null)
            {
                await TryFailDownloadAsync(files, plan, bytesSent).ConfigureAwait(false);
            }
        }
        catch (Exception exception)
        {
            if (plan is not null)
            {
                await TryFailDownloadAsync(files, plan, bytesSent).ConfigureAwait(false);
            }

            Trace.TraceError("Error en la descarga de archivos: {0}", exception.GetType().Name);

            if (!context.Response.HasStarted)
            {
                await WriteFileErrorAsync(context, FileErrors.FileOperationFailed()).ConfigureAwait(false);
            }
            else
            {
                context.Abort();
            }
        }
        finally
        {
            if (plan is not null)
            {
                await plan.DisposeAsync().ConfigureAwait(false);
            }
        }
    }

    private static async Task CreateUploadAsync(HttpContext context, FileServices files)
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
                    var request = await ReadJsonAsync<AgentUploadCreateRequest>(context).ConfigureAwait(false);

                    if (request is null)
                    {
                        throw FileErrors.InvalidRequest("El cuerpo de la petición no es un JSON válido.");
                    }

                    var record = await files.Uploads
                        .CreateAsync(
                            device.Id,
                            request.RootId,
                            request.Path,
                            request.SizeBytes,
                            request.Sha256,
                            request.Overwrite,
                            context.RequestAborted)
                        .ConfigureAwait(false);
                    await Results.Json(
                            ToApiTransfer(record),
                            AgentJson.Options,
                            statusCode: StatusCodes.Status201Created)
                        .ExecuteAsync(context)
                        .ConfigureAwait(false);
                })
            .ConfigureAwait(false);
    }

    private static async Task GetUploadAsync(HttpContext context, FileServices files)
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
                    var uploadId = GetRouteValue(context, "uploadId") ?? string.Empty;
                    var record = await files.Uploads.GetAsync(device.Id, uploadId, context.RequestAborted)
                        .ConfigureAwait(false);
                    await Results.Json(ToApiTransfer(record), AgentJson.Options).ExecuteAsync(context)
                        .ConfigureAwait(false);
                })
            .ConfigureAwait(false);
    }

    private static async Task AppendChunkAsync(HttpContext context, FileServices files)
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
                    var uploadId = GetRouteValue(context, "uploadId") ?? string.Empty;
                    var sizeFeature = context.Features.Get<IHttpMaxRequestBodySizeFeature>();

                    if (sizeFeature is { IsReadOnly: false })
                    {
                        sizeFeature.MaxRequestBodySize = files.Options.MaxChunkBytes;
                    }

                    if (context.Request.ContentLength is { } declaredLength
                        && declaredLength > files.Options.MaxChunkBytes)
                    {
                        throw FileErrors.InvalidContentRange("El bloque supera el tamaño máximo permitido.");
                    }

                    var contentRange = context.Request.Headers["Content-Range"].ToString();
                    var record = await files.Uploads
                        .AppendChunkAsync(
                            device.Id,
                            uploadId,
                            contentRange,
                            context.Request.Body,
                            context.Request.ContentLength,
                            context.RequestAborted)
                        .ConfigureAwait(false);
                    await Results.Json(ToApiTransfer(record), AgentJson.Options).ExecuteAsync(context)
                        .ConfigureAwait(false);
                })
            .ConfigureAwait(false);
    }

    private static async Task CancelUploadAsync(HttpContext context, FileServices files)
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
                    var uploadId = GetRouteValue(context, "uploadId") ?? string.Empty;
                    await files.Uploads.CancelAsync(device.Id, uploadId, context.RequestAborted)
                        .ConfigureAwait(false);
                    await Results.NoContent().ExecuteAsync(context).ConfigureAwait(false);
                })
            .ConfigureAwait(false);
    }

    private static async Task ListTransfersAsync(HttpContext context, FileServices files)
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
                    var limit = ReadLimit(context.Request.Query);
                    var transfers = await files.Transfers
                        .ListAsync(device.Id, limit, context.RequestAborted)
                        .ConfigureAwait(false);
                    var response = new AgentFileTransfersResponse(
                        transfers.Select(ToApiTransfer).ToArray());
                    await Results.Json(response, AgentJson.Options).ExecuteAsync(context).ConfigureAwait(false);
                })
            .ConfigureAwait(false);
    }

    private static async Task ClearTransfersAsync(HttpContext context, FileServices files)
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
                    await files.Transfers
                        .ClearFinishedAsync(device.Id, context.RequestAborted)
                        .ConfigureAwait(false);
                    await Results.NoContent().ExecuteAsync(context).ConfigureAwait(false);
                })
            .ConfigureAwait(false);
    }

    private static async Task DeleteTransferAsync(HttpContext context, FileServices files)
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
                    var transferId = GetRouteValue(context, "transferId");
                    if (string.IsNullOrWhiteSpace(transferId))
                    {
                        throw FileErrors.TransferNotFound();
                    }

                    var deleted = await files.Transfers
                        .DeleteFinishedAsync(transferId, device.Id, context.RequestAborted)
                        .ConfigureAwait(false);

                    if (!deleted)
                    {
                        var existing = await files.Transfers
                            .GetAsync(transferId, device.Id, context.RequestAborted)
                            .ConfigureAwait(false);

                        if (existing is { Status: FileTransferStatus.InProgress })
                        {
                            throw FileErrors.TransferInProgress();
                        }

                        throw FileErrors.TransferNotFound();
                    }

                    await Results.NoContent().ExecuteAsync(context).ConfigureAwait(false);
                })
            .ConfigureAwait(false);
    }

    private static async Task<AuthenticatedDevice?> AuthorizeAsync(HttpContext context)
    {
        if (!AgentApiResponses.TryGetAuthenticatedDevice(context, out var device))
        {
            await AgentApiResponses.WriteUnauthorizedAsync(context).ConfigureAwait(false);
            return null;
        }

        if (!device.HasPermission(DevicePermissions.Files))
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
        catch (FileOperationException exception)
        {
            await WriteFileErrorAsync(context, exception).ConfigureAwait(false);
        }
        catch (OperationCanceledException) when (context.RequestAborted.IsCancellationRequested)
        {
            throw;
        }
        catch (Exception exception)
        {
            Trace.TraceError("Error en la API de archivos: {0}", exception.GetType().Name);

            if (!context.Response.HasStarted)
            {
                await WriteFileErrorAsync(context, FileErrors.FilesUnavailable()).ConfigureAwait(false);
            }
            else
            {
                context.Abort();
            }
        }
    }

    private static async Task WriteFileErrorAsync(HttpContext context, FileOperationException exception)
    {
        if (context.Response.HasStarted)
        {
            return;
        }

        if (exception.StatusCode == StatusCodes.Status416RequestedRangeNotSatisfiable
            && exception.FileLength is { } fileLength)
        {
            context.Response.Headers["Content-Range"] =
                FormattableString.Invariant($"bytes */{fileLength}");
        }

        await AgentApiResponses
            .Error(exception.StatusCode, exception.ErrorCode, exception.Message)
            .ExecuteAsync(context)
            .ConfigureAwait(false);
    }

    private static async Task<long> CopyAsync(
        Stream destination,
        FileDownloadPlan plan,
        CancellationToken cancellationToken)
    {
        if (plan.Length == 0)
        {
            return 0;
        }

        var buffer = ArrayPool<byte>.Shared.Rent(81920);

        try
        {
            var remaining = plan.Length;
            long sent = 0;

            while (remaining > 0)
            {
                var read = await plan.Stream
                    .ReadAsync(buffer.AsMemory(0, (int)Math.Min(buffer.Length, remaining)), cancellationToken)
                    .ConfigureAwait(false);

                if (read == 0)
                {
                    throw new IOException("El archivo se acortó durante la descarga.");
                }

                await destination
                    .WriteAsync(buffer.AsMemory(0, read), cancellationToken)
                    .ConfigureAwait(false);
                sent += read;
                remaining -= read;
            }

            await destination.FlushAsync(cancellationToken).ConfigureAwait(false);
            return sent;
        }
        finally
        {
            ArrayPool<byte>.Shared.Return(buffer);
        }
    }

    [SuppressMessage(
        "Design",
        "CA1031:Do not catch general exception types",
        Justification = "La limpieza del historial no debe ocultar el error original de la descarga.")]
    private static async Task TryFailDownloadAsync(
        FileServices files,
        FileDownloadPlan plan,
        long bytesSent)
    {
        try
        {
            await files.Downloads.FailAsync(plan, bytesSent, CancellationToken.None).ConfigureAwait(false);
        }
        catch (Exception exception)
        {
            Trace.TraceWarning(
                "No se pudo marcar la descarga {0} como fallida: {1}",
                plan.TransferId,
                exception.GetType().Name);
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

    private static string? GetRouteValue(HttpContext context, string name)
    {
        return context.Request.RouteValues.TryGetValue(name, out var value)
            ? value?.ToString()
            : null;
    }

    private static string? ReadPathQuery(IQueryCollection query, bool required)
    {
        var values = query["path"];

        if (values.Count == 0)
        {
            if (required)
            {
                throw FileErrors.InvalidPath("Indica una ruta.");
            }

            return null;
        }

        if (values.Count > 1)
        {
            throw FileErrors.InvalidRequest("El parámetro path debe indicarse una sola vez.");
        }

        var value = values[0];

        if (required && string.IsNullOrWhiteSpace(value))
        {
            throw FileErrors.InvalidPath("Indica una ruta.");
        }

        return value;
    }

    private static int ReadLimit(IQueryCollection query)
    {
        var values = query["limit"];

        if (values.Count == 0)
        {
            return FileTransferOptions.DefaultHistoryLimit;
        }

        if (values.Count > 1
            || !int.TryParse(values[0], NumberStyles.Integer, CultureInfo.InvariantCulture, out var limit)
            || limit < 1
            || limit > FileTransferOptions.MaxHistoryLimit)
        {
            throw FileErrors.InvalidRequest(
                $"El parámetro limit debe ser un número entero entre 1 y {FileTransferOptions.MaxHistoryLimit}.");
        }

        return limit;
    }

    private static AgentFileEntry ToApiEntry(FileEntry entry)
    {
        return new AgentFileEntry(
            entry.Name,
            entry.Path,
            entry.IsDirectory ? "directory" : "file",
            entry.SizeBytes,
            entry.CreatedAtUtc,
            entry.ModifiedAtUtc);
    }

    private static AgentFileTransfer ToApiTransfer(FileTransferRecord record)
    {
        var direction = record.Direction switch
        {
            FileTransferDirection.Download => "download",
            FileTransferDirection.Upload => "upload",
            _ => throw new InvalidOperationException("Dirección de transferencia no válida."),
        };
        var status = record.Status switch
        {
            FileTransferStatus.InProgress => "in_progress",
            FileTransferStatus.Completed => "completed",
            FileTransferStatus.Failed => "failed",
            FileTransferStatus.Cancelled => "cancelled",
            _ => throw new InvalidOperationException("Estado de transferencia no válido."),
        };
        return new AgentFileTransfer(
            record.Id,
            record.RootId,
            record.RelativePath,
            FileRelativePath.GetName(record.RelativePath),
            direction,
            status,
            record.TotalBytes,
            record.TransferredBytes,
            record.Sha256,
            record.ErrorCode,
            record.CreatedAtUtc,
            record.UpdatedAtUtc,
            record.CompletedAtUtc);
    }
}
