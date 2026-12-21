using System.Diagnostics;
using System.Diagnostics.CodeAnalysis;
using ControlPc.Core.Cleanup;
using ControlPc.DesktopAgent.Files;
using ControlPc.DesktopAgent.Storage;

namespace ControlPc.DesktopAgent.Cleanup;

internal sealed class CleanupService
{
    private const string LocalScope = "local";
    private const int MaxPreviews = 64;
    private static readonly TimeSpan PreviewLifetime = TimeSpan.FromMinutes(5);

    private readonly AgentStorage _storage;
    private readonly TimeProvider _timeProvider;
    private readonly CleanupPaths _paths;
    private readonly IRecycleBinMaintenance _recycleBin;
    private readonly IWindowsTempCleanup _windowsTemp;
    private readonly object _previewGate = new();
    private readonly Dictionary<string, PreviewGrant> _previews = new(StringComparer.Ordinal);

    public CleanupService(
        AgentStorage storage,
        TimeProvider? timeProvider = null,
        CleanupPaths? paths = null,
        IRecycleBinMaintenance? recycleBin = null,
        IWindowsTempCleanup? windowsTemp = null)
    {
        ArgumentNullException.ThrowIfNull(storage);

        _storage = storage;
        _timeProvider = timeProvider ?? TimeProvider.System;
        _paths = paths ?? WindowsCleanupPaths.Resolve();
        _recycleBin = recycleBin ?? new WindowsRecycleBinMaintenance();
        _windowsTemp = windowsTemp ?? new CleanupHelperClient();
    }

    public async Task<CleanupPreview> PreviewAsync(
        string? deviceId,
        CancellationToken cancellationToken)
    {
        var categories = new List<CleanupCategoryPreview>(CleanupCategories.All.Count);

        foreach (var category in CleanupCategories.All)
        {
            cancellationToken.ThrowIfCancellationRequested();
            categories.Add(await PreviewCategoryAsync(category, cancellationToken).ConfigureAwait(false));
        }

        var now = _timeProvider.GetUtcNow();
        var expiresAtUtc = now + PreviewLifetime;
        var grant = new PreviewGrant(
            ScopeFor(deviceId),
            CleanupCategories.All.ToHashSet(),
            categories.Where(category => category.Available).Select(category => category.Category).ToHashSet(),
            expiresAtUtc);
        string token;

        lock (_previewGate)
        {
            RemoveExpired(now);
            token = CreateUniqueToken();
            _previews[token] = grant;

            while (_previews.Count > MaxPreviews)
            {
                var oldest = _previews.MinBy(pair => pair.Value.ExpiresAtUtc);
                _previews.Remove(oldest.Key);
            }
        }

        return new CleanupPreview(token, expiresAtUtc, categories);
    }

    public async Task<CleanupExecutionResult> ExecuteAsync(
        string? deviceId,
        CleanupExecutionRequest request,
        CancellationToken cancellationToken)
    {
        ArgumentNullException.ThrowIfNull(request);
        cancellationToken.ThrowIfCancellationRequested();
        var selected = ValidateAndConsume(deviceId, request);
        var results = new List<CleanupCategoryResult>(selected.Count);

        foreach (var category in selected)
        {
            results.Add(await ExecuteCategoryAsync(category).ConfigureAwait(false));
        }

        var completedAtUtc = _timeProvider.GetUtcNow();
        await FileAudit.RecordAsync(
                _storage,
                _timeProvider,
                "cleanup_completed",
                deviceId,
                BuildAuditDetail(results),
                CancellationToken.None)
            .ConfigureAwait(false);

        return new CleanupExecutionResult(completedAtUtc, results);
    }

    [SuppressMessage(
        "Design",
        "CA1031:Do not catch general exception types",
        Justification = "Una categoría que falle no debe impedir ver el estado de las demás.")]
    private async Task<CleanupCategoryPreview> PreviewCategoryAsync(
        CleanupCategory category,
        CancellationToken cancellationToken)
    {
        try
        {
            if (category == CleanupCategory.RecycleBin)
            {
                var stats = await Task.Run(_recycleBin.Query, cancellationToken).ConfigureAwait(false);
                return new CleanupCategoryPreview(category, true, stats.Files, stats.Bytes, null);
            }

            if (category == CleanupCategory.Downloads)
            {
                var preview = await Task.Run(
                        () => CleanupDirectory.Preview(_paths.DownloadsPath, cancellationToken),
                        cancellationToken)
                    .ConfigureAwait(false);
                return new CleanupCategoryPreview(
                    category,
                    preview.Available,
                    preview.Files,
                    preview.Bytes,
                    preview.Message);
            }

            if (category == CleanupCategory.UserTemp)
            {
                var preview = await Task.Run(
                        () => CleanupDirectory.Preview(_paths.UserTempPath, cancellationToken),
                        cancellationToken)
                    .ConfigureAwait(false);
                return new CleanupCategoryPreview(
                    category,
                    preview.Available,
                    preview.Files,
                    preview.Bytes,
                    preview.Message);
            }

            var windowsPreview = await _windowsTemp.PreviewAsync(cancellationToken).ConfigureAwait(false);
            return new CleanupCategoryPreview(
                category,
                windowsPreview.Available,
                windowsPreview.Files,
                windowsPreview.Bytes,
                windowsPreview.Message);
        }
        catch (OperationCanceledException) when (cancellationToken.IsCancellationRequested)
        {
            throw;
        }
        catch (Exception exception)
        {
            Trace.TraceWarning(
                "No se pudo preparar la vista previa de limpieza de {0}: {1}",
                CleanupCategories.Id(category),
                exception.GetType().Name);
            return new CleanupCategoryPreview(
                category,
                false,
                0,
                0,
                "No se pudo consultar esta categoría.");
        }
    }

    [SuppressMessage(
        "Design",
        "CA1031:Do not catch general exception types",
        Justification = "Un error en una categoría no debe impedir limpiar las demás seleccionadas.")]
    private async Task<CleanupCategoryResult> ExecuteCategoryAsync(CleanupCategory category)
    {
        try
        {
            if (category == CleanupCategory.RecycleBin)
            {
                var outcome = await Task.Run(_recycleBin.Empty).ConfigureAwait(false);
                return new CleanupCategoryResult(
                    category,
                    outcome.Success,
                    outcome.DeletedFiles,
                    outcome.DeletedBytes,
                    outcome.SkippedFiles,
                    outcome.SkippedBytes,
                    outcome.Message);
            }

            if (category == CleanupCategory.Downloads)
            {
                return MapDirectoryOutcome(
                    category,
                    await Task.Run(
                            () => CleanupDirectory.Clean(_paths.DownloadsPath, CancellationToken.None))
                        .ConfigureAwait(false));
            }

            if (category == CleanupCategory.UserTemp)
            {
                return MapDirectoryOutcome(
                    category,
                    await Task.Run(
                            () => CleanupDirectory.Clean(_paths.UserTempPath, CancellationToken.None))
                        .ConfigureAwait(false));
            }

            var windowsOutcome = await _windowsTemp.CleanAsync(CancellationToken.None).ConfigureAwait(false);
            return new CleanupCategoryResult(
                category,
                windowsOutcome.Success,
                windowsOutcome.DeletedFiles,
                windowsOutcome.DeletedBytes,
                windowsOutcome.SkippedFiles,
                windowsOutcome.SkippedBytes,
                windowsOutcome.Message);
        }
        catch (Exception exception)
        {
            Trace.TraceWarning(
                "No se pudo limpiar la categoría {0}: {1}",
                CleanupCategories.Id(category),
                exception.GetType().Name);
            return new CleanupCategoryResult(
                category,
                false,
                0,
                0,
                0,
                0,
                "No se pudo limpiar esta categoría.");
        }
    }

    private static CleanupCategoryResult MapDirectoryOutcome(
        CleanupCategory category,
        CleanupDirectoryOutcome outcome)
    {
        return new CleanupCategoryResult(
            category,
            outcome.Success,
            outcome.DeletedFiles,
            outcome.DeletedBytes,
            outcome.SkippedFiles,
            outcome.SkippedBytes,
            outcome.Message);
    }

    private IReadOnlyList<CleanupCategory> ValidateAndConsume(
        string? deviceId,
        CleanupExecutionRequest request)
    {
        if (string.IsNullOrWhiteSpace(request.ConfirmationToken))
        {
            throw CleanupErrors.ConfirmationInvalid();
        }

        if (request.Categories is null || request.Categories.Count == 0)
        {
            throw CleanupErrors.InvalidRequest("Selecciona al menos una categoría para limpiar.");
        }

        var selected = request.Categories;

        if (selected.Distinct().Count() != selected.Count)
        {
            throw CleanupErrors.InvalidRequest("No se puede repetir una categoría de limpieza.");
        }

        var scope = ScopeFor(deviceId);
        var now = _timeProvider.GetUtcNow();

        lock (_previewGate)
        {
            if (!_previews.TryGetValue(request.ConfirmationToken, out var grant)
                || !string.Equals(grant.Scope, scope, StringComparison.Ordinal)
                || grant.ExpiresAtUtc <= now)
            {
                throw CleanupErrors.ConfirmationInvalid();
            }

            foreach (var category in selected)
            {
                if (!grant.Categories.Contains(category))
                {
                    throw CleanupErrors.InvalidCategory("La categoría indicada no está en la vista previa.");
                }

                if (!grant.AvailableCategories.Contains(category))
                {
                    throw CleanupErrors.CategoryUnavailable(CleanupCategories.Name(category));
                }
            }

            _previews.Remove(request.ConfirmationToken);
            return selected;
        }
    }

    private void RemoveExpired(DateTimeOffset now)
    {
        foreach (var pair in _previews.ToArray())
        {
            if (pair.Value.ExpiresAtUtc <= now)
            {
                _previews.Remove(pair.Key);
            }
        }
    }

    private string CreateUniqueToken()
    {
        string token;

        do
        {
            token = CleanupConfirmationTokens.Create();
        }
        while (_previews.ContainsKey(token));

        return token;
    }

    private static string ScopeFor(string? deviceId)
    {
        return string.IsNullOrWhiteSpace(deviceId) ? LocalScope : deviceId;
    }

    private static string BuildAuditDetail(IReadOnlyList<CleanupCategoryResult> results)
    {
        return string.Join(
            ";",
            results.Select(result =>
                FormattableString.Invariant(
                    $"{CleanupCategories.Id(result.Category)}:{(result.Success ? "ok" : "failed")}:{result.DeletedFiles}:{result.DeletedBytes}:{result.SkippedFiles}:{result.SkippedBytes}")));
    }

    private sealed record PreviewGrant(
        string Scope,
        HashSet<CleanupCategory> Categories,
        HashSet<CleanupCategory> AvailableCategories,
        DateTimeOffset ExpiresAtUtc);
}
