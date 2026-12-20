using System.IO;
using ControlPc.DesktopAgent.Alerts;
using ControlPc.DesktopAgent.Devices;
using ControlPc.DesktopAgent.Files;
using ControlPc.DesktopAgent.History;
using ControlPc.DesktopAgent.Storage;
using Microsoft.Data.Sqlite;

namespace ControlPc.DesktopAgent.Tests;

public sealed class AgentStorageTests
{
    [Fact]
    public async Task InitializeCreatesVersionedWalSchemaIdempotently()
    {
        using var directory = new TemporaryDirectory();
        var databasePath = Path.Combine(directory.Path, "agent.db");
        var storage = new AgentStorage(databasePath);

        await storage.InitializeAsync(CancellationToken.None);
        await storage.InitializeAsync(CancellationToken.None);

        await using var connection = new SqliteConnection(new SqliteConnectionStringBuilder
        {
            DataSource = databasePath
        }.ToString());
        await connection.OpenAsync();

        await using var journalCommand = connection.CreateCommand();
        journalCommand.CommandText = "PRAGMA journal_mode;";
        var journalMode = Convert.ToString(await journalCommand.ExecuteScalarAsync(), System.Globalization.CultureInfo.InvariantCulture);

        await using var versionCommand = connection.CreateCommand();
        versionCommand.CommandText = "PRAGMA user_version;";
        var version = Convert.ToInt32(await versionCommand.ExecuteScalarAsync(), System.Globalization.CultureInfo.InvariantCulture);

        Assert.Equal("wal", journalMode, ignoreCase: true);
        Assert.Equal(4, version);
    }

    [Fact]
    public async Task InitializeRejectsDatabaseFromNewerAgentVersion()
    {
        using var directory = new TemporaryDirectory();
        var databasePath = Path.Combine(directory.Path, "agent.db");
        var storage = new AgentStorage(databasePath);
        await storage.InitializeAsync(CancellationToken.None);

        await using (var connection = new SqliteConnection(new SqliteConnectionStringBuilder
        {
            DataSource = databasePath
        }.ToString()))
        {
            await connection.OpenAsync();
            await using var command = connection.CreateCommand();
            command.CommandText = "PRAGMA user_version = 5;";
            await command.ExecuteNonQueryAsync();
        }

        var reopenedStorage = new AgentStorage(databasePath);
        var exception = await Assert.ThrowsAsync<InvalidOperationException>(
            () => reopenedStorage.InitializeAsync(CancellationToken.None));
        Assert.Contains("versión más nueva", exception.Message, StringComparison.Ordinal);
    }

    [Fact]
    public async Task MigratesVersion1DatabaseWithoutLosingDevices()
    {
        using var directory = new TemporaryDirectory();
        var databasePath = Path.Combine(directory.Path, "agent.db");
        var storage = new AgentStorage(databasePath);
        await storage.InitializeAsync(CancellationToken.None);
        await storage.AddDeviceAsync(
            new DeviceRecord(
                "device-1",
                "Móvil",
                "token-hash",
                DevicePermissions.Monitor,
                new DateTimeOffset(2026, 12, 15, 12, 0, 0, TimeSpan.Zero),
                null),
            CancellationToken.None);

        await using (var connection = new SqliteConnection(new SqliteConnectionStringBuilder
        {
            DataSource = databasePath
        }.ToString()))
        {
            await connection.OpenAsync();
            await using var command = connection.CreateCommand();
            command.CommandText = """
                DROP TABLE alert_events;
                DROP TABLE history_buckets;
                DROP TABLE file_transfers;
                DROP TABLE file_roots;
                PRAGMA user_version = 1;
                """;
            await command.ExecuteNonQueryAsync();
        }

        var reopenedStorage = new AgentStorage(databasePath);
        await reopenedStorage.InitializeAsync(CancellationToken.None);
        var device = await reopenedStorage.GetActiveDeviceByTokenHashAsync("token-hash", CancellationToken.None);
        var bucketStart = new DateTimeOffset(2026, 12, 15, 12, 0, 0, TimeSpan.Zero);
        await reopenedStorage.SaveHistoryBucketsAsync(
            [new HistoryBucket("cpu-temp", bucketStart, 60, 1, 40, 40, 40)],
            CancellationToken.None);
        var points =
            await reopenedStorage.ReadHistorySeriesAsync(
                "cpu-temp",
                bucketStart,
                bucketStart.AddMinutes(1),
                60,
                60,
                CancellationToken.None);

        Assert.NotNull(device);
        Assert.Equal("Móvil", device.Name);
        Assert.Single(points);
    }

    [Fact]
    public async Task MigratesVersion2DatabaseAndAddsAlertEvents()
    {
        using var directory = new TemporaryDirectory();
        var databasePath = Path.Combine(directory.Path, "agent.db");
        var storage = new AgentStorage(databasePath);
        await storage.InitializeAsync(CancellationToken.None);

        await using (var connection = new SqliteConnection(new SqliteConnectionStringBuilder
        {
            DataSource = databasePath
        }.ToString()))
        {
            await connection.OpenAsync();
            await using var command = connection.CreateCommand();
            command.CommandText = """
                DROP TABLE alert_events;
                DROP TABLE file_transfers;
                DROP TABLE file_roots;
                PRAGMA user_version = 2;
                """;
            await command.ExecuteNonQueryAsync();
        }

        var reopenedStorage = new AgentStorage(databasePath);
        await reopenedStorage.InitializeAsync(CancellationToken.None);
        var occurredAt = new DateTimeOffset(2026, 12, 15, 12, 0, 0, TimeSpan.Zero);
        await reopenedStorage.SaveAlertEventsAsync(
            [
                new AlertEvent(
                    0,
                    "cpu-high",
                    "CPU alta",
                    "cpu-temp",
                    AlertEventKind.Raised,
                    AlertComparison.Above,
                    80,
                    84,
                    occurredAt,
                    false),
            ],
            CancellationToken.None);

        var events = await reopenedStorage.ReadAlertEventsAsync(0, 10, CancellationToken.None);

        var alertEvent = Assert.Single(events);
        Assert.Equal("cpu-high", alertEvent.RuleId);
        Assert.Equal(AlertEventKind.Raised, alertEvent.Kind);
    }

    [Fact]
    public async Task MigratesVersion3DatabaseAndAddsFileTables()
    {
        using var directory = new TemporaryDirectory();
        var databasePath = Path.Combine(directory.Path, "agent.db");
        var storage = new AgentStorage(databasePath);
        await storage.InitializeAsync(CancellationToken.None);

        await using (var connection = new SqliteConnection(new SqliteConnectionStringBuilder
        {
            DataSource = databasePath
        }.ToString()))
        {
            await connection.OpenAsync();
            await using var command = connection.CreateCommand();
            command.CommandText = """
                DROP TABLE file_transfers;
                DROP TABLE file_roots;
                PRAGMA user_version = 3;
                """;
            await command.ExecuteNonQueryAsync();
        }

        var reopenedStorage = new AgentStorage(databasePath);
        await reopenedStorage.InitializeAsync(CancellationToken.None);
        var root = new AuthorizedRoot(
            "root-1",
            "Descargas",
            directory.Path,
            new DateTimeOffset(2026, 12, 15, 12, 0, 0, TimeSpan.Zero));
        var added = await reopenedStorage.AddFileRootAsync(root, CancellationToken.None);
        var roots = await reopenedStorage.ListFileRootsAsync(CancellationToken.None);

        Assert.True(added);
        var saved = Assert.Single(roots);
        Assert.Equal("Descargas", saved.Name);
    }
}
