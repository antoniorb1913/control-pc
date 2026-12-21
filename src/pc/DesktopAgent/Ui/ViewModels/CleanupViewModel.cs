using System.Collections.ObjectModel;
using ControlPc.DesktopAgent.Cleanup;
using ControlPc.DesktopAgent.Ui.Formatting;
using ControlPc.DesktopAgent.Ui.Services;

namespace ControlPc.DesktopAgent.Ui.ViewModels;

internal sealed class CleanupCategoryItemViewModel : ObservableObject
{
    private bool _isSelected;

    public CleanupCategoryItemViewModel(CleanupCategoryPreview preview)
    {
        Category = preview.Category;
        Name = CleanupCategories.Name(preview.Category);
        IsAvailable = preview.Available;
        Summary = preview.Available
            ? $"{AgentFormatting.FileCount(preview.Files)} · {AgentFormatting.FileSize(preview.Bytes)}"
            : string.Empty;
        UnavailableReason = preview.Available
            ? string.Empty
            : preview.UnavailableReason ?? "No está disponible en este momento.";
    }

    public CleanupCategory Category { get; }

    public string Name { get; }

    public bool IsAvailable { get; }

    public string Summary { get; }

    public string UnavailableReason { get; }

    public bool IsSelected
    {
        get => _isSelected;
        set => SetProperty(ref _isSelected, value);
    }
}

internal sealed class CleanupViewModel : ObservableObject
{
    private readonly AgentRuntime _runtime;
    private readonly IDialogService _dialogs;
    private string _actionErrorText = string.Empty;
    private string _actionMessageText = string.Empty;
    private bool _isLoading;
    private string? _confirmationToken;

    public CleanupViewModel(AgentRuntime runtime, IDialogService dialogs)
    {
        ArgumentNullException.ThrowIfNull(runtime);
        ArgumentNullException.ThrowIfNull(dialogs);

        _runtime = runtime;
        _dialogs = dialogs;
        Categories = [];
        RefreshCommand = new AsyncCommand(RefreshAsync, HandleRefreshError);
        CleanCommand = new AsyncCommand(CleanAsync, HandleCleanError);
    }

    public ObservableCollection<CleanupCategoryItemViewModel> Categories { get; }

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

    public AsyncCommand RefreshCommand { get; }

    public AsyncCommand CleanCommand { get; }

    public async Task ActivateAsync()
    {
        ActionErrorText = string.Empty;
        ActionMessageText = string.Empty;
        await LoadPreviewAsync().ConfigureAwait(true);
    }

    private async Task RefreshAsync()
    {
        ActionErrorText = string.Empty;
        ActionMessageText = string.Empty;
        await LoadPreviewAsync().ConfigureAwait(true);
    }

    private async Task LoadPreviewAsync()
    {
        if (IsLoading)
        {
            return;
        }

        IsLoading = true;

        try
        {
            var preview = await _runtime.PreviewCleanupAsync(CancellationToken.None).ConfigureAwait(true);
            _confirmationToken = preview.ConfirmationToken;
            Categories.Clear();

            foreach (var category in preview.Categories)
            {
                Categories.Add(new CleanupCategoryItemViewModel(category));
            }
        }
        catch (Exception)
        {
            _confirmationToken = null;
            ActionErrorText = "No se pudo cargar la vista previa de la limpieza. Inténtalo de nuevo.";
        }
        finally
        {
            IsLoading = false;
        }
    }

    private async Task CleanAsync()
    {
        ActionErrorText = string.Empty;
        ActionMessageText = string.Empty;
        var selected = Categories
            .Where(category => category.IsSelected && category.IsAvailable)
            .ToArray();

        if (selected.Length == 0)
        {
            ActionErrorText = "Selecciona al menos una categoría para limpiar.";
            return;
        }

        if (string.IsNullOrWhiteSpace(_confirmationToken))
        {
            ActionErrorText = "La vista previa no está disponible. Pulsa Actualizar e inténtalo de nuevo.";
            return;
        }

        var lines = string.Join(
            Environment.NewLine,
            selected.Select(category => $"• {category.Name}: {category.Summary}"));
        var confirmed = _dialogs.Confirm(
            "Limpiar el PC",
            $"Se eliminará de forma permanente el contenido de:{Environment.NewLine}{Environment.NewLine}{lines}"
                + $"{Environment.NewLine}{Environment.NewLine}No se borran las propias carpetas. "
                + "Los archivos en uso se omitirán y se indicarán al terminar."
                + $"{Environment.NewLine}{Environment.NewLine}¿Quieres continuar?");

        if (!confirmed)
        {
            return;
        }

        try
        {
            var result = await _runtime
                .ExecuteCleanupAsync(
                    new CleanupExecutionRequest(
                        _confirmationToken,
                        selected.Select(category => category.Category).ToArray()),
                    CancellationToken.None)
                .ConfigureAwait(true);
            _confirmationToken = null;
            ApplyResult(result);
        }
        catch (CleanupOperationException exception)
        {
            _confirmationToken = null;
            ActionErrorText = exception.Message;
        }
        finally
        {
            await LoadPreviewAsync().ConfigureAwait(true);
        }
    }

    private void ApplyResult(CleanupExecutionResult result)
    {
        var successful = result.Categories.Where(category => category.Success).ToArray();

        if (successful.Length > 0)
        {
            var deletedFiles = successful.Sum(category => category.DeletedFiles);
            var deletedBytes = successful.Sum(category => category.DeletedBytes);
            var skippedFiles = successful.Sum(category => category.SkippedFiles);
            var skippedBytes = successful.Sum(category => category.SkippedBytes);
            var message =
                $"Limpieza completada: {AgentFormatting.FileCount(deletedFiles)} "
                + $"({AgentFormatting.FileSize(deletedBytes)}) eliminados.";

            if (skippedFiles > 0)
            {
                message +=
                    $" Se omitieron {AgentFormatting.FileCount(skippedFiles)} "
                    + $"({AgentFormatting.FileSize(skippedBytes)}) porque están en uso o sin permisos.";
            }

            ActionMessageText = message;
        }

        var failures = result.Categories
            .Where(category => !category.Success)
            .Select(category =>
            {
                var name = CleanupCategories.Name(category.Category);
                return string.IsNullOrWhiteSpace(category.Message)
                    ? $"No se pudo limpiar {name}."
                    : $"{name}: {category.Message}";
            })
            .ToArray();

        if (failures.Length > 0)
        {
            ActionErrorText = string.Join(" ", failures);
        }
    }

    private void HandleRefreshError(Exception _)
    {
        ActionErrorText = "No se pudo cargar la vista previa de la limpieza. Inténtalo de nuevo.";
    }

    private void HandleCleanError(Exception _)
    {
        _confirmationToken = null;
        ActionErrorText = "No se pudo completar la limpieza. Pulsa Actualizar e inténtalo de nuevo.";
    }
}
