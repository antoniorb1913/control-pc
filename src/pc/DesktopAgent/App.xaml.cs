using System.Diagnostics;
using System.Diagnostics.CodeAnalysis;
using System.Windows;
using ControlPc.Core;
using ControlPc.DesktopAgent.Alerts;
using ControlPc.DesktopAgent.History;
using ControlPc.DesktopAgent.Services;
using ControlPc.DesktopAgent.Startup;
using ControlPc.DesktopAgent.Ui;
using ControlPc.DesktopAgent.Ui.Services;
using ControlPc.DesktopAgent.Ui.ViewModels;
using Application = System.Windows.Application;
using MessageBox = System.Windows.MessageBox;

namespace ControlPc.DesktopAgent;

[SuppressMessage(
    "Design",
    "CA1001:Types that own disposable fields should be disposable",
    Justification = "WPF libera el runtime, la bandeja y el view model en OnExit.")]
public partial class App : Application
{
    private static readonly TimeSpan SensorReadinessTimeout = TimeSpan.FromSeconds(3);
    private AgentRuntime? _runtime;
    private MainViewModel? _viewModel;
    private MainWindow? _window;
    private TrayIconService? _tray;
    private SingleInstanceGuard? _singleInstance;
    private bool _exitRequested;

    protected override async void OnStartup(StartupEventArgs e)
    {
        base.OnStartup(e);
        ShutdownMode = ShutdownMode.OnExplicitShutdown;

        try
        {
            var singleInstance = new SingleInstanceGuard(AgentDefaults.SingleInstanceMutexName);
            if (!singleInstance.IsFirstInstance)
            {
                singleInstance.Dispose();
                MessageBox.Show(
                    "Control PC ya está abierto. Usa el icono de la bandeja del sistema para abrir la ventana.",
                    ProductInfo.DisplayName,
                    MessageBoxButton.OK,
                    MessageBoxImage.Information);
                Shutdown();
                return;
            }

            _singleInstance = singleInstance;
            var historyOptions = HistoryConfiguration.Load(AppContext.BaseDirectory);
            var alertOptions = AlertConfiguration.Load(AppContext.BaseDirectory);
            var runtime =
                new AgentRuntime(historyOptions: historyOptions, alertOptions: alertOptions);
            _runtime = runtime;
            var startupRegistration = new WindowsStartupRegistration();
            var sensorStatusService = new SensorStatusService();
            var viewModel = new MainViewModel(
                runtime,
                new WpfDialogService(),
                sensorStatusService,
                new WpfFolderPicker(),
                startupRegistration);
            _viewModel = viewModel;
            _window = new MainWindow(viewModel);
            MainWindow = _window;
            _window.Show();
            _window.Activate();

            _runtime.StatusChanged += OnRuntimeStatusChangedForTray;
            _tray = new TrayIconService(
                openMain: () => _window?.ShowWindow(),
                openStatus: () => _window?.ShowPage(MainPage.Status),
                openPairing: () => _window?.ShowPage(MainPage.Pairing),
                exit: RequestExit);
            _tray.UpdateApiStatus(false);

            var serviceBootstrap = new AgentServiceBootstrap(new WindowsServiceControl());
            var serviceStartup = Task.Run(serviceBootstrap.EnsureServicesRunning);

            try
            {
                await runtime.StartAsync(CancellationToken.None);
            }
            catch (Exception exception)
            {
                if (_exitRequested)
                {
                    return;
                }

                viewModel.MarkRuntimeStartFailed(exception.Message);
                return;
            }

            if (_exitRequested)
            {
                return;
            }

            var serviceFailures = await serviceStartup;
            var sensorServiceFailed = false;

            foreach (var failure in serviceFailures)
            {
                if (string.Equals(
                    failure.ServiceName,
                    ProductInfo.ServiceName,
                    StringComparison.Ordinal))
                {
                    sensorServiceFailed = true;
                }

                Trace.TraceWarning(
                    "No se pudo iniciar el servicio {0}: {1}",
                    failure.ServiceName,
                    failure.Message);
            }

            if (_exitRequested)
            {
                return;
            }

            if (!sensorServiceFailed)
            {
                var sensorServiceReady = await new SensorServiceReadiness(sensorStatusService)
                    .WaitUntilAvailableAsync(SensorReadinessTimeout, CancellationToken.None);

                if (!sensorServiceReady)
                {
                    Trace.TraceWarning(
                        "El servicio de sensores no respondió tras el arranque; la pestaña Estado mostrará el error.");
                }
            }

            if (_exitRequested)
            {
                return;
            }

            await viewModel.MarkRuntimeStartedAsync();
        }
        catch (Exception exception)
        {
            if (_exitRequested)
            {
                return;
            }

            MessageBox.Show(
                $"No se pudo iniciar Control PC.\n\n{exception.Message}",
                ProductInfo.DisplayName,
                MessageBoxButton.OK,
                MessageBoxImage.Error);
            RequestExit();
        }
    }

    internal void RequestExit()
    {
        if (_exitRequested)
        {
            return;
        }

        _exitRequested = true;
        _window?.AllowClose();
        Shutdown();
    }

    protected override void OnSessionEnding(SessionEndingCancelEventArgs e)
    {
        _window?.AllowClose();
        base.OnSessionEnding(e);
        RequestExit();
    }

    protected override void OnExit(ExitEventArgs e)
    {
        if (_runtime is not null)
        {
            _runtime.StatusChanged -= OnRuntimeStatusChangedForTray;
        }

        _tray?.Dispose();
        _tray = null;

        var viewModel = _viewModel;
        _viewModel = null;
        viewModel?.Dispose();

        var runtime = _runtime;
        _runtime = null;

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

        var singleInstance = _singleInstance;
        _singleInstance = null;
        singleInstance?.Dispose();

        base.OnExit(e);
    }

    private void OnRuntimeStatusChangedForTray(object? sender, EventArgs eventArgs)
    {
        var isRunning = _runtime?.IsApiRunning ?? false;

        if (Dispatcher.CheckAccess())
        {
            _tray?.UpdateApiStatus(isRunning);
        }
        else
        {
            Dispatcher.BeginInvoke(() => _tray?.UpdateApiStatus(isRunning));
        }
    }
}
