using System.Diagnostics;
using System.Globalization;
using ControlPc.DesktopAgent.Alerts;
using ControlPc.DesktopAgent.Devices;
using Microsoft.AspNetCore.Http;

namespace ControlPc.DesktopAgent.Api;

internal static class AlertEventsEndpoint
{
    public static async Task HandleAsync(
        HttpContext context,
        AlertQueryService alerts)
    {
        ArgumentNullException.ThrowIfNull(context);
        ArgumentNullException.ThrowIfNull(alerts);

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

        if (!TryParseAfterId(query, out var afterId, out var error)
            || !TryParseLimit(query, out var limit, out error))
        {
            await WriteAsync(AgentApiResponses.InvalidAlertQuery(error), context).ConfigureAwait(false);
            return;
        }

        try
        {
            var page = await alerts.GetEventsAsync(afterId, limit, context.RequestAborted).ConfigureAwait(false);
            var response =
                new AgentAlertEventsResponse(
                    page.Events.Select(MapEvent).ToArray(),
                    page.LatestEventId);
            await WriteAsync(Results.Json(response, AgentJson.Options), context).ConfigureAwait(false);
        }
        catch (AlertQueryException exception)
        {
            await WriteAsync(AgentApiResponses.InvalidAlertQuery(exception.Message), context).ConfigureAwait(false);
        }
        catch (OperationCanceledException) when (context.RequestAborted.IsCancellationRequested)
        {
            throw;
        }
        catch (Exception exception)
        {
            Trace.TraceError($"Error al consultar las alertas: {exception.Message}");
            await WriteAsync(AgentApiResponses.AlertsUnavailable(), context).ConfigureAwait(false);
        }
    }

    private static AgentAlertEvent MapEvent(AlertEvent alertEvent)
    {
        return new AgentAlertEvent(
            alertEvent.Id,
            alertEvent.RuleId,
            alertEvent.RuleName,
            alertEvent.SensorId,
            FormatKind(alertEvent.Kind),
            FormatComparison(alertEvent.Comparison),
            alertEvent.Threshold,
            alertEvent.Value,
            alertEvent.OccurredAtUtc,
            alertEvent.QuietHours);
    }

    private static string FormatKind(AlertEventKind kind)
    {
        return kind switch
        {
            AlertEventKind.Raised => "raised",
            AlertEventKind.Cleared => "cleared",
            _ => throw new ArgumentOutOfRangeException(nameof(kind), kind, null),
        };
    }

    private static string FormatComparison(AlertComparison comparison)
    {
        return comparison switch
        {
            AlertComparison.Above => "above",
            AlertComparison.Below => "below",
            _ => throw new ArgumentOutOfRangeException(nameof(comparison), comparison, null),
        };
    }

    private static Task WriteAsync(IResult result, HttpContext context)
    {
        return result.ExecuteAsync(context);
    }

    private static bool TryParseAfterId(
        IQueryCollection query,
        out long afterId,
        out string error)
    {
        afterId = 0;
        error = string.Empty;
        var values = query["afterId"];

        if (values.Count == 0)
        {
            return true;
        }

        if (values.Count > 1)
        {
            error = "El parámetro afterId debe indicarse una sola vez.";
            return false;
        }

        if (!long.TryParse(
                values[0],
                NumberStyles.Integer,
                CultureInfo.InvariantCulture,
                out afterId)
            || afterId < 0)
        {
            error = "El parámetro afterId debe ser un entero no negativo.";
            return false;
        }

        return true;
    }

    private static bool TryParseLimit(
        IQueryCollection query,
        out int limit,
        out string error)
    {
        limit = AlertQueryService.DefaultLimit;
        error = string.Empty;
        var values = query["limit"];

        if (values.Count == 0)
        {
            return true;
        }

        if (values.Count > 1)
        {
            error = "El parámetro limit debe indicarse una sola vez.";
            return false;
        }

        if (!int.TryParse(
                values[0],
                NumberStyles.Integer,
                CultureInfo.InvariantCulture,
                out var parsed)
            || parsed is < 1 or > AlertQueryService.MaxLimit)
        {
            error = $"El parámetro limit debe estar entre 1 y {AlertQueryService.MaxLimit}.";
            return false;
        }

        limit = parsed;
        return true;
    }
}
