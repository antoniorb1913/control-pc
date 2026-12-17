using System.Diagnostics.CodeAnalysis;
using ControlPc.DesktopAgent.Devices;
using Microsoft.AspNetCore.Http;

namespace ControlPc.DesktopAgent.Api;

internal static class AgentApiResponses
{
    public static IResult Error(int statusCode, string error, string message)
    {
        return Results.Json(new AgentApiError(error, message), AgentJson.Options, statusCode: statusCode);
    }

    public static IResult Unauthorized()
    {
        return Error(StatusCodes.Status401Unauthorized, "unauthorized", "Se requiere una credencial válida.");
    }

    public static IResult Forbidden()
    {
        return Error(StatusCodes.Status403Forbidden, "forbidden", "La credencial no tiene permiso para esta operación.");
    }

    public static IResult PairingFailed()
    {
        return Error(
            StatusCodes.Status401Unauthorized,
            "pairing_failed",
            "Código de emparejamiento no válido o caducado.");
    }

    public static IResult InvalidRequest()
    {
        return Error(
            StatusCodes.Status400BadRequest,
            "invalid_request",
            "La petición de emparejamiento no es válida.");
    }

    public static IResult InvalidDeviceName()
    {
        return Error(
            StatusCodes.Status400BadRequest,
            "invalid_device_name",
            "El nombre del dispositivo no es válido. Debe tener entre 1 y 80 caracteres visibles.");
    }

    public static IResult WebSocketRequired()
    {
        return Error(
            StatusCodes.Status400BadRequest,
            "websocket_required",
            "Esta ruta requiere una conexión WebSocket.");
    }

    public static IResult InvalidHistoryQuery(string message)
    {
        return Error(
            StatusCodes.Status400BadRequest,
            "invalid_history_query",
            message);
    }

    public static IResult HistoryUnavailable()
    {
        return Error(
            StatusCodes.Status503ServiceUnavailable,
            "history_unavailable",
            "No se pudo consultar el historial. Inténtalo de nuevo.");
    }

    public static IResult InvalidAlertQuery(string message)
    {
        return Error(
            StatusCodes.Status400BadRequest,
            "invalid_alert_query",
            message);
    }

    public static IResult AlertsUnavailable()
    {
        return Error(
            StatusCodes.Status503ServiceUnavailable,
            "alerts_unavailable",
            "No se pudieron consultar las alertas. Inténtalo de nuevo.");
    }

    public static async Task WriteUnauthorizedAsync(HttpContext context)
    {
        context.Response.Headers["WWW-Authenticate"] = "Bearer";
        await Unauthorized().ExecuteAsync(context).ConfigureAwait(false);
    }

    public static bool TryGetAuthenticatedDevice(
        HttpContext context,
        [NotNullWhen(true)] out AuthenticatedDevice? device)
    {
        if (context.Items.TryGetValue(AgentHttpContextKeys.AuthenticatedDevice, out var value)
            && value is AuthenticatedDevice authenticated)
        {
            device = authenticated;
            return true;
        }

        device = null;
        return false;
    }
}
