using ControlPc.DesktopAgent.Devices;
using Microsoft.AspNetCore.Http;

namespace ControlPc.DesktopAgent.Api;

internal sealed class AgentAuthenticationMiddleware
{
    private readonly RequestDelegate _next;

    public AgentAuthenticationMiddleware(RequestDelegate next)
    {
        _next = next;
    }

    public async Task InvokeAsync(HttpContext context, DeviceService devices)
    {
        var path = context.Request.Path.Value;
        var isPairingRequest = string.Equals(
            path,
            AgentDefaults.PairingCompletePath,
            StringComparison.OrdinalIgnoreCase);

        if (!isPairingRequest)
        {
            var device = await devices.AuthenticateAsync(
                context.Request.Headers.Authorization.ToString(),
                context.RequestAborted).ConfigureAwait(false);

            if (device is null)
            {
                await AgentApiResponses.WriteUnauthorizedAsync(context).ConfigureAwait(false);
                return;
            }

            context.Items[AgentHttpContextKeys.AuthenticatedDevice] = device;
        }

        await _next(context).ConfigureAwait(false);
    }
}
