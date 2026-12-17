using ControlPc.DesktopAgent.Storage;

namespace ControlPc.DesktopAgent.Alerts;

internal sealed class AlertQueryException : Exception
{
    public AlertQueryException(string message)
        : base(message)
    {
    }
}

internal sealed class AlertQueryService
{
    public const int DefaultLimit = 50;
    public const int MaxLimit = 100;

    private readonly AgentStorage _storage;

    public AlertQueryService(AgentStorage storage)
    {
        ArgumentNullException.ThrowIfNull(storage);
        _storage = storage;
    }

    public async Task<AlertEventPage> GetEventsAsync(
        long afterId,
        int limit,
        CancellationToken cancellationToken)
    {
        if (afterId < 0)
        {
            throw new AlertQueryException("El parámetro afterId debe ser un entero no negativo.");
        }

        if (limit is < 1 or > MaxLimit)
        {
            throw new AlertQueryException($"El parámetro limit debe estar entre 1 y {MaxLimit}.");
        }

        var events = await _storage.ReadAlertEventsAsync(afterId, limit, cancellationToken).ConfigureAwait(false);
        var latestEventId = await _storage.GetLatestAlertEventIdAsync(cancellationToken).ConfigureAwait(false);
        return new AlertEventPage(events, latestEventId);
    }
}
