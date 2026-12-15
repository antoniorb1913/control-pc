using Microsoft.AspNetCore.Http;

namespace ControlPc.DesktopAgent.Api;

internal sealed class AgentSecurityHeadersMiddleware
{
    private readonly RequestDelegate _next;

    public AgentSecurityHeadersMiddleware(RequestDelegate next)
    {
        _next = next;
    }

    public async Task InvokeAsync(HttpContext context)
    {
        context.Response.Headers["Cache-Control"] = "no-store";
        context.Response.Headers["X-Content-Type-Options"] = "nosniff";
        context.Response.Headers["Referrer-Policy"] = "no-referrer";

        await _next(context).ConfigureAwait(false);
    }
}
