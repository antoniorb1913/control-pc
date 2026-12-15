using ControlPc.DesktopAgent.Devices;
using ControlPc.DesktopAgent.Telemetry;
using Microsoft.AspNetCore.Http;

namespace ControlPc.DesktopAgent.Api;

internal static class TelemetryWebSocketEndpoint
{
    public static async Task HandleAsync(HttpContext context, TelemetryHub telemetry)
    {
        if (!AgentApiResponses.TryGetAuthenticatedDevice(context, out var device))
        {
            await AgentApiResponses.WriteUnauthorizedAsync(context).ConfigureAwait(false);
            return;
        }

        if (!device.HasPermission(DevicePermissions.Monitor))
        {
            await AgentApiResponses.Forbidden().ExecuteAsync(context).ConfigureAwait(false);
            return;
        }

        if (!context.WebSockets.IsWebSocketRequest)
        {
            await AgentApiResponses.WebSocketRequired().ExecuteAsync(context).ConfigureAwait(false);
            return;
        }

        using var socket = await context.WebSockets.AcceptWebSocketAsync().ConfigureAwait(false);
        await TelemetryWebSocketConnection
            .RunAsync(socket, telemetry, device.Id, context.RequestAborted)
            .ConfigureAwait(false);
    }
}
