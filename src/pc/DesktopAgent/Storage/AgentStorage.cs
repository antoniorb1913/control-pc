using System.Globalization;
using System.IO;
using ControlPc.DesktopAgent.Devices;
using Microsoft.Data.Sqlite;

namespace ControlPc.DesktopAgent.Storage;

internal sealed partial class AgentStorage
{
    private const int CurrentSchemaVersion = 4;

    private readonly string _connectionString;

    public AgentStorage(string databasePath)
    {
        ArgumentException.ThrowIfNullOrWhiteSpace(databasePath);
        DatabasePath = databasePath;
        _connectionString = new SqliteConnectionStringBuilder
        {
            DataSource = databasePath,
            Mode = SqliteOpenMode.ReadWriteCreate
        }.ToString();
    }

    public string DatabasePath { get; }

    public async Task InitializeAsync(CancellationToken cancellationToken)
    {
        var directory = Path.GetDirectoryName(DatabasePath);

        if (!string.IsNullOrEmpty(directory))
        {
            Directory.CreateDirectory(directory);
        }

        await using var connection = await OpenAsync(cancellationToken).ConfigureAwait(false);

        await using (var walCommand = connection.CreateCommand())
        {
            walCommand.CommandText = "PRAGMA journal_mode = WAL;";
            await walCommand.ExecuteNonQueryAsync(cancellationToken).ConfigureAwait(false);
        }

        var version = await GetSchemaVersionAsync(connection, cancellationToken).ConfigureAwait(false);

        if (version > CurrentSchemaVersion)
        {
            throw new InvalidOperationException(
                "La base de datos del agente pertenece a una versión más nueva que este agente.");
        }

        if (version == CurrentSchemaVersion)
        {
            return;
        }

        await using var transaction = (SqliteTransaction)await connection.BeginTransactionAsync(cancellationToken).ConfigureAwait(false);

        if (version < 1)
        {
            await ApplyVersion1Async(connection, transaction, cancellationToken).ConfigureAwait(false);
        }

        if (version < 2)
        {
            await ApplyVersion2Async(connection, transaction, cancellationToken).ConfigureAwait(false);
        }

        if (version < 3)
        {
            await ApplyVersion3Async(connection, transaction, cancellationToken).ConfigureAwait(false);
        }

        if (version < 4)
        {
            await ApplyVersion4Async(connection, transaction, cancellationToken).ConfigureAwait(false);
        }

        await SetSchemaVersionAsync(connection, transaction, CurrentSchemaVersion, cancellationToken).ConfigureAwait(false);
        await transaction.CommitAsync(cancellationToken).ConfigureAwait(false);
    }

    public async Task AddDeviceAsync(DeviceRecord device, CancellationToken cancellationToken)
    {
        ArgumentNullException.ThrowIfNull(device);

        await using var connection = await OpenAsync(cancellationToken).ConfigureAwait(false);
        await using var command = connection.CreateCommand();

        command.CommandText = """
            INSERT INTO devices (id, name, token_hash, permissions, created_at_utc, revoked_at_utc)
            VALUES ($id, $name, $tokenHash, $permissions, $createdAt, $revokedAt);
            """;
        command.Parameters.AddWithValue("$id", device.Id);
        command.Parameters.AddWithValue("$name", device.Name);
        command.Parameters.AddWithValue("$tokenHash", device.TokenHash);
        command.Parameters.AddWithValue("$permissions", (long)device.Permissions);
        command.Parameters.AddWithValue("$createdAt", FormatTimestamp(device.CreatedAtUtc));
        command.Parameters.AddWithValue("$revokedAt", device.RevokedAtUtc is null
            ? DBNull.Value
            : FormatTimestamp(device.RevokedAtUtc.Value));

        await command.ExecuteNonQueryAsync(cancellationToken).ConfigureAwait(false);
    }

    public async Task<DeviceRecord?> GetActiveDeviceByTokenHashAsync(
        string tokenHash,
        CancellationToken cancellationToken)
    {
        ArgumentException.ThrowIfNullOrWhiteSpace(tokenHash);

        await using var connection = await OpenAsync(cancellationToken).ConfigureAwait(false);
        await using var command = connection.CreateCommand();

        command.CommandText = """
            SELECT id, name, token_hash, permissions, created_at_utc, revoked_at_utc
            FROM devices
            WHERE token_hash = $tokenHash AND revoked_at_utc IS NULL
            LIMIT 1;
            """;
        command.Parameters.AddWithValue("$tokenHash", tokenHash);

        await using var reader = await command.ExecuteReaderAsync(cancellationToken).ConfigureAwait(false);
        return await reader.ReadAsync(cancellationToken).ConfigureAwait(false)
            ? ReadDevice(reader)
            : null;
    }

    public async Task<IReadOnlyList<DeviceRecord>> ListDevicesAsync(CancellationToken cancellationToken)
    {
        var devices = new List<DeviceRecord>();

        await using var connection = await OpenAsync(cancellationToken).ConfigureAwait(false);
        await using var command = connection.CreateCommand();

        command.CommandText = """
            SELECT id, name, token_hash, permissions, created_at_utc, revoked_at_utc
            FROM devices
            ORDER BY created_at_utc DESC, id;
            """;

        await using var reader = await command.ExecuteReaderAsync(cancellationToken).ConfigureAwait(false);

        while (await reader.ReadAsync(cancellationToken).ConfigureAwait(false))
        {
            devices.Add(ReadDevice(reader));
        }

        return devices;
    }

    public async Task<bool> RevokeDeviceAsync(
        string deviceId,
        DateTimeOffset revokedAtUtc,
        CancellationToken cancellationToken)
    {
        ArgumentException.ThrowIfNullOrWhiteSpace(deviceId);

        await using var connection = await OpenAsync(cancellationToken).ConfigureAwait(false);
        await using var command = connection.CreateCommand();

        command.CommandText = """
            UPDATE devices
            SET revoked_at_utc = $revokedAt
            WHERE id = $id AND revoked_at_utc IS NULL;
            """;
        command.Parameters.AddWithValue("$revokedAt", FormatTimestamp(revokedAtUtc));
        command.Parameters.AddWithValue("$id", deviceId);

        return await command.ExecuteNonQueryAsync(cancellationToken).ConfigureAwait(false) == 1;
    }

    public async Task AddAuditAsync(
        DateTimeOffset timestampUtc,
        string eventType,
        string? deviceId,
        string? detail,
        CancellationToken cancellationToken)
    {
        ArgumentException.ThrowIfNullOrWhiteSpace(eventType);

        await using var connection = await OpenAsync(cancellationToken).ConfigureAwait(false);
        await using var command = connection.CreateCommand();

        command.CommandText = """
            INSERT INTO audit_log (timestamp_utc, event_type, device_id, detail)
            VALUES ($timestamp, $eventType, $deviceId, $detail);
            """;
        command.Parameters.AddWithValue("$timestamp", FormatTimestamp(timestampUtc));
        command.Parameters.AddWithValue("$eventType", eventType);
        command.Parameters.AddWithValue("$deviceId", deviceId is null ? DBNull.Value : deviceId);
        command.Parameters.AddWithValue("$detail", detail is null ? DBNull.Value : detail);

        await command.ExecuteNonQueryAsync(cancellationToken).ConfigureAwait(false);
    }

    public async Task<IReadOnlyList<AuditEntry>> ListAuditAsync(
        int limit,
        CancellationToken cancellationToken)
    {
        ArgumentOutOfRangeException.ThrowIfLessThan(limit, 1);

        var entries = new List<AuditEntry>();

        await using var connection = await OpenAsync(cancellationToken).ConfigureAwait(false);
        await using var command = connection.CreateCommand();

        command.CommandText = """
            SELECT id, timestamp_utc, event_type, device_id, detail
            FROM audit_log
            ORDER BY id DESC
            LIMIT $limit;
            """;
        command.Parameters.AddWithValue("$limit", limit);

        await using var reader = await command.ExecuteReaderAsync(cancellationToken).ConfigureAwait(false);

        while (await reader.ReadAsync(cancellationToken).ConfigureAwait(false))
        {
            entries.Add(new AuditEntry(
                reader.GetInt64(0),
                ParseTimestamp(reader.GetString(1)),
                reader.GetString(2),
                reader.IsDBNull(3) ? null : reader.GetString(3),
                reader.IsDBNull(4) ? null : reader.GetString(4)));
        }

        return entries;
    }

    private async Task<SqliteConnection> OpenAsync(CancellationToken cancellationToken)
    {
        var connection = new SqliteConnection(_connectionString);

        try
        {
            await connection.OpenAsync(cancellationToken).ConfigureAwait(false);
            await using var command = connection.CreateCommand();
            command.CommandText = "PRAGMA busy_timeout = 5000;";
            await command.ExecuteNonQueryAsync(cancellationToken).ConfigureAwait(false);
            return connection;
        }
        catch
        {
            await connection.DisposeAsync().ConfigureAwait(false);
            throw;
        }
    }

    private static async Task<int> GetSchemaVersionAsync(
        SqliteConnection connection,
        CancellationToken cancellationToken)
    {
        await using var command = connection.CreateCommand();
        command.CommandText = "PRAGMA user_version;";
        var value = await command.ExecuteScalarAsync(cancellationToken).ConfigureAwait(false);
        return Convert.ToInt32(value, CultureInfo.InvariantCulture);
    }

    private static async Task ApplyVersion1Async(
        SqliteConnection connection,
        SqliteTransaction transaction,
        CancellationToken cancellationToken)
    {
        await using var command = connection.CreateCommand();
        command.Transaction = transaction;
        command.CommandText = """
            CREATE TABLE devices (
                id TEXT NOT NULL PRIMARY KEY,
                name TEXT NOT NULL,
                token_hash TEXT NOT NULL UNIQUE,
                permissions INTEGER NOT NULL,
                created_at_utc TEXT NOT NULL,
                revoked_at_utc TEXT NULL
            );

            CREATE TABLE audit_log (
                id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
                timestamp_utc TEXT NOT NULL,
                event_type TEXT NOT NULL,
                device_id TEXT NULL,
                detail TEXT NULL
            );

            CREATE INDEX ix_audit_log_timestamp_utc ON audit_log (timestamp_utc);
            """;

        await command.ExecuteNonQueryAsync(cancellationToken).ConfigureAwait(false);
    }

    private static async Task SetSchemaVersionAsync(
        SqliteConnection connection,
        SqliteTransaction transaction,
        int version,
        CancellationToken cancellationToken)
    {
        await using var command = connection.CreateCommand();
        command.Transaction = transaction;
        command.CommandText = $"PRAGMA user_version = {version};";
        await command.ExecuteNonQueryAsync(cancellationToken).ConfigureAwait(false);
    }

    private static DeviceRecord ReadDevice(SqliteDataReader reader)
    {
        return new DeviceRecord(
            reader.GetString(0),
            reader.GetString(1),
            reader.GetString(2),
            (DevicePermissions)reader.GetInt32(3),
            ParseTimestamp(reader.GetString(4)),
            reader.IsDBNull(5) ? null : ParseTimestamp(reader.GetString(5)));
    }

    private static string FormatTimestamp(DateTimeOffset value)
    {
        return value.ToUniversalTime().ToString("O", CultureInfo.InvariantCulture);
    }

    private static DateTimeOffset ParseTimestamp(string value)
    {
        return DateTimeOffset.Parse(value, CultureInfo.InvariantCulture, DateTimeStyles.RoundtripKind);
    }
}
