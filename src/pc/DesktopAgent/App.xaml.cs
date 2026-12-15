using System.Windows;
using ControlPc.Core;

namespace ControlPc.DesktopAgent;

public partial class App : Application
{
    internal AgentRuntime? Runtime { get; private set; }

    protected override async void OnStartup(StartupEventArgs e)
    {
        base.OnStartup(e);

        var window = new MainWindow();
        MainWindow = window;
        window.Show();

        var runtime = new AgentRuntime();
        Runtime = runtime;

        try
        {
            await runtime.StartAsync(CancellationToken.None);
        }
        catch (Exception exception)
        {
            Runtime = null;
            MessageBox.Show(
                $"No se pudo iniciar el agente local.\n\n{exception.Message}",
                ProductInfo.DisplayName,
                MessageBoxButton.OK,
                MessageBoxImage.Error);
        }
    }

    protected override void OnExit(ExitEventArgs e)
    {
        var runtime = Runtime;
        Runtime = null;

        if (runtime is not null)
        {
            var shutdown = Task.Run(async () => await runtime.DisposeAsync());

            try
            {
                if (!shutdown.Wait(TimeSpan.FromSeconds(5)))
                {
                    MessageBox.Show(
                        "El agente no terminó de cerrarse a tiempo. El sistema liberará los recursos al salir.",
                        ProductInfo.DisplayName,
                        MessageBoxButton.OK,
                        MessageBoxImage.Warning);
                }
            }
            catch (AggregateException exception)
            {
                MessageBox.Show(
                    $"No se pudo cerrar el agente limpiamente.\n\n{exception.GetBaseException().Message}",
                    ProductInfo.DisplayName,
                    MessageBoxButton.OK,
                    MessageBoxImage.Warning);
            }
        }

        base.OnExit(e);
    }
}
