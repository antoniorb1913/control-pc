using System.Net.Http.Headers;
using ControlPc.DesktopAgent.Security;
using ControlPc.DesktopAgent.Storage;

namespace ControlPc.DesktopAgent.Devices;

internal sealed class DeviceService
{
    private readonly AgentStorage _storage;
    private readonly TimeProvider _timeProvider;

    public event EventHandler<string>? DeviceRevoked;

    public DeviceService(AgentStorage storage, TimeProvider? timeProvider = null)
    {
        ArgumentNullException.ThrowIfNull(storage);

        _storage = storage;
        _timeProvider = timeProvider ?? TimeProvider.System;
    }

    public async Task<AuthenticatedDevice?> AuthenticateAsync(
        string? authorizationHeader,
        CancellationToken cancellationToken)
    {
        if (!TryReadBearerToken(authorizationHeader, out var token))
        {
            return null;
        }

        var tokenHash = SecretHash.CreateHex(token);
        var device = await _storage.GetActiveDeviceByTokenHashAsync(tokenHash, cancellationToken).ConfigureAwait(false);

        return device is null
            ? null
            : new AuthenticatedDevice(device.Id, device.Name, device.Permissions);
    }

    public async Task<DeviceRegistration> CreateDeviceAsync(
        string name,
        DevicePermissions permissions,
        CancellationToken cancellationToken)
    {
        if (!DeviceNameValidator.TryNormalize(name, out var normalizedName))
        {
            throw new ArgumentException("El nombre del dispositivo no es válido.", nameof(name));
        }

        if (permissions == DevicePermissions.None || (permissions & ~DevicePermissions.All) != 0)
        {
            throw new ArgumentOutOfRangeException(nameof(permissions), permissions, "Los permisos no son válidos.");
        }

        var deviceId = SecretGenerator.CreateBase64Url(AgentDefaults.DeviceIdBytes);
        var token = SecretGenerator.CreateBase64Url(AgentDefaults.DeviceTokenBytes);
        var record = new DeviceRecord(
            deviceId,
            normalizedName,
            SecretHash.CreateHex(token),
            permissions,
            _timeProvider.GetUtcNow(),
            RevokedAtUtc: null);

        await _storage.AddDeviceAsync(record, cancellationToken).ConfigureAwait(false);
        return new DeviceRegistration(deviceId, token, permissions);
    }

    public async Task<IReadOnlyList<DeviceRecord>> ListDevicesAsync(CancellationToken cancellationToken)
    {
        return await _storage.ListDevicesAsync(cancellationToken).ConfigureAwait(false);
    }

    public async Task<bool> RevokeAsync(string deviceId, CancellationToken cancellationToken)
    {
        ArgumentException.ThrowIfNullOrWhiteSpace(deviceId);

        var revoked = await _storage.RevokeDeviceAsync(deviceId, _timeProvider.GetUtcNow(), cancellationToken)
            .ConfigureAwait(false);

        if (revoked)
        {
            try
            {
                await RecordAuditAsync("device_revoked", deviceId, detail: null, cancellationToken)
                    .ConfigureAwait(false);
            }
            finally
            {
                // Aunque falle la auditoría, la revocación ya está aplicada y las conexiones deben cerrarse.
                DeviceRevoked?.Invoke(this, deviceId);
            }
        }

        return revoked;
    }

    public Task RecordAuditAsync(
        string eventType,
        string? deviceId,
        string? detail,
        CancellationToken cancellationToken)
    {
        return _storage.AddAuditAsync(
            _timeProvider.GetUtcNow(),
            eventType,
            deviceId,
            detail,
            cancellationToken);
    }

    private static bool TryReadBearerToken(string? authorizationHeader, out string token)
    {
        token = string.Empty;

        if (!AuthenticationHeaderValue.TryParse(authorizationHeader, out var parsed) || parsed is null)
        {
            return false;
        }

        if (!string.Equals(parsed.Scheme, "Bearer", StringComparison.OrdinalIgnoreCase)
            || string.IsNullOrWhiteSpace(parsed.Parameter))
        {
            return false;
        }

        var candidate = parsed.Parameter;

        if (candidate.Length != 43)
        {
            return false;
        }

        foreach (var character in candidate)
        {
            if (!IsBase64Url(character))
            {
                return false;
            }
        }

        token = candidate;
        return true;
    }

    private static bool IsBase64Url(char value)
    {
        return value is (>= 'A' and <= 'Z')
            or (>= 'a' and <= 'z')
            or (>= '0' and <= '9')
            or '-'
            or '_';
    }
}
