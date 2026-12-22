using System.Security.Principal;
using ControlPc.CleanupHelper;
using ControlPc.Core;
using Microsoft.Extensions.DependencyInjection;
using Microsoft.Extensions.Hosting;

if (!OperatingSystem.IsWindows())
{
    Console.Error.WriteLine("El ayudante de limpieza solo funciona en Windows.");
    return 1;
}

using (var identity = WindowsIdentity.GetCurrent())
{
    var principal = new WindowsPrincipal(identity);

    if (!principal.IsInRole(WindowsBuiltInRole.Administrator))
    {
        Console.Error.WriteLine("El ayudante de limpieza requiere permisos de administrador.");
        return 1;
    }
}

var builder = Host.CreateApplicationBuilder(new HostApplicationBuilderSettings
{
    Args = args,
    ContentRootPath = AppContext.BaseDirectory,
});
builder.Services.AddWindowsService(options => options.ServiceName = ProductInfo.CleanupHelperServiceName);
builder.Services.AddHostedService<CleanupHelperWorker>();

using var host = builder.Build();
await host.RunAsync();

return 0;
