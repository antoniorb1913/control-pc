using System.Diagnostics;
using System.Globalization;
using ControlPc.DesktopAgent.Devices;
using ControlPc.DesktopAgent.History;
using Microsoft.AspNetCore.Http;

namespace ControlPc.DesktopAgent.Api;

internal static class HistoryEndpoint
{
    public static async Task HandleAsync(
        HttpContext context,
        HistoryQueryService history)
    {
        ArgumentNullException.ThrowIfNull(context);
        ArgumentNullException.ThrowIfNull(history);

        if (!AgentApiResponses.TryGetAuthenticatedDevice(context, out var device))
        {
            await WriteAsync(AgentApiResponses.Unauthorized(), context).ConfigureAwait(false);
            return;
        }

        if (!device.HasPermission(DevicePermissions.Monitor))
        {
            await WriteAsync(AgentApiResponses.Forbidden(), context).ConfigureAwait(false);
            return;
        }

        var query = context.Request.Query;

        if (!TryParseTimestamp(query, "fromUtc", out var fromUtc, out var error)
            || !TryParseTimestamp(query, "toUtc", out var toUtc, out error)
            || !TryParseResolution(query, out var resolutionSeconds, out error))
        {
            await WriteAsync(AgentApiResponses.InvalidHistoryQuery(error), context).ConfigureAwait(false);
            return;
        }

        var seriesIds =
            query["seriesId"]
                .Where(value => !string.IsNullOrWhiteSpace(value))
                .Select(value => value!)
                .ToArray();
        var request = new HistoryQueryRequest(fromUtc, toUtc, resolutionSeconds, seriesIds);

        try
        {
            var result = await history.QueryAsync(request, context.RequestAborted).ConfigureAwait(false);
            var response =
                new AgentHistoryResponse(
                    result.FromUtc,
                    result.ToUtc,
                    result.ResolutionSeconds,
                    result.Series
                        .Select(
                            series =>
                                new AgentHistorySeries(
                                    series.Id,
                                    series.Points
                                        .Select(
                                            point =>
                                                new AgentHistoryPoint(
                                                    point.StartUtc,
                                                    point.Minimum,
                                                    point.Maximum,
                                                    point.Average,
                                                    point.SampleCount))
                                        .ToArray()))
                        .ToArray());
            await WriteAsync(Results.Json(response, AgentJson.Options), context).ConfigureAwait(false);
        }
        catch (HistoryQueryException exception)
        {
            await WriteAsync(AgentApiResponses.InvalidHistoryQuery(exception.Message), context).ConfigureAwait(false);
        }
        catch (OperationCanceledException) when (context.RequestAborted.IsCancellationRequested)
        {
            throw;
        }
        catch (Exception exception)
        {
            Trace.TraceError($"Error al consultar el historial: {exception.Message}");
            await WriteAsync(AgentApiResponses.HistoryUnavailable(), context).ConfigureAwait(false);
        }
    }

    private static Task WriteAsync(IResult result, HttpContext context)
    {
        return result.ExecuteAsync(context);
    }

    private static bool TryParseTimestamp(
        IQueryCollection query,
        string name,
        out DateTimeOffset? value,
        out string error)
    {
        value = null;
        error = string.Empty;
        var values = query[name];

        if (values.Count == 0)
        {
            return true;
        }

        if (values.Count > 1)
        {
            error = $"El parámetro {name} debe indicarse una sola vez.";
            return false;
        }

        var text = values[0];

        if (string.IsNullOrWhiteSpace(text)
            || !DateTimeOffset.TryParse(
                text,
                CultureInfo.InvariantCulture,
                DateTimeStyles.RoundtripKind,
                out var parsed))
        {
            error = $"El parámetro {name} debe ser una fecha ISO 8601 válida.";
            return false;
        }

        value = parsed.ToUniversalTime();
        return true;
    }

    private static bool TryParseResolution(
        IQueryCollection query,
        out int? resolutionSeconds,
        out string error)
    {
        resolutionSeconds = null;
        error = string.Empty;
        var values = query["resolutionSeconds"];

        if (values.Count == 0)
        {
            return true;
        }

        if (values.Count > 1)
        {
            error = "El parámetro resolutionSeconds debe indicarse una sola vez.";
            return false;
        }

        if (!int.TryParse(
                values[0],
                NumberStyles.Integer,
                CultureInfo.InvariantCulture,
                out var parsed))
        {
            error = "El parámetro resolutionSeconds debe ser un número entero.";
            return false;
        }

        resolutionSeconds = parsed;
        return true;
    }
}
