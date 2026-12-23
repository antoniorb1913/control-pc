using System.Diagnostics;
using System.Net;
using System.Security.Authentication;
using System.Security.Cryptography.X509Certificates;
using System.Text.Json;
using ControlPc.Core;
using ControlPc.DesktopAgent.Alerts;
using ControlPc.DesktopAgent.Cleanup;
using ControlPc.DesktopAgent.Devices;
using ControlPc.DesktopAgent.Files;
using ControlPc.DesktopAgent.History;
using ControlPc.DesktopAgent.Pairing;
using ControlPc.DesktopAgent.Telemetry;
using Microsoft.AspNetCore.Builder;
using Microsoft.AspNetCore.Hosting;
using Microsoft.AspNetCore.Hosting.Server;
using Microsoft.AspNetCore.Hosting.Server.Features;
using Microsoft.AspNetCore.Http;
using Microsoft.AspNetCore.Server.Kestrel.Core;
using Microsoft.Extensions.DependencyInjection;
using Microsoft.Extensions.Hosting;
using Microsoft.Extensions.Logging;

namespace ControlPc.DesktopAgent.Api;

internal sealed class AgentApiServer : IAsyncDisposable
{
    private const long MaxRequestBodySize = 1024 * 1024;
    private static readonly TimeSpan ShutdownTimeout = TimeSpan.FromSeconds(2);

    private readonly IPAddress _address;
    private readonly int _port;
    private readonly X509Certificate2 _certificate;
    private readonly PairingManager _pairing;
    private readonly DeviceService _devices;
    private readonly TelemetryHub _telemetry;
    private readonly HistoryQueryService _history;
    private readonly AlertQueryService _alerts;
    private readonly FileServices _files;
    private readonly CleanupService _cleanup;
    private WebApplication? _application;
    private bool _disposed;

    public AgentApiServer(
        IPAddress address,
        int port,
        X509Certificate2 certificate,
        PairingManager pairing,
        DeviceService devices,
        TelemetryHub telemetry,
        HistoryQueryService history,
        AlertQueryService alerts,
        FileServices files,
        CleanupService cleanup)
    {
        ArgumentNullException.ThrowIfNull(address);
        ArgumentOutOfRangeException.ThrowIfLessThan(port, 0);
        ArgumentOutOfRangeException.ThrowIfGreaterThan(port, 65535);
        ArgumentNullException.ThrowIfNull(certificate);
        ArgumentNullException.ThrowIfNull(pairing);
        ArgumentNullException.ThrowIfNull(devices);
        ArgumentNullException.ThrowIfNull(telemetry);
        ArgumentNullException.ThrowIfNull(history);
        ArgumentNullException.ThrowIfNull(alerts);
        ArgumentNullException.ThrowIfNull(files);
        ArgumentNullException.ThrowIfNull(cleanup);

        _address = address;
        _port = port;
        _certificate = certificate;
        _pairing = pairing;
        _devices = devices;
        _telemetry = telemetry;
        _history = history;
        _alerts = alerts;
        _files = files;
        _cleanup = cleanup;
    }

    public Uri? BaseAddress { get; private set; }

    public bool IsRunning => _application is not null;

    public async Task<Uri> StartAsync(CancellationToken cancellationToken)
    {
        ObjectDisposedException.ThrowIf(_disposed, this);

        if (_application is not null)
        {
            throw new InvalidOperationException("La API local ya está iniciada.");
        }

        var builder = WebApplication.CreateBuilder(new WebApplicationOptions
        {
            Args = [],
            ContentRootPath = AppContext.BaseDirectory,
            EnvironmentName = Environments.Production
        });

        builder.Logging.ClearProviders();
        builder.WebHost.ConfigureKestrel(options =>
        {
            options.AddServerHeader = false;
            options.Limits.MaxRequestBodySize = MaxRequestBodySize;
            options.Listen(_address, _port, listenOptions =>
            {
                listenOptions.Protocols = HttpProtocols.Http1AndHttp2;
                listenOptions.UseHttps(httpsOptions =>
                {
                    httpsOptions.ServerCertificate = _certificate;
                    httpsOptions.SslProtocols = SslProtocols.Tls12 | SslProtocols.Tls13;
                });
            });
        });

        builder.Services.AddSingleton(_pairing);
        builder.Services.AddSingleton(_devices);

        var application = builder.Build();

        application.UseMiddleware<AgentSecurityHeadersMiddleware>();
        application.UseMiddleware<AgentAuthenticationMiddleware>();
        application.UseWebSockets(new WebSocketOptions
        {
            KeepAliveInterval = TimeSpan.FromSeconds(20)
        });

        MapPairingEndpoints(application);
        MapAuthenticatedEndpoints(application, _telemetry, _history, _alerts, _files, _cleanup);

        try
        {
            await application.StartAsync(cancellationToken).ConfigureAwait(false);
        }
        catch
        {
            await application.DisposeAsync().ConfigureAwait(false);
            throw;
        }

        Uri baseAddress;

        try
        {
            baseAddress = ResolveBaseAddress(application);
        }
        catch
        {
            await application.StopAsync(CancellationToken.None).ConfigureAwait(false);
            await application.DisposeAsync().ConfigureAwait(false);
            throw;
        }

        _application = application;
        BaseAddress = baseAddress;
        return baseAddress;
    }

    public async Task StopAsync(CancellationToken cancellationToken)
    {
        var application = _application;

        if (application is null)
        {
            return;
        }

        _application = null;
        BaseAddress = null;

        try
        {
            _telemetry.CloseActiveConnections();

            using var shutdownTimeout = new CancellationTokenSource(ShutdownTimeout);
            using var linkedCancellation = CancellationTokenSource.CreateLinkedTokenSource(
                cancellationToken,
                shutdownTimeout.Token
            );

            try
            {
                await application.StopAsync(linkedCancellation.Token).ConfigureAwait(false);
            }
            catch (OperationCanceledException) when (!cancellationToken.IsCancellationRequested)
            {
                Trace.TraceWarning(
                    "La API local no se detuvo en {0} s; se cierran las conexiones restantes.",
                    ShutdownTimeout.TotalSeconds
                );
            }
        }
        finally
        {
            await application.DisposeAsync().ConfigureAwait(false);
        }
    }

    public async ValueTask DisposeAsync()
    {
        if (_disposed)
        {
            return;
        }

        _disposed = true;
        await StopAsync(CancellationToken.None).ConfigureAwait(false);
    }

    private static void MapPairingEndpoints(WebApplication application)
    {
        application.MapPost(
            AgentDefaults.PairingCompletePath,
            async (HttpContext context, PairingManager pairing, CancellationToken cancellationToken) =>
            {
                var request = await ReadPairingRequestAsync(context.Request, cancellationToken).ConfigureAwait(false);

                if (request is null
                    || string.IsNullOrWhiteSpace(request.PairingId)
                    || string.IsNullOrWhiteSpace(request.PairingCode))
                {
                    return AgentApiResponses.InvalidRequest();
                }

                if (!DeviceNameValidator.TryNormalize(request.DeviceName, out _))
                {
                    return AgentApiResponses.InvalidDeviceName();
                }

                var result = await pairing.CompletePairingAsync(request, cancellationToken).ConfigureAwait(false);

                return result.Status switch
                {
                    PairingResultStatus.Success when result.Registration is not null => Results.Json(
                        new AgentPairingResponse(
                            result.Registration.DeviceId,
                            result.Registration.Token,
                            DevicePermissionNames.ToApiNames(result.Registration.Permissions)),
                        AgentJson.Options),
                    PairingResultStatus.InvalidDeviceName => AgentApiResponses.InvalidDeviceName(),
                    _ => AgentApiResponses.PairingFailed()
                };
            });
    }

    private static void MapAuthenticatedEndpoints(
        WebApplication application,
        TelemetryHub telemetry,
        HistoryQueryService history,
        AlertQueryService alerts,
        FileServices files,
        CleanupService cleanup)
    {
        application.MapGet(AgentDefaults.HealthPath, (HttpContext context) =>
        {
            if (!AgentApiResponses.TryGetAuthenticatedDevice(context, out var device))
            {
                return AgentApiResponses.Unauthorized();
            }

            if (!device.HasPermission(DevicePermissions.Monitor))
            {
                return AgentApiResponses.Forbidden();
            }

            return Results.Json(
                new AgentHealthResponse("ok", ProductInfo.ApiVersion),
                AgentJson.Options);
        });

        application.MapGet(AgentDefaults.MePath, (HttpContext context) =>
        {
            if (!AgentApiResponses.TryGetAuthenticatedDevice(context, out var device))
            {
                return AgentApiResponses.Unauthorized();
            }

            return Results.Json(
                new AgentMeResponse(
                    device.Id,
                    device.Name,
                    DevicePermissionNames.ToApiNames(device.Permissions)),
                AgentJson.Options);
        });

        application.MapGet(
            AgentDefaults.TelemetryPath,
            (HttpContext context) => TelemetryWebSocketEndpoint.HandleAsync(context, telemetry));

        application.MapGet(
            AgentDefaults.HistoryPath,
            (HttpContext context) => HistoryEndpoint.HandleAsync(context, history));

        application.MapGet(
            AgentDefaults.AlertsEventsPath,
            (HttpContext context) => AlertEventsEndpoint.HandleAsync(context, alerts));

        FilesApi.Map(application, files);
        CleanupApi.Map(application, cleanup);
    }

    private static async Task<PairingCompleteRequest?> ReadPairingRequestAsync(
        HttpRequest request,
        CancellationToken cancellationToken)
    {
        try
        {
            return await request
                .ReadFromJsonAsync<PairingCompleteRequest>(AgentJson.Options, cancellationToken)
                .ConfigureAwait(false);
        }
        catch (JsonException)
        {
            return null;
        }
        catch (NotSupportedException)
        {
            return null;
        }
        catch (InvalidOperationException)
        {
            return null;
        }
    }

    private Uri ResolveBaseAddress(WebApplication application)
    {
        var server = application.Services.GetRequiredService<IServer>();
        var addresses = server.Features.Get<IServerAddressesFeature>()?.Addresses;

        if (addresses is not null && addresses.Any(
                address => address.StartsWith("http://", StringComparison.OrdinalIgnoreCase)))
        {
            throw new InvalidOperationException("Kestrel abrió un endpoint HTTP no permitido.");
        }

        var actualPort = _port;
        var boundAddress = addresses?
            .FirstOrDefault(address => address.StartsWith("https://", StringComparison.OrdinalIgnoreCase));
        var boundUri = default(Uri);

        if (boundAddress is not null
            && Uri.TryCreate(boundAddress, UriKind.Absolute, out boundUri))
        {
            actualPort = boundUri.Port;
        }

        if (actualPort == 0)
        {
            throw new InvalidOperationException("No se pudo determinar el puerto de la API local.");
        }

        return new UriBuilder(Uri.UriSchemeHttps, _address.ToString(), actualPort).Uri;
    }
}
