using System.Globalization;
using System.Windows.Media;
using System.Windows.Threading;
using ControlPc.DesktopAgent.Devices;
using ControlPc.DesktopAgent.Pairing;
using ControlPc.DesktopAgent.Ui.Services;

namespace ControlPc.DesktopAgent.Ui.ViewModels;

internal sealed class PairingViewModel : ObservableObject, IDisposable
{
    private readonly AgentRuntime _runtime;
    private readonly DispatcherTimer _expiryTimer;
    private readonly HashSet<string> _baselineDeviceIds = new(StringComparer.Ordinal);

    private bool _allowMonitor = true;
    private bool _allowFiles = true;
    private bool _allowCleanup = true;
    private bool _isPageActive;
    private bool _isBusy;
    private bool _isCheckingDevices;
    private bool _disposed;
    private int _generation;
    private PairingStartResult? _session;
    private Geometry? _qrGeometry;
    private string _countdownText = string.Empty;
    private string _errorMessage = string.Empty;
    private string _statusMessage = string.Empty;
    private string _pollingWarning = string.Empty;
    private string _runtimeWarning = string.Empty;

    public PairingViewModel(AgentRuntime runtime)
    {
        ArgumentNullException.ThrowIfNull(runtime);

        _runtime = runtime;
        _expiryTimer = new DispatcherTimer(DispatcherPriority.Background)
        {
            Interval = TimeSpan.FromSeconds(1)
        };
        _expiryTimer.Tick += OnExpiryTimerTick;

        GenerateCommand = new AsyncCommand(GenerateAsync, HandleCommandError, CanGenerate);
        CancelCommand = new AsyncCommand(CancelAsync, HandleCommandError, () => IsPairingActive && !IsBusy);
        RefreshRuntimeState();
    }

    public bool AllowMonitor
    {
        get => _allowMonitor;
        set => SetPermission(ref _allowMonitor, value);
    }

    public bool AllowFiles
    {
        get => _allowFiles;
        set => SetPermission(ref _allowFiles, value);
    }

    public bool AllowCleanup
    {
        get => _allowCleanup;
        set => SetPermission(ref _allowCleanup, value);
    }

    public DevicePermissions SelectedPermissions => (_allowMonitor ? DevicePermissions.Monitor : DevicePermissions.None)
        | (_allowFiles ? DevicePermissions.Files : DevicePermissions.None)
        | (_allowCleanup ? DevicePermissions.Cleanup : DevicePermissions.None);

    public bool IsPairingActive => _session is not null;

    public bool HasQr => _qrGeometry is not null;

    public bool ShowQrPlaceholder => !HasQr;

    public bool IsBusy
    {
        get => _isBusy;
        private set
        {
            if (SetProperty(ref _isBusy, value))
            {
                OnPropertyChanged(nameof(CanEditPermissions));
                OnPropertyChanged(nameof(PlaceholderText));
                RaiseCommandStates();
            }
        }
    }

    public bool CanEditPermissions => !_isBusy && !IsPairingActive;

    public Geometry? QrGeometry
    {
        get => _qrGeometry;
        private set
        {
            if (SetProperty(ref _qrGeometry, value))
            {
                OnPropertyChanged(nameof(HasQr));
                OnPropertyChanged(nameof(ShowQrPlaceholder));
            }
        }
    }

    public string CountdownText
    {
        get => _countdownText;
        private set => SetProperty(ref _countdownText, value);
    }

    public string PlaceholderText
    {
        get
        {
            if (_isBusy)
            {
                return "Procesando…";
            }

            return _runtime.IsApiRunning
                ? "Pulsa «Generar código QR» para emparejar un móvil."
                : "La API local no está activa.";
        }
    }

    public string ErrorMessage
    {
        get => _errorMessage;
        private set => SetProperty(ref _errorMessage, value);
    }

    public string StatusMessage
    {
        get => _statusMessage;
        private set => SetProperty(ref _statusMessage, value);
    }

    public string PollingWarning
    {
        get => _pollingWarning;
        private set => SetProperty(ref _pollingWarning, value);
    }

    public string RuntimeWarning
    {
        get => _runtimeWarning;
        private set => SetProperty(ref _runtimeWarning, value);
    }

    public string PermissionHint => SelectedPermissions == DevicePermissions.None
        ? "Selecciona al menos un permiso."
        : string.Empty;

    public AsyncCommand GenerateCommand { get; }

    public AsyncCommand CancelCommand { get; }

    public Task ActivateAsync()
    {
        _isPageActive = true;
        RefreshRuntimeState();
        return Task.CompletedTask;
    }

    public async Task DeactivateAsync()
    {
        _isPageActive = false;
        _generation++;
        _expiryTimer.Stop();
        _session = null;
        QrGeometry = null;
        CountdownText = string.Empty;
        ErrorMessage = string.Empty;
        StatusMessage = string.Empty;
        PollingWarning = string.Empty;
        RaiseSessionStateChanged();

        try
        {
            await _runtime.CancelPairingAsync(CancellationToken.None).ConfigureAwait(true);
        }
        catch (Exception)
        {
            ErrorMessage = "No se pudo cerrar la sesión de emparejamiento del PC.";
        }
    }

    public void RefreshRuntimeState()
    {
        if (_runtime.IsApiRunning)
        {
            RuntimeWarning = string.Empty;
        }
        else
        {
            RuntimeWarning = _runtime.ErrorMessage
                ?? "La API local no está activa. Comprueba la red privada y el firewall.";

            if (_session is not null)
            {
                InvalidateSessionUi("La API local se ha detenido; el emparejamiento se ha cancelado.");
            }
        }

        OnPropertyChanged(nameof(PlaceholderText));
        RaiseCommandStates();
    }

    public void Dispose()
    {
        if (_disposed)
        {
            return;
        }

        _disposed = true;
        _expiryTimer.Stop();
        _expiryTimer.Tick -= OnExpiryTimerTick;
    }

    private bool CanGenerate()
    {
        return _isPageActive
            && !_isBusy
            && !IsPairingActive
            && _runtime.IsApiRunning
            && SelectedPermissions != DevicePermissions.None;
    }

    private async Task GenerateAsync()
    {
        if (!_isPageActive || _isBusy)
        {
            return;
        }

        var permissions = SelectedPermissions;

        if (permissions == DevicePermissions.None)
        {
            ErrorMessage = "Selecciona al menos un permiso.";
            return;
        }

        _generation++;
        var generation = _generation;
        _expiryTimer.Stop();
        _session = null;
        QrGeometry = null;
        CountdownText = string.Empty;
        ErrorMessage = string.Empty;
        StatusMessage = string.Empty;
        PollingWarning = string.Empty;
        IsBusy = true;
        RaiseSessionStateChanged();

        PairingStartResult? startResult = null;

        try
        {
            var devices = await _runtime.ListDevicesAsync(CancellationToken.None).ConfigureAwait(true);
            var baseline = devices.Select(device => device.Id).ToHashSet(StringComparer.Ordinal);

            if (!_isPageActive || generation != _generation)
            {
                return;
            }

            startResult = await _runtime.BeginPairingAsync(permissions, CancellationToken.None).ConfigureAwait(true);

            if (!_isPageActive || generation != _generation)
            {
                await TryCancelRuntimeSessionAsync().ConfigureAwait(true);
                return;
            }

            _baselineDeviceIds.Clear();

            foreach (var deviceId in baseline)
            {
                _baselineDeviceIds.Add(deviceId);
            }

            _session = startResult;
            QrGeometry = QrCodeService.CreateGeometry(startResult.QrPayloadJson);
            CountdownText = FormatRemaining(startResult.ExpiresAtUtc - DateTimeOffset.UtcNow);
            _expiryTimer.Start();
        }
        catch (Exception)
        {
            if (startResult is not null)
            {
                await TryCancelRuntimeSessionAsync().ConfigureAwait(true);
            }

            _session = null;
            QrGeometry = null;
            _expiryTimer.Stop();
            CountdownText = string.Empty;
            ErrorMessage = "No se pudo generar el código QR. Comprueba que la API local siga activa.";
        }
        finally
        {
            IsBusy = false;
            RaiseSessionStateChanged();
        }
    }

    private async Task CancelAsync()
    {
        if (_session is null || _isBusy)
        {
            return;
        }

        _generation++;
        var generation = _generation;
        _expiryTimer.Stop();
        _session = null;
        QrGeometry = null;
        CountdownText = string.Empty;
        PollingWarning = string.Empty;
        ErrorMessage = string.Empty;
        IsBusy = true;
        RaiseSessionStateChanged();

        try
        {
            await _runtime.CancelPairingAsync(CancellationToken.None).ConfigureAwait(true);
            if (_isPageActive && generation == _generation)
            {
                StatusMessage = "Emparejamiento cancelado.";
            }
        }
        catch (Exception)
        {
            if (_isPageActive && generation == _generation)
            {
                ErrorMessage = "No se pudo cancelar el emparejamiento en el PC.";
            }
        }
        finally
        {
            IsBusy = false;
            RaiseSessionStateChanged();
        }
    }

    private async Task OnExpiryTimerTickAsync()
    {
        if (!_isPageActive || _session is null || _isCheckingDevices)
        {
            return;
        }

        var session = _session;
        var generation = _generation;
        var remaining = session.ExpiresAtUtc - DateTimeOffset.UtcNow;

        if (remaining <= TimeSpan.Zero)
        {
            await ExpireAsync().ConfigureAwait(true);
            return;
        }

        CountdownText = FormatRemaining(remaining);
        _isCheckingDevices = true;

        try
        {
            var devices = await _runtime.ListDevicesAsync(CancellationToken.None).ConfigureAwait(true);

            if (!_isPageActive || generation != _generation || _session is null)
            {
                return;
            }

            var completedDevice = devices.FirstOrDefault(device => !_baselineDeviceIds.Contains(device.Id));

            if (completedDevice is not null)
            {
                _expiryTimer.Stop();
                _generation++;
                _session = null;
                QrGeometry = null;
                CountdownText = string.Empty;
                PollingWarning = string.Empty;
                ErrorMessage = string.Empty;
                StatusMessage = $"Dispositivo emparejado: {completedDevice.Name}. Ya aparece en la lista de dispositivos.";
                RaiseSessionStateChanged();
                return;
            }

            PollingWarning = string.Empty;
        }
        catch (Exception)
        {
            if (_isPageActive && generation == _generation)
            {
                PollingWarning = "No se pudo comprobar si el móvil terminó de emparejarse.";
            }
        }
        finally
        {
            _isCheckingDevices = false;
        }
    }

    private async Task ExpireAsync()
    {
        _generation++;
        var generation = _generation;
        _expiryTimer.Stop();
        _session = null;
        QrGeometry = null;
        CountdownText = string.Empty;
        PollingWarning = string.Empty;
        ErrorMessage = "El código ha caducado. Genera uno nuevo para continuar.";
        RaiseSessionStateChanged();

        try
        {
            await _runtime.CancelPairingAsync(CancellationToken.None).ConfigureAwait(true);
        }
        catch (Exception)
        {
            if (_isPageActive && generation == _generation)
            {
                ErrorMessage = "El código ha caducado y no se pudo cerrar la sesión del PC.";
            }
        }
    }

    private async void OnExpiryTimerTick(object? sender, EventArgs eventArgs)
    {
        try
        {
            await OnExpiryTimerTickAsync().ConfigureAwait(true);
        }
        catch (Exception)
        {
            if (_isPageActive)
            {
                ErrorMessage = "No se pudo actualizar el estado del emparejamiento.";
            }
        }
    }

    private async Task TryCancelRuntimeSessionAsync()
    {
        try
        {
            await _runtime.CancelPairingAsync(CancellationToken.None).ConfigureAwait(true);
        }
        catch (Exception)
        {
            ErrorMessage = "No se pudo cerrar la sesión de emparejamiento del PC.";
        }
    }

    private void InvalidateSessionUi(string message)
    {
        _generation++;
        _expiryTimer.Stop();
        _session = null;
        QrGeometry = null;
        CountdownText = string.Empty;
        PollingWarning = string.Empty;
        StatusMessage = string.Empty;
        ErrorMessage = message;
        RaiseSessionStateChanged();
    }

    private void SetPermission(ref bool field, bool value, [System.Runtime.CompilerServices.CallerMemberName] string? propertyName = null)
    {
        if (!SetProperty(ref field, value, propertyName))
        {
            return;
        }

        OnPropertyChanged(nameof(SelectedPermissions));
        OnPropertyChanged(nameof(PermissionHint));
        RaiseCommandStates();
    }

    private void RaiseSessionStateChanged()
    {
        OnPropertyChanged(nameof(IsPairingActive));
        OnPropertyChanged(nameof(HasQr));
        OnPropertyChanged(nameof(ShowQrPlaceholder));
        OnPropertyChanged(nameof(CanEditPermissions));
        OnPropertyChanged(nameof(PermissionHint));
        OnPropertyChanged(nameof(PlaceholderText));
        RaiseCommandStates();
    }

    private void RaiseCommandStates()
    {
        GenerateCommand?.RaiseCanExecuteChanged();
        CancelCommand?.RaiseCanExecuteChanged();
    }

    private void HandleCommandError(Exception _)
    {
        ErrorMessage = "No se pudo completar la operación de emparejamiento.";
        IsBusy = false;
    }

    private static string FormatRemaining(TimeSpan remaining)
    {
        if (remaining < TimeSpan.Zero)
        {
            remaining = TimeSpan.Zero;
        }

        var totalSeconds = (int)Math.Ceiling(remaining.TotalSeconds);
        return TimeSpan.FromSeconds(totalSeconds).ToString(@"mm\:ss", CultureInfo.InvariantCulture);
    }
}
