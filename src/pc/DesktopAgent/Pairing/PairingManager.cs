using System.Text.Json;
using ControlPc.Core;
using ControlPc.DesktopAgent.Api;
using ControlPc.DesktopAgent.Devices;
using ControlPc.DesktopAgent.Security;

namespace ControlPc.DesktopAgent.Pairing;

internal sealed class PairingManager : IDisposable
{
    private readonly DeviceService _devices;
    private readonly TimeProvider _timeProvider;
    private readonly SemaphoreSlim _gate = new(1, 1);
    private PairingSession? _session;
    private bool _disposed;

    public PairingManager(DeviceService devices, TimeProvider? timeProvider = null)
    {
        ArgumentNullException.ThrowIfNull(devices);

        _devices = devices;
        _timeProvider = timeProvider ?? TimeProvider.System;
    }

    public async Task<PairingStartResult> BeginPairingAsync(
        AgentEndpoint endpoint,
        DevicePermissions permissions,
        CancellationToken cancellationToken)
    {
        ArgumentNullException.ThrowIfNull(endpoint);
        ValidatePermissions(permissions);
        ObjectDisposedException.ThrowIf(_disposed, this);

        await _gate.WaitAsync(cancellationToken).ConfigureAwait(false);

        try
        {
            var now = _timeProvider.GetUtcNow();
            var pairingId = SecretGenerator.CreateBase64Url(AgentDefaults.PairingIdBytes);
            var pairingCode = SecretGenerator.CreateBase64Url(AgentDefaults.PairingCodeBytes);
            var session = new PairingSession(
                pairingId,
                SecretHash.CreateHex(pairingCode),
                permissions,
                now.AddSeconds(AgentDefaults.PairingLifetimeSeconds),
                AgentDefaults.PairingMaxAttempts);
            var payload = new PairingQrPayload(
                AgentDefaults.QrPayloadVersion,
                ProductInfo.ApiVersion,
                endpoint.Address.ToString(),
                endpoint.Port,
                endpoint.CertificateFingerprintSha256,
                pairingId,
                pairingCode,
                ProductInfo.DisplayName);
            var payloadJson = JsonSerializer.Serialize(payload, AgentJson.Options);

            await _devices.RecordAuditAsync(
                "pairing_started",
                deviceId: null,
                detail: $"permissions={(int)permissions}",
                cancellationToken).ConfigureAwait(false);

            _session = session;
            return new PairingStartResult(payload, payloadJson, session.ExpiresAtUtc);
        }
        finally
        {
            _gate.Release();
        }
    }

    public async Task<PairingResult> CompletePairingAsync(
        PairingCompleteRequest request,
        CancellationToken cancellationToken)
    {
        ArgumentNullException.ThrowIfNull(request);
        ObjectDisposedException.ThrowIf(_disposed, this);

        await _gate.WaitAsync(cancellationToken).ConfigureAwait(false);

        try
        {
            var session = _session;

            if (session is null)
            {
                return new PairingResult(PairingResultStatus.InvalidOrExpired);
            }

            var now = _timeProvider.GetUtcNow();

            if (now >= session.ExpiresAtUtc)
            {
                _session = null;
                return new PairingResult(PairingResultStatus.InvalidOrExpired);
            }

            if (!string.Equals(request.PairingId, session.PairingId, StringComparison.Ordinal))
            {
                return new PairingResult(PairingResultStatus.InvalidOrExpired);
            }

            var suppliedCodeHash = request.PairingCode is null
                ? null
                : SecretHash.CreateHex(request.PairingCode);

            if (suppliedCodeHash is null || !SecretHash.FixedTimeEquals(suppliedCodeHash, session.CodeHash))
            {
                session.AttemptsRemaining--;

                if (session.AttemptsRemaining <= 0)
                {
                    _session = null;
                }

                await _devices.RecordAuditAsync(
                    "pairing_failed",
                    deviceId: null,
                    detail: "invalid_code",
                    cancellationToken).ConfigureAwait(false);

                return new PairingResult(PairingResultStatus.InvalidOrExpired);
            }

            if (!DeviceNameValidator.TryNormalize(request.DeviceName, out var normalizedName))
            {
                return new PairingResult(PairingResultStatus.InvalidDeviceName);
            }

            var registration = await _devices.CreateDeviceAsync(normalizedName, session.Permissions, cancellationToken)
                .ConfigureAwait(false);

            _session = null;

            await _devices.RecordAuditAsync(
                "pairing_succeeded",
                registration.DeviceId,
                detail: null,
                cancellationToken).ConfigureAwait(false);

            return new PairingResult(PairingResultStatus.Success, registration);
        }
        finally
        {
            _gate.Release();
        }
    }

    public async Task CancelPairingAsync(CancellationToken cancellationToken)
    {
        ObjectDisposedException.ThrowIf(_disposed, this);

        await _gate.WaitAsync(cancellationToken).ConfigureAwait(false);

        try
        {
            if (_session is null)
            {
                return;
            }

            _session = null;
            await _devices.RecordAuditAsync(
                "pairing_cancelled",
                deviceId: null,
                detail: null,
                cancellationToken).ConfigureAwait(false);
        }
        finally
        {
            _gate.Release();
        }
    }

    public void Dispose()
    {
        if (_disposed)
        {
            return;
        }

        _disposed = true;
        _gate.Dispose();
    }

    private static void ValidatePermissions(DevicePermissions permissions)
    {
        if (permissions == DevicePermissions.None || (permissions & ~DevicePermissions.All) != 0)
        {
            throw new ArgumentOutOfRangeException(
                nameof(permissions),
                permissions,
                "Los permisos no son válidos.");
        }
    }

    private sealed class PairingSession
    {
        public PairingSession(
            string pairingId,
            string codeHash,
            DevicePermissions permissions,
            DateTimeOffset expiresAtUtc,
            int attemptsRemaining)
        {
            PairingId = pairingId;
            CodeHash = codeHash;
            Permissions = permissions;
            ExpiresAtUtc = expiresAtUtc;
            AttemptsRemaining = attemptsRemaining;
        }

        public string PairingId { get; }

        public string CodeHash { get; }

        public DevicePermissions Permissions { get; }

        public DateTimeOffset ExpiresAtUtc { get; }

        public int AttemptsRemaining { get; set; }
    }
}
