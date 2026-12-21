using System.Security.Principal;
using ControlPc.CleanupHelper;
using ControlPc.Core.Cleanup;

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

var windowsDirectory = Environment.GetFolderPath(Environment.SpecialFolder.Windows);
var windowsTempPath = Path.Combine(windowsDirectory, "Temp");
using var cancellation = new CancellationTokenSource();
Console.CancelKeyPress += (_, eventArgs) =>
{
    eventArgs.Cancel = true;
    cancellation.Cancel();
};

using var server = new CleanupPipeServer(windowsTempPath, CleanupHelperProtocol.PipeName);

try
{
    await server.RunAsync(cancellation.Token).ConfigureAwait(false);
}
catch (OperationCanceledException) when (cancellation.IsCancellationRequested)
{
    // La cancelación de Ctrl+C es el cierre normal del ayudante.
}

return 0;
