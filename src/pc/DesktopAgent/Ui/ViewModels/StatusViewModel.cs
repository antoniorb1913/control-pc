using ControlPc.DesktopAgent.Startup;
using ControlPc.DesktopAgent.Ui.Formatting;
using ControlPc.DesktopAgent.Ui.Services;

namespace ControlPc.DesktopAgent.Ui.ViewModels;

internal sealed class StatusViewModel : ObservableObject
{
    private readonly AgentRuntime _runtime;
    private readonly ISensorStatusService _sensorStatusService;
    private readonly IStartupRegistration _startupRegistration;
    private string _apiStateText = "Comprobando…";
    private string _apiDetailText = "Consultando el estado de la API local.";
    private string _networkSummaryText = "Sin datos de red.";
    private string _networkMessageText = string.Empty;
    private string _mdnsText = "Anuncio mDNS inactivo.";
    private string _warningText = string.Empty;
    private string _sensorConnectionText = "Comprobando…";
    private string _sensorSummaryText = string.Empty;
    private string _sensorWarningText = string.Empty;
    private string _sensorErrorText = string.Empty;
    private string _startupSettingErrorText = string.Empty;
    private bool _startWithWindows;
    private bool _isRefreshing;

    public StatusViewModel(
        AgentRuntime runtime,
        ISensorStatusService sensorStatusService,
        IStartupRegistration startupRegistration)
    {
        ArgumentNullException.ThrowIfNull(runtime);
        ArgumentNullException.ThrowIfNull(sensorStatusService);
        ArgumentNullException.ThrowIfNull(startupRegistration);

        _runtime = runtime;
        _sensorStatusService = sensorStatusService;
        _startupRegistration = startupRegistration;
        RefreshCommand = new AsyncCommand(RefreshAsync, HandleRefreshError);
        RefreshRuntimeState();
        RefreshStartupState();
    }

    public string ApiStateText
    {
        get => _apiStateText;
        private set => SetProperty(ref _apiStateText, value);
    }

    public string ApiDetailText
    {
        get => _apiDetailText;
        private set => SetProperty(ref _apiDetailText, value);
    }

    public string NetworkSummaryText
    {
        get => _networkSummaryText;
        private set => SetProperty(ref _networkSummaryText, value);
    }

    public string NetworkMessageText
    {
        get => _networkMessageText;
        private set => SetProperty(ref _networkMessageText, value);
    }

    public string MdnsText
    {
        get => _mdnsText;
        private set => SetProperty(ref _mdnsText, value);
    }

    public string WarningText
    {
        get => _warningText;
        private set => SetProperty(ref _warningText, value);
    }

    public string SensorConnectionText
    {
        get => _sensorConnectionText;
        private set => SetProperty(ref _sensorConnectionText, value);
    }

    public string SensorSummaryText
    {
        get => _sensorSummaryText;
        private set => SetProperty(ref _sensorSummaryText, value);
    }

    public string SensorWarningText
    {
        get => _sensorWarningText;
        private set => SetProperty(ref _sensorWarningText, value);
    }

    public string SensorErrorText
    {
        get => _sensorErrorText;
        private set => SetProperty(ref _sensorErrorText, value);
    }

    public bool IsRefreshing
    {
        get => _isRefreshing;
        private set => SetProperty(ref _isRefreshing, value);
    }

    public bool StartWithWindows
    {
        get => _startWithWindows;
        set
        {
            if (_startWithWindows == value)
            {
                return;
            }

            try
            {
                if (value)
                {
                    _startupRegistration.Enable();
                }
                else
                {
                    _startupRegistration.Disable();
                }
            }
            catch (Exception)
            {
                StartupSettingErrorText =
                    "No se pudo cambiar el inicio con Windows. Comprueba que la app puede escribir en el registro de tu usuario.";
                OnPropertyChanged();
                return;
            }

            _startWithWindows = value;
            StartupSettingErrorText = string.Empty;
            OnPropertyChanged();
        }
    }

    public string StartupSettingErrorText
    {
        get => _startupSettingErrorText;
        private set => SetProperty(ref _startupSettingErrorText, value);
    }

    public AsyncCommand RefreshCommand { get; }

    public async Task ActivateAsync()
    {
        RefreshRuntimeState();
        await QuerySensorStatusAsync().ConfigureAwait(true);
    }

    public void RefreshRuntimeState()
    {
        ApiStateText = _runtime.IsApiRunning ? "Activa" : "Detenida";
        ApiDetailText = _runtime.ApiBaseAddress is { } address
            ? $"HTTPS en {address}"
            : "No hay ninguna API escuchando.";

        var network = _runtime.Network;

        if (network is null)
        {
            NetworkSummaryText = "Sin datos de red.";
        }
        else if (network.CanExposeApi && network.Address is not null)
        {
            var interfaceName = string.IsNullOrWhiteSpace(network.InterfaceName)
                ? "interfaz sin nombre"
                : network.InterfaceName;
            NetworkSummaryText =
                $"Red {AgentFormatting.NetworkCategory(network.Category)} · {interfaceName} · {network.Address}";
        }
        else
        {
            NetworkSummaryText =
                $"Red {AgentFormatting.NetworkCategory(network.Category)} sin una interfaz utilizable.";
        }

        NetworkMessageText = network?.Message ?? string.Empty;
        MdnsText = _runtime.IsMdnsRunning
            ? "Anuncio mDNS activo."
            : _runtime.MdnsWarning ?? "Anuncio mDNS inactivo.";
        if (_runtime.ErrorMessage is { } errorMessage)
        {
            WarningText = errorMessage;
        }
        else if (!_runtime.IsApiRunning)
        {
            WarningText = "La API local está detenida.";
        }
        else if (_runtime.HistoryError is { } historyError)
        {
            WarningText = $"Historial: {historyError}";
        }
        else
        {
            WarningText = string.Empty;
        }
    }

    private async Task RefreshAsync()
    {
        RefreshRuntimeState();
        await QuerySensorStatusAsync().ConfigureAwait(true);
    }

    private async Task QuerySensorStatusAsync()
    {
        if (IsRefreshing)
        {
            return;
        }

        IsRefreshing = true;

        try
        {
            var result = await _sensorStatusService.GetStatusAsync(CancellationToken.None).ConfigureAwait(true);

            if (result.Status is null)
            {
                ApplySensorUnavailable(result.ErrorMessage ?? "El servicio de sensores no está disponible.");
                return;
            }

            ApplySensorStatus(result.Status);
        }
        catch (Exception)
        {
            ApplySensorUnavailable("No se pudo consultar el servicio de sensores.");
        }
        finally
        {
            IsRefreshing = false;
        }
    }

    private void ApplySensorStatus(ControlPc.Core.Sensors.SensorServiceStatus status)
    {
        SensorConnectionText = status.IsInitialized
            ? "Conectado"
            : "Conectado, esperando lecturas";
        SensorErrorText = string.Empty;

        var lines = new List<string>
        {
            $"Servicio: {status.ServiceName}",
            $"Fuente: {status.SourceName}",
            $"Sensores: {status.SensorCount}",
            $"Muestreo: {status.SampleIntervalMilliseconds} ms",
            $"Administrador: {(status.IsAdministrator ? "sí" : "no")}",
            status.IsPawnIoInstalled
                ? $"PawnIO: {status.PawnIoVersion ?? "instalado"}"
                : "PawnIO: no instalado",
            $"Última lectura correcta: {AgentFormatting.LocalTime(status.LastSuccessAtUtc)}"
        };

        if (!string.IsNullOrWhiteSpace(status.LastError))
        {
            lines.Add($"Último error: {status.LastError}");
        }

        SensorSummaryText = string.Join(Environment.NewLine, lines);

        var warnings = new List<string>(3);

        if (!status.IsAdministrator)
        {
            warnings.Add("El servicio no se ejecuta como administrador; faltarán sensores.");
        }

        if (!status.IsPawnIoInstalled)
        {
            warnings.Add("PawnIO no está instalado; faltarán lecturas de bajo nivel.");
        }

        if (!status.IsInitialized)
        {
            warnings.Add("El servicio aún no ha completado una lectura.");
        }

        SensorWarningText = string.Join(Environment.NewLine, warnings);
    }

    private void ApplySensorUnavailable(string message)
    {
        SensorConnectionText = "No disponible";
        SensorSummaryText = string.Empty;
        SensorWarningText = string.Empty;
        SensorErrorText = message;
    }

    private void RefreshStartupState()
    {
        try
        {
            _startWithWindows = _startupRegistration.IsEnabled;
        }
        catch (Exception)
        {
            StartupSettingErrorText =
                "No se pudo comprobar si Control PC está configurado para iniciar con Windows.";
        }
    }

    private void HandleRefreshError(Exception _)
    {
        ApplySensorUnavailable("No se pudo consultar el servicio de sensores.");
        IsRefreshing = false;
    }
}
