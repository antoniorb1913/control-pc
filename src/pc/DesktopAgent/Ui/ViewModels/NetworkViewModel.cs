using ControlPc.DesktopAgent.Ui.Formatting;
using ControlPc.DesktopAgent.Ui.Services;

namespace ControlPc.DesktopAgent.Ui.ViewModels;

internal sealed class NetworkViewModel : ObservableObject
{
    private readonly AgentRuntime _runtime;
    private readonly IDialogService _dialogs;
    private string _networkStateText = "Sin datos de red.";
    private string _interfaceText = "—";
    private string _addressText = "—";
    private string _profileText = "—";
    private string _firewallText = "—";
    private string _apiStateText = "Comprobando…";
    private string _apiDetailText = string.Empty;
    private string _mdnsText = string.Empty;
    private string _certificateFingerprintText = "No hay ningún certificado cargado.";
    private string _certificateExpiryText = string.Empty;
    private string _warningText = string.Empty;
    private string _actionErrorText = string.Empty;
    private string _actionMessageText = string.Empty;
    private bool _isRefreshing;

    public NetworkViewModel(AgentRuntime runtime, IDialogService dialogs)
    {
        ArgumentNullException.ThrowIfNull(runtime);
        ArgumentNullException.ThrowIfNull(dialogs);

        _runtime = runtime;
        _dialogs = dialogs;
        RefreshCommand = new AsyncCommand(RefreshNetworkAsync, HandleActionError, () => !IsRefreshing);
        RotateCertificateCommand = new AsyncCommand(RotateCertificateAsync, HandleActionError, () => !IsRefreshing);
        RefreshRuntimeState();
    }

    public string NetworkStateText
    {
        get => _networkStateText;
        private set => SetProperty(ref _networkStateText, value);
    }

    public string InterfaceText
    {
        get => _interfaceText;
        private set => SetProperty(ref _interfaceText, value);
    }

    public string AddressText
    {
        get => _addressText;
        private set => SetProperty(ref _addressText, value);
    }

    public string ProfileText
    {
        get => _profileText;
        private set => SetProperty(ref _profileText, value);
    }

    public string FirewallText
    {
        get => _firewallText;
        private set => SetProperty(ref _firewallText, value);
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

    public string MdnsText
    {
        get => _mdnsText;
        private set => SetProperty(ref _mdnsText, value);
    }

    public string CertificateFingerprintText
    {
        get => _certificateFingerprintText;
        private set => SetProperty(ref _certificateFingerprintText, value);
    }

    public string CertificateExpiryText
    {
        get => _certificateExpiryText;
        private set => SetProperty(ref _certificateExpiryText, value);
    }

    public string WarningText
    {
        get => _warningText;
        private set => SetProperty(ref _warningText, value);
    }

    public string ActionErrorText
    {
        get => _actionErrorText;
        private set => SetProperty(ref _actionErrorText, value);
    }

    public string ActionMessageText
    {
        get => _actionMessageText;
        private set => SetProperty(ref _actionMessageText, value);
    }

    public bool IsRefreshing
    {
        get => _isRefreshing;
        private set
        {
            if (SetProperty(ref _isRefreshing, value))
            {
                RefreshCommand.RaiseCanExecuteChanged();
                RotateCertificateCommand.RaiseCanExecuteChanged();
            }
        }
    }

    public AsyncCommand RefreshCommand { get; }

    public AsyncCommand RotateCertificateCommand { get; }

    public Task ActivateAsync()
    {
        ActionErrorText = string.Empty;
        ActionMessageText = string.Empty;
        RefreshRuntimeState();
        return Task.CompletedTask;
    }

    public void RefreshRuntimeState()
    {
        var network = _runtime.Network;

        if (network is null)
        {
            NetworkStateText = "Sin datos de red.";
            InterfaceText = "—";
            AddressText = "—";
            ProfileText = "—";
            FirewallText = "—";
        }
        else
        {
            NetworkStateText = network.CanExposeApi
                ? "Red privada utilizable. La API escucha solo en esta interfaz."
                : "La red actual no cumple los requisitos para exponer la API.";
            InterfaceText = string.IsNullOrWhiteSpace(network.InterfaceName) ? "—" : network.InterfaceName;
            AddressText = network.Address?.ToString() ?? "—";
            ProfileText = AgentFormatting.NetworkCategory(network.Category);
            FirewallText = network.FirewallEnabled ? "Activado" : "Desactivado o no verificable";
        }

        ApiStateText = _runtime.IsApiRunning ? "Activa" : "Detenida";
        ApiDetailText = _runtime.ApiBaseAddress is { } address
            ? $"HTTPS en {address}"
            : "No hay ninguna API escuchando.";
        MdnsText = _runtime.IsMdnsRunning
            ? "Anuncio mDNS activo."
            : _runtime.MdnsWarning ?? "Anuncio mDNS inactivo.";
        CertificateFingerprintText = _runtime.CertificateFingerprint ?? "No hay ningún certificado cargado.";
        CertificateExpiryText = _runtime.CertificateNotAfterUtc is { } notAfter
            ? $"Caduca el {AgentFormatting.LocalDateTime(notAfter)}"
            : string.Empty;
        WarningText = _runtime.ErrorMessage
            ?? (_runtime.IsApiRunning ? string.Empty : "La API local está detenida.");
    }

    private async Task RefreshNetworkAsync()
    {
        ActionErrorText = string.Empty;
        ActionMessageText = string.Empty;
        IsRefreshing = true;

        try
        {
            await _runtime.RefreshNetworkAsync(CancellationToken.None).ConfigureAwait(true);
            RefreshRuntimeState();
            ActionMessageText = _runtime.IsApiRunning
                ? "Red comprobada. La API local está activa."
                : "Red comprobada. La API local no está expuesta.";
        }
        catch (Exception)
        {
            ActionErrorText = "No se pudo comprobar la red. Vuelve a intentarlo.";
            RefreshRuntimeState();
        }
        finally
        {
            IsRefreshing = false;
        }
    }

    private async Task RotateCertificateAsync()
    {
        var confirmed = _dialogs.Confirm(
            "Regenerar certificado TLS",
            "Se revocarán todos los dispositivos emparejados y la huella del certificado cambiará. Todos los móviles tendrán que emparejarse de nuevo.\n\n¿Quieres continuar?");

        if (!confirmed)
        {
            return;
        }

        ActionErrorText = string.Empty;
        ActionMessageText = string.Empty;
        IsRefreshing = true;

        try
        {
            await _runtime.RotateCertificateAsync(CancellationToken.None).ConfigureAwait(true);
            RefreshRuntimeState();
            ActionMessageText = _runtime.CertificateFingerprint is null
                ? "Se ha retirado el certificado anterior. Se generará uno nuevo cuando la red privada esté disponible."
                : "Certificado regenerado. Los dispositivos anteriores se han revocado.";
        }
        catch (Exception)
        {
            ActionErrorText = "No se pudo regenerar el certificado. Comprueba la red y vuelve a intentarlo.";
            RefreshRuntimeState();
        }
        finally
        {
            IsRefreshing = false;
        }
    }

    private void HandleActionError(Exception _)
    {
        ActionErrorText = "La operación no se pudo completar. Vuelve a intentarlo.";
        IsRefreshing = false;
        RefreshRuntimeState();
    }
}
