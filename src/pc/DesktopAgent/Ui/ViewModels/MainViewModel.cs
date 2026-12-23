using System.Windows.Input;
using System.Windows.Threading;
using ControlPc.DesktopAgent.Startup;
using ControlPc.DesktopAgent.Ui.Services;

namespace ControlPc.DesktopAgent.Ui.ViewModels;

internal sealed class MainViewModel : ObservableObject, IDisposable
{
    private readonly AgentRuntime _runtime;
    private readonly Dispatcher _dispatcher;
    private readonly SemaphoreSlim _navigationGate = new(1, 1);
    private MainPage _currentPage = MainPage.Status;
    private MainPage? _activePage;
    private bool _isReady;
    private bool _isInitializing = true;
    private bool _showStartupOverlay = true;
    private string _startupMessage = "Iniciando el agente local…";
    private bool _disposed;

    public MainViewModel(
        AgentRuntime runtime,
        IDialogService dialogService,
        ISensorStatusService sensorStatusService,
        IFolderPicker folderPicker,
        IStartupRegistration startupRegistration)
    {
        ArgumentNullException.ThrowIfNull(runtime);
        ArgumentNullException.ThrowIfNull(dialogService);
        ArgumentNullException.ThrowIfNull(sensorStatusService);
        ArgumentNullException.ThrowIfNull(folderPicker);
        ArgumentNullException.ThrowIfNull(startupRegistration);

        _runtime = runtime;
        _dispatcher = Dispatcher.CurrentDispatcher;

        Status = new StatusViewModel(runtime, sensorStatusService, startupRegistration);
        Pairing = new PairingViewModel(runtime);
        Devices = new DevicesViewModel(runtime, dialogService);
        Network = new NetworkViewModel(runtime, dialogService);
        Files = new FilesViewModel(runtime, dialogService, folderPicker);
        Cleanup = new CleanupViewModel(runtime, dialogService);
        OpenPairingCommand = new RelayCommand(() => PageRequested?.Invoke(MainPage.Pairing));

        _runtime.StatusChanged += OnRuntimeStatusChanged;
    }

    public StatusViewModel Status { get; }

    public PairingViewModel Pairing { get; }

    public DevicesViewModel Devices { get; }

    public NetworkViewModel Network { get; }

    public FilesViewModel Files { get; }

    public CleanupViewModel Cleanup { get; }

    public bool IsReady
    {
        get => _isReady;
        private set => SetProperty(ref _isReady, value);
    }

    public bool IsInitializing
    {
        get => _isInitializing;
        private set => SetProperty(ref _isInitializing, value);
    }

    public bool ShowStartupOverlay
    {
        get => _showStartupOverlay;
        private set => SetProperty(ref _showStartupOverlay, value);
    }

    public string StartupMessage
    {
        get => _startupMessage;
        private set => SetProperty(ref _startupMessage, value);
    }

    public MainPage CurrentPage => _currentPage;

    public event Action<MainPage>? PageRequested;

    public ICommand OpenPairingCommand { get; }

    public async Task MarkRuntimeStartedAsync()
    {
        IsReady = true;
        IsInitializing = false;
        ShowStartupOverlay = false;
        Status.RefreshRuntimeState();
        Network.RefreshRuntimeState();
        Pairing.RefreshRuntimeState();

        await _navigationGate.WaitAsync().ConfigureAwait(true);

        try
        {
            _activePage = _currentPage;
            await ActivatePageAsync(_currentPage).ConfigureAwait(true);
        }
        finally
        {
            _navigationGate.Release();
        }
    }

    public void MarkRuntimeStartFailed(string message)
    {
        IsReady = false;
        IsInitializing = false;
        ShowStartupOverlay = true;
        StartupMessage =
            $"No se pudo iniciar el agente local.\n\n{message}\n\nCierra la aplicación y vuelve a intentarlo.";
    }

    public async Task SelectPageAsync(int index)
    {
        if (!Enum.IsDefined(typeof(MainPage), index))
        {
            return;
        }

        var page = (MainPage)index;

        await _navigationGate.WaitAsync().ConfigureAwait(true);

        try
        {
            if (_currentPage == page && _activePage == page)
            {
                return;
            }

            _currentPage = page;

            if (!IsReady)
            {
                return;
            }

            if (_activePage == MainPage.Pairing && page != MainPage.Pairing)
            {
                await Pairing.DeactivateAsync().ConfigureAwait(true);
            }

            _activePage = page;
            await ActivatePageAsync(page).ConfigureAwait(true);
        }
        finally
        {
            _navigationGate.Release();
        }
    }

    public async Task OnWindowHiddenAsync()
    {
        await _navigationGate.WaitAsync().ConfigureAwait(true);

        try
        {
            await Pairing.DeactivateAsync().ConfigureAwait(true);
        }
        finally
        {
            _navigationGate.Release();
        }
    }

    public async Task OnWindowShownAsync()
    {
        if (!IsReady)
        {
            return;
        }

        await _navigationGate.WaitAsync().ConfigureAwait(true);

        try
        {
            if (_activePage == MainPage.Pairing)
            {
                await Pairing.ActivateAsync().ConfigureAwait(true);
            }
        }
        finally
        {
            _navigationGate.Release();
        }
    }

    public void Dispose()
    {
        if (_disposed)
        {
            return;
        }

        _disposed = true;
        _runtime.StatusChanged -= OnRuntimeStatusChanged;
        Pairing.Dispose();
    }

    private async Task ActivatePageAsync(MainPage page)
    {
        switch (page)
        {
            case MainPage.Status:
                await Status.ActivateAsync().ConfigureAwait(true);
                break;
            case MainPage.Pairing:
                await Pairing.ActivateAsync().ConfigureAwait(true);
                break;
            case MainPage.Devices:
                await Devices.ActivateAsync().ConfigureAwait(true);
                break;
            case MainPage.Network:
                await Network.ActivateAsync().ConfigureAwait(true);
                break;
            case MainPage.Files:
                await Files.ActivateAsync().ConfigureAwait(true);
                break;
            case MainPage.Cleanup:
                await Cleanup.ActivateAsync().ConfigureAwait(true);
                break;
        }
    }

    private void OnRuntimeStatusChanged(object? sender, EventArgs eventArgs)
    {
        if (_disposed)
        {
            return;
        }

        if (_dispatcher.CheckAccess())
        {
            RefreshRuntimeViews();
        }
        else
        {
            _dispatcher.BeginInvoke(RefreshRuntimeViews);
        }
    }

    private void RefreshRuntimeViews()
    {
        if (_disposed)
        {
            return;
        }

        Status.RefreshRuntimeState();
        Network.RefreshRuntimeState();
        Pairing.RefreshRuntimeState();
    }
}
