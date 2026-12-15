using System.Collections.ObjectModel;
using ControlPc.DesktopAgent.Devices;
using ControlPc.DesktopAgent.Ui.Formatting;
using ControlPc.DesktopAgent.Ui.Services;

namespace ControlPc.DesktopAgent.Ui.ViewModels;

internal sealed class DevicesViewModel : ObservableObject
{
    private readonly AgentRuntime _runtime;
    private readonly IDialogService _dialogs;
    private string _actionErrorText = string.Empty;
    private string _actionMessageText = string.Empty;
    private bool _isLoading;
    private bool _isEmpty;

    public DevicesViewModel(AgentRuntime runtime, IDialogService dialogs)
    {
        ArgumentNullException.ThrowIfNull(runtime);
        ArgumentNullException.ThrowIfNull(dialogs);

        _runtime = runtime;
        _dialogs = dialogs;
        Devices = new ObservableCollection<DeviceItemViewModel>();
        RefreshCommand = new AsyncCommand(RefreshCommandAsync, HandleActionError);
    }

    public ObservableCollection<DeviceItemViewModel> Devices { get; }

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

    public bool IsLoading
    {
        get => _isLoading;
        private set => SetProperty(ref _isLoading, value);
    }

    public bool IsEmpty
    {
        get => _isEmpty;
        private set => SetProperty(ref _isEmpty, value);
    }

    public AsyncCommand RefreshCommand { get; }

    public async Task ActivateAsync()
    {
        ActionErrorText = string.Empty;
        ActionMessageText = string.Empty;
        await RefreshDevicesAsync().ConfigureAwait(true);
    }

    private async Task RefreshCommandAsync()
    {
        ActionErrorText = string.Empty;
        ActionMessageText = string.Empty;
        await RefreshDevicesAsync().ConfigureAwait(true);
    }

    private async Task RefreshDevicesAsync()
    {
        if (IsLoading)
        {
            return;
        }

        IsLoading = true;
        IsEmpty = false;

        try
        {
            var devices = await _runtime.ListDevicesAsync(CancellationToken.None).ConfigureAwait(true);
            Devices.Clear();

            foreach (var device in devices)
            {
                Devices.Add(new DeviceItemViewModel(device, RevokeDeviceAsync, HandleItemError));
            }

            IsEmpty = Devices.Count == 0;
        }
        catch (Exception)
        {
            ActionErrorText = "No se pudieron cargar los dispositivos emparejados.";
        }
        finally
        {
            IsLoading = false;
        }
    }

    private async Task RevokeDeviceAsync(DeviceItemViewModel item)
    {
        var confirmed = _dialogs.Confirm(
            "Revocar dispositivo",
            $"¿Quieres revocar «{item.Name}»?\n\nEl móvil perderá el acceso hasta que se vuelva a emparejar. Esta acción no se puede deshacer.");

        if (!confirmed)
        {
            return;
        }

        ActionErrorText = string.Empty;
        ActionMessageText = string.Empty;

        var revoked = await _runtime.RevokeDeviceAsync(item.Id, CancellationToken.None).ConfigureAwait(true);

        if (revoked)
        {
            ActionMessageText = $"Dispositivo «{item.Name}» revocado.";
        }
        else
        {
            ActionErrorText = "Ese dispositivo ya estaba revocado.";
        }

        await RefreshDevicesAsync().ConfigureAwait(true);
    }

    private void HandleItemError(Exception _)
    {
        ActionErrorText = "No se pudo revocar el dispositivo. Vuelve a intentarlo.";
        IsLoading = false;
    }

    private void HandleActionError(Exception _)
    {
        ActionErrorText = "No se pudieron actualizar los dispositivos.";
        IsLoading = false;
    }
}

internal sealed class DeviceItemViewModel
{
    public DeviceItemViewModel(
        DeviceRecord record,
        Func<DeviceItemViewModel, Task> revokeAsync,
        Action<Exception> onError)
    {
        ArgumentNullException.ThrowIfNull(record);
        ArgumentNullException.ThrowIfNull(revokeAsync);
        ArgumentNullException.ThrowIfNull(onError);

        Id = record.Id;
        Name = record.Name;
        PermissionsText = AgentFormatting.Permissions(record.Permissions);
        CreatedText = $"Emparejado el {AgentFormatting.LocalDateTime(record.CreatedAtUtc)}";
        IsActive = record.RevokedAtUtc is null;
        StatusText = IsActive ? "Activo" : "Revocado";
        RevokedText = record.RevokedAtUtc is { } revokedAtUtc
            ? $"Revocado el {AgentFormatting.LocalDateTime(revokedAtUtc)}"
            : string.Empty;
        RevokeCommand = new AsyncCommand(() => revokeAsync(this), onError, () => IsActive);
    }

    public string Id { get; }

    public string Name { get; }

    public string PermissionsText { get; }

    public string CreatedText { get; }

    public string RevokedText { get; }

    public string StatusText { get; }

    public bool IsActive { get; }

    public AsyncCommand RevokeCommand { get; }
}
