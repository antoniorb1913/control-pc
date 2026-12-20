using System.Collections.ObjectModel;
using ControlPc.DesktopAgent.Files;
using ControlPc.DesktopAgent.Ui.Services;

namespace ControlPc.DesktopAgent.Ui.ViewModels;

internal sealed class FilesViewModel : ObservableObject
{
    private readonly AgentRuntime _runtime;
    private readonly IDialogService _dialogs;
    private readonly IFolderPicker _folderPicker;
    private string _actionErrorText = string.Empty;
    private string _actionMessageText = string.Empty;
    private bool _isLoading;
    private bool _isEmpty;

    public FilesViewModel(
        AgentRuntime runtime,
        IDialogService dialogs,
        IFolderPicker folderPicker)
    {
        ArgumentNullException.ThrowIfNull(runtime);
        ArgumentNullException.ThrowIfNull(dialogs);
        ArgumentNullException.ThrowIfNull(folderPicker);

        _runtime = runtime;
        _dialogs = dialogs;
        _folderPicker = folderPicker;
        Roots = new ObservableCollection<AuthorizedRootItemViewModel>();
        AddRootCommand = new AsyncCommand(AddRootAsync, HandleAddError);
        RefreshCommand = new AsyncCommand(RefreshCommandAsync, HandleRefreshError);
    }

    public ObservableCollection<AuthorizedRootItemViewModel> Roots { get; }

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

    public AsyncCommand AddRootCommand { get; }

    public AsyncCommand RefreshCommand { get; }

    public async Task ActivateAsync()
    {
        ActionErrorText = string.Empty;
        ActionMessageText = string.Empty;
        await LoadRootsAsync().ConfigureAwait(true);
    }

    private async Task AddRootAsync()
    {
        ActionErrorText = string.Empty;
        ActionMessageText = string.Empty;
        var selectedPath = _folderPicker.PickFolder();

        if (string.IsNullOrWhiteSpace(selectedPath))
        {
            return;
        }

        var heading = AuthorizedPathResolver.IsDriveRoot(selectedPath)
            ? "Vas a autorizar una unidad completa:"
            : "Vas a autorizar esta carpeta:";
        var confirmed = _dialogs.Confirm(
            "Autorizar carpeta",
            $"{heading}\n\n{selectedPath}\n\nLos móviles emparejados con permiso de archivos podrán ver, descargar, subir y enviar a la papelera archivos de esa ubicación. ¿Quieres autorizarla?");

        if (!confirmed)
        {
            return;
        }

        try
        {
            var root = await _runtime.AddFileRootAsync(selectedPath, CancellationToken.None).ConfigureAwait(true);
            ActionMessageText = $"Carpeta «{root.Name}» autorizada.";
        }
        catch (FileOperationException exception)
        {
            ActionErrorText = exception.Message;
            return;
        }

        await LoadRootsAsync().ConfigureAwait(true);
    }

    private async Task RefreshCommandAsync()
    {
        ActionErrorText = string.Empty;
        ActionMessageText = string.Empty;
        await LoadRootsAsync().ConfigureAwait(true);
    }

    private async Task LoadRootsAsync()
    {
        if (IsLoading)
        {
            return;
        }

        IsLoading = true;
        IsEmpty = false;

        try
        {
            var roots = await _runtime.ListFileRootsAsync(CancellationToken.None).ConfigureAwait(true);
            Roots.Clear();

            foreach (var root in roots)
            {
                Roots.Add(new AuthorizedRootItemViewModel(root, RemoveRootAsync, HandleRemoveError));
            }

            IsEmpty = Roots.Count == 0;
        }
        catch (Exception)
        {
            ActionErrorText = "No se pudieron cargar las carpetas autorizadas.";
        }
        finally
        {
            IsLoading = false;
        }
    }

    private async Task RemoveRootAsync(AuthorizedRootItemViewModel item)
    {
        var confirmed = _dialogs.Confirm(
            "Quitar carpeta autorizada",
            $"¿Quieres dejar de autorizar «{item.Name}»?\n\n{item.Path}\n\nLos móviles perderán el acceso a esa carpeta y las transferencias en curso podrían fallar.");

        if (!confirmed)
        {
            return;
        }

        ActionErrorText = string.Empty;
        ActionMessageText = string.Empty;
        var removed = await _runtime.RemoveFileRootAsync(item.Id, CancellationToken.None).ConfigureAwait(true);

        if (removed)
        {
            ActionMessageText = $"Carpeta «{item.Name}» quitada.";
        }
        else
        {
            ActionErrorText = "Esa carpeta ya no estaba autorizada.";
        }

        await LoadRootsAsync().ConfigureAwait(true);
    }

    private void HandleAddError(Exception _)
    {
        ActionErrorText = "No se pudo autorizar la carpeta. Vuelve a intentarlo.";
    }

    private void HandleRemoveError(Exception _)
    {
        ActionErrorText = "No se pudo quitar la carpeta. Vuelve a intentarlo.";
    }

    private void HandleRefreshError(Exception _)
    {
        ActionErrorText = "No se pudieron actualizar las carpetas autorizadas.";
    }
}

internal sealed class AuthorizedRootItemViewModel
{
    public AuthorizedRootItemViewModel(
        AuthorizedRoot root,
        Func<AuthorizedRootItemViewModel, Task> removeAsync,
        Action<Exception> onError)
    {
        ArgumentNullException.ThrowIfNull(root);
        ArgumentNullException.ThrowIfNull(removeAsync);
        ArgumentNullException.ThrowIfNull(onError);

        Id = root.Id;
        Name = root.Name;
        Path = root.Path;
        RemoveCommand = new AsyncCommand(() => removeAsync(this), onError);
    }

    public string Id { get; }

    public string Name { get; }

    public string Path { get; }

    public AsyncCommand RemoveCommand { get; }
}
