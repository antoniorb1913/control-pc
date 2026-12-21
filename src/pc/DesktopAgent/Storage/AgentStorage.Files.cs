using System.Globalization;
using ControlPc.DesktopAgent.Files;
using Microsoft.Data.Sqlite;

namespace ControlPc.DesktopAgent.Storage;

internal sealed partial class AgentStorage
{
    public async Task<bool> AddFileRootAsync(AuthorizedRoot root, CancellationToken cancellationToken)
    {
        ArgumentNullException.ThrowIfNull(root);

        if (string.IsNullOrWhiteSpace(root.Id)
            || string.IsNullOrWhiteSpace(root.Name)
            || string.IsNullOrWhiteSpace(root.Path))
        {
            throw new ArgumentException("La raíz autorizada no es válida.", nameof(root));
        }

        await using var connection = await OpenAsync(cancellationToken).ConfigureAwait(false);
        await using var command = connection.CreateCommand();
        command.CommandText = """
            INSERT OR IGNORE INTO file_roots (id, name, path, created_at_utc)
            VALUES ($id, $name, $path, $createdAt);
            """;
        command.Parameters.AddWithValue("$id", root.Id);
        command.Parameters.AddWithValue("$name", root.Name);
        command.Parameters.AddWithValue("$path", root.Path);
        command.Parameters.AddWithValue("$createdAt", FormatTimestamp(root.CreatedAtUtc));
        return await command.ExecuteNonQueryAsync(cancellationToken).ConfigureAwait(false) == 1;
    }

    public async Task<AuthorizedRoot?> GetFileRootAsync(string id, CancellationToken cancellationToken)
    {
        ArgumentException.ThrowIfNullOrWhiteSpace(id);

        await using var connection = await OpenAsync(cancellationToken).ConfigureAwait(false);
        await using var command = connection.CreateCommand();
        command.CommandText = """
            SELECT id, name, path, created_at_utc
            FROM file_roots
            WHERE id = $id
            LIMIT 1;
            """;
        command.Parameters.AddWithValue("$id", id);

        await using var reader = await command.ExecuteReaderAsync(cancellationToken).ConfigureAwait(false);

        return await reader.ReadAsync(cancellationToken).ConfigureAwait(false)
            ? ReadFileRoot(reader)
            : null;
    }

    public async Task<IReadOnlyList<AuthorizedRoot>> ListFileRootsAsync(CancellationToken cancellationToken)
    {
        var roots = new List<AuthorizedRoot>();
        await using var connection = await OpenAsync(cancellationToken).ConfigureAwait(false);
        await using var command = connection.CreateCommand();
        command.CommandText = """
            SELECT id, name, path, created_at_utc
            FROM file_roots
            ORDER BY name COLLATE NOCASE, path COLLATE NOCASE, id;
            """;

        await using var reader = await command.ExecuteReaderAsync(cancellationToken).ConfigureAwait(false);

        while (await reader.ReadAsync(cancellationToken).ConfigureAwait(false))
        {
            roots.Add(ReadFileRoot(reader));
        }

        return roots;
    }

    public async Task<bool> RemoveFileRootAsync(string id, CancellationToken cancellationToken)
    {
        ArgumentException.ThrowIfNullOrWhiteSpace(id);

        await using var connection = await OpenAsync(cancellationToken).ConfigureAwait(false);
        await using var command = connection.CreateCommand();
        command.CommandText = "DELETE FROM file_roots WHERE id = $id;";
        command.Parameters.AddWithValue("$id", id);
        return await command.ExecuteNonQueryAsync(cancellationToken).ConfigureAwait(false) == 1;
    }

    public async Task<bool> FileRootPathExistsAsync(string path, CancellationToken cancellationToken)
    {
        ArgumentException.ThrowIfNullOrWhiteSpace(path);

        await using var connection = await OpenAsync(cancellationToken).ConfigureAwait(false);
        await using var command = connection.CreateCommand();
        command.CommandText = "SELECT COUNT(*) FROM file_roots WHERE path = $path COLLATE NOCASE;";
        command.Parameters.AddWithValue("$path", path);
        var count = Convert.ToInt32(
            await command.ExecuteScalarAsync(cancellationToken).ConfigureAwait(false),
            CultureInfo.InvariantCulture);
        return count > 0;
    }

    public async Task AddFileTransferAsync(FileTransferRecord record, CancellationToken cancellationToken)
    {
        ArgumentNullException.ThrowIfNull(record);
        ValidateFileTransfer(record);

        await using var connection = await OpenAsync(cancellationToken).ConfigureAwait(false);
        await using var command = connection.CreateCommand();
        command.CommandText = """
            INSERT INTO file_transfers (
                id,
                device_id,
                root_id,
                relative_path,
                direction,
                status,
                total_bytes,
                transferred_bytes,
                sha256,
                overwrite,
                error_code,
                created_at_utc,
                updated_at_utc,
                completed_at_utc)
            VALUES (
                $id,
                $deviceId,
                $rootId,
                $relativePath,
                $direction,
                $status,
                $totalBytes,
                $transferredBytes,
                $sha256,
                $overwrite,
                $errorCode,
                $createdAt,
                $updatedAt,
                $completedAt);
            """;
        command.Parameters.AddWithValue("$id", record.Id);
        command.Parameters.AddWithValue("$deviceId", record.DeviceId);
        command.Parameters.AddWithValue("$rootId", record.RootId);
        command.Parameters.AddWithValue("$relativePath", record.RelativePath);
        command.Parameters.AddWithValue("$direction", record.Direction.ToString());
        command.Parameters.AddWithValue("$status", record.Status.ToString());
        command.Parameters.AddWithValue("$totalBytes", record.TotalBytes);
        command.Parameters.AddWithValue("$transferredBytes", record.TransferredBytes);
        command.Parameters.AddWithValue("$sha256", record.Sha256 is null ? DBNull.Value : record.Sha256);
        command.Parameters.AddWithValue("$overwrite", record.Overwrite ? 1 : 0);
        command.Parameters.AddWithValue("$errorCode", record.ErrorCode is null ? DBNull.Value : record.ErrorCode);
        command.Parameters.AddWithValue("$createdAt", FormatTimestamp(record.CreatedAtUtc));
        command.Parameters.AddWithValue("$updatedAt", FormatTimestamp(record.UpdatedAtUtc));
        command.Parameters.AddWithValue(
            "$completedAt",
            record.CompletedAtUtc is null ? DBNull.Value : FormatTimestamp(record.CompletedAtUtc.Value));
        await command.ExecuteNonQueryAsync(cancellationToken).ConfigureAwait(false);
    }

    public async Task<FileTransferRecord?> GetFileTransferAsync(
        string id,
        string deviceId,
        CancellationToken cancellationToken)
    {
        ArgumentException.ThrowIfNullOrWhiteSpace(id);
        ArgumentException.ThrowIfNullOrWhiteSpace(deviceId);

        await using var connection = await OpenAsync(cancellationToken).ConfigureAwait(false);
        await using var command = connection.CreateCommand();
        command.CommandText = """
            SELECT
                id,
                device_id,
                root_id,
                relative_path,
                direction,
                status,
                total_bytes,
                transferred_bytes,
                sha256,
                overwrite,
                error_code,
                created_at_utc,
                updated_at_utc,
                completed_at_utc
            FROM file_transfers
            WHERE id = $id AND device_id = $deviceId
            LIMIT 1;
            """;
        command.Parameters.AddWithValue("$id", id);
        command.Parameters.AddWithValue("$deviceId", deviceId);

        await using var reader = await command.ExecuteReaderAsync(cancellationToken).ConfigureAwait(false);
        return await reader.ReadAsync(cancellationToken).ConfigureAwait(false)
            ? ReadFileTransfer(reader)
            : null;
    }

    public async Task<IReadOnlyList<FileTransferRecord>> ListFileTransfersAsync(
        string deviceId,
        int limit,
        CancellationToken cancellationToken)
    {
        ArgumentException.ThrowIfNullOrWhiteSpace(deviceId);
        ArgumentOutOfRangeException.ThrowIfLessThan(limit, 1);

        var transfers = new List<FileTransferRecord>();
        await using var connection = await OpenAsync(cancellationToken).ConfigureAwait(false);
        await using var command = connection.CreateCommand();
        command.CommandText = """
            SELECT
                id,
                device_id,
                root_id,
                relative_path,
                direction,
                status,
                total_bytes,
                transferred_bytes,
                sha256,
                overwrite,
                error_code,
                created_at_utc,
                updated_at_utc,
                completed_at_utc
            FROM file_transfers
            WHERE device_id = $deviceId
            ORDER BY created_at_utc DESC, id DESC
            LIMIT $limit;
            """;
        command.Parameters.AddWithValue("$deviceId", deviceId);
        command.Parameters.AddWithValue("$limit", limit);

        await using var reader = await command.ExecuteReaderAsync(cancellationToken).ConfigureAwait(false);

        while (await reader.ReadAsync(cancellationToken).ConfigureAwait(false))
        {
            transfers.Add(ReadFileTransfer(reader));
        }

        return transfers;
    }

    public async Task<int> ClearFileTransfersAsync(
        string deviceId,
        CancellationToken cancellationToken)
    {
        ArgumentException.ThrowIfNullOrWhiteSpace(deviceId);

        await using var connection = await OpenAsync(cancellationToken).ConfigureAwait(false);
        await using var command = connection.CreateCommand();
        command.CommandText = """
            DELETE FROM file_transfers
            WHERE device_id = $deviceId
              AND status <> $inProgress;
            """;
        command.Parameters.AddWithValue("$deviceId", deviceId);
        command.Parameters.AddWithValue("$inProgress", FileTransferStatus.InProgress.ToString());
        return await command.ExecuteNonQueryAsync(cancellationToken).ConfigureAwait(false);
    }

    public async Task<bool> DeleteFileTransferAsync(
        string id,
        string deviceId,
        CancellationToken cancellationToken)
    {
        ArgumentException.ThrowIfNullOrWhiteSpace(id);
        ArgumentException.ThrowIfNullOrWhiteSpace(deviceId);

        await using var connection = await OpenAsync(cancellationToken).ConfigureAwait(false);
        await using var command = connection.CreateCommand();
        command.CommandText = """
            DELETE FROM file_transfers
            WHERE id = $id
              AND device_id = $deviceId
              AND status <> $inProgress;
            """;
        command.Parameters.AddWithValue("$id", id);
        command.Parameters.AddWithValue("$deviceId", deviceId);
        command.Parameters.AddWithValue("$inProgress", FileTransferStatus.InProgress.ToString());
        return await command.ExecuteNonQueryAsync(cancellationToken).ConfigureAwait(false) == 1;
    }

    public async Task<bool> UpdateFileTransferProgressAsync(
        string id,
        string deviceId,
        long transferredBytes,
        DateTimeOffset updatedAtUtc,
        CancellationToken cancellationToken)
    {
        ArgumentException.ThrowIfNullOrWhiteSpace(id);
        ArgumentException.ThrowIfNullOrWhiteSpace(deviceId);
        ArgumentOutOfRangeException.ThrowIfNegative(transferredBytes);

        await using var connection = await OpenAsync(cancellationToken).ConfigureAwait(false);
        await using var command = connection.CreateCommand();
        command.CommandText = """
            UPDATE file_transfers
            SET transferred_bytes = $transferredBytes, updated_at_utc = $updatedAt
            WHERE id = $id AND device_id = $deviceId AND status = 'InProgress';
            """;
        command.Parameters.AddWithValue("$transferredBytes", transferredBytes);
        command.Parameters.AddWithValue("$updatedAt", FormatTimestamp(updatedAtUtc));
        command.Parameters.AddWithValue("$id", id);
        command.Parameters.AddWithValue("$deviceId", deviceId);
        return await command.ExecuteNonQueryAsync(cancellationToken).ConfigureAwait(false) == 1;
    }

    public async Task<bool> CompleteFileTransferAsync(
        string id,
        string deviceId,
        long transferredBytes,
        DateTimeOffset completedAtUtc,
        CancellationToken cancellationToken)
    {
        ArgumentException.ThrowIfNullOrWhiteSpace(id);
        ArgumentException.ThrowIfNullOrWhiteSpace(deviceId);
        ArgumentOutOfRangeException.ThrowIfNegative(transferredBytes);

        await using var connection = await OpenAsync(cancellationToken).ConfigureAwait(false);
        await using var command = connection.CreateCommand();
        command.CommandText = """
            UPDATE file_transfers
            SET
                transferred_bytes = $transferredBytes,
                status = 'Completed',
                completed_at_utc = $completedAt,
                updated_at_utc = $completedAt
            WHERE id = $id AND device_id = $deviceId AND status = 'InProgress';
            """;
        command.Parameters.AddWithValue("$transferredBytes", transferredBytes);
        command.Parameters.AddWithValue("$completedAt", FormatTimestamp(completedAtUtc));
        command.Parameters.AddWithValue("$id", id);
        command.Parameters.AddWithValue("$deviceId", deviceId);
        return await command.ExecuteNonQueryAsync(cancellationToken).ConfigureAwait(false) == 1;
    }

    public async Task<bool> FailFileTransferAsync(
        string id,
        string deviceId,
        string errorCode,
        DateTimeOffset updatedAtUtc,
        CancellationToken cancellationToken)
    {
        ArgumentException.ThrowIfNullOrWhiteSpace(id);
        ArgumentException.ThrowIfNullOrWhiteSpace(deviceId);
        ArgumentException.ThrowIfNullOrWhiteSpace(errorCode);

        await using var connection = await OpenAsync(cancellationToken).ConfigureAwait(false);
        await using var command = connection.CreateCommand();
        command.CommandText = """
            UPDATE file_transfers
            SET status = 'Failed', error_code = $errorCode, updated_at_utc = $updatedAt
            WHERE id = $id AND device_id = $deviceId AND status = 'InProgress';
            """;
        command.Parameters.AddWithValue("$errorCode", errorCode);
        command.Parameters.AddWithValue("$updatedAt", FormatTimestamp(updatedAtUtc));
        command.Parameters.AddWithValue("$id", id);
        command.Parameters.AddWithValue("$deviceId", deviceId);
        return await command.ExecuteNonQueryAsync(cancellationToken).ConfigureAwait(false) == 1;
    }

    public async Task<bool> CancelFileTransferAsync(
        string id,
        string deviceId,
        DateTimeOffset updatedAtUtc,
        CancellationToken cancellationToken)
    {
        ArgumentException.ThrowIfNullOrWhiteSpace(id);
        ArgumentException.ThrowIfNullOrWhiteSpace(deviceId);

        await using var connection = await OpenAsync(cancellationToken).ConfigureAwait(false);
        await using var command = connection.CreateCommand();
        command.CommandText = """
            UPDATE file_transfers
            SET status = 'Cancelled', updated_at_utc = $updatedAt
            WHERE id = $id AND device_id = $deviceId AND status = 'InProgress';
            """;
        command.Parameters.AddWithValue("$updatedAt", FormatTimestamp(updatedAtUtc));
        command.Parameters.AddWithValue("$id", id);
        command.Parameters.AddWithValue("$deviceId", deviceId);
        return await command.ExecuteNonQueryAsync(cancellationToken).ConfigureAwait(false) == 1;
    }

    private static async Task ApplyVersion4Async(
        SqliteConnection connection,
        SqliteTransaction transaction,
        CancellationToken cancellationToken)
    {
        await using var command = connection.CreateCommand();
        command.Transaction = transaction;
        command.CommandText = """
            CREATE TABLE file_roots (
                id TEXT NOT NULL PRIMARY KEY,
                name TEXT NOT NULL,
                path TEXT NOT NULL COLLATE NOCASE UNIQUE,
                created_at_utc TEXT NOT NULL
            );

            CREATE TABLE file_transfers (
                id TEXT NOT NULL PRIMARY KEY,
                device_id TEXT NOT NULL,
                root_id TEXT NOT NULL,
                relative_path TEXT NOT NULL,
                direction TEXT NOT NULL,
                status TEXT NOT NULL,
                total_bytes INTEGER NOT NULL,
                transferred_bytes INTEGER NOT NULL,
                sha256 TEXT NULL,
                overwrite INTEGER NOT NULL,
                error_code TEXT NULL,
                created_at_utc TEXT NOT NULL,
                updated_at_utc TEXT NOT NULL,
                completed_at_utc TEXT NULL
            );

            CREATE INDEX ix_file_transfers_device_created_at_utc
                ON file_transfers (device_id, created_at_utc DESC);
            """;
        await command.ExecuteNonQueryAsync(cancellationToken).ConfigureAwait(false);
    }

    private static AuthorizedRoot ReadFileRoot(SqliteDataReader reader)
    {
        return new AuthorizedRoot(
            reader.GetString(0),
            reader.GetString(1),
            reader.GetString(2),
            ParseTimestamp(reader.GetString(3)));
    }

    private static FileTransferRecord ReadFileTransfer(SqliteDataReader reader)
    {
        return new FileTransferRecord(
            Id: reader.GetString(0),
            DeviceId: reader.GetString(1),
            RootId: reader.GetString(2),
            RelativePath: reader.GetString(3),
            Direction: Enum.Parse<FileTransferDirection>(reader.GetString(4), ignoreCase: false),
            Status: Enum.Parse<FileTransferStatus>(reader.GetString(5), ignoreCase: false),
            TotalBytes: reader.GetInt64(6),
            TransferredBytes: reader.GetInt64(7),
            Sha256: reader.IsDBNull(8) ? null : reader.GetString(8),
            Overwrite: reader.GetInt64(9) != 0,
            ErrorCode: reader.IsDBNull(10) ? null : reader.GetString(10),
            CreatedAtUtc: ParseTimestamp(reader.GetString(11)),
            UpdatedAtUtc: ParseTimestamp(reader.GetString(12)),
            CompletedAtUtc: reader.IsDBNull(13) ? null : ParseTimestamp(reader.GetString(13)));
    }

    private static void ValidateFileTransfer(FileTransferRecord record)
    {
        if (string.IsNullOrWhiteSpace(record.Id)
            || string.IsNullOrWhiteSpace(record.DeviceId)
            || string.IsNullOrWhiteSpace(record.RootId)
            || string.IsNullOrWhiteSpace(record.RelativePath)
            || !Enum.IsDefined(record.Direction)
            || !Enum.IsDefined(record.Status)
            || record.TotalBytes < 0
            || record.TransferredBytes < 0
            || record.TransferredBytes > record.TotalBytes
            || (record.Direction == FileTransferDirection.Upload && record.Sha256 is null)
            || (record.Direction == FileTransferDirection.Download && record.Sha256 is not null))
        {
            throw new ArgumentException("La transferencia de archivos no es válida.", nameof(record));
        }
    }
}
