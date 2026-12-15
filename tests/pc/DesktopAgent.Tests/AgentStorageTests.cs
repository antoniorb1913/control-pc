using System.IO;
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
        Assert.Equal(1, version);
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
            command.CommandText = "PRAGMA user_version = 2;";
            await command.ExecuteNonQueryAsync();
        }

        var reopenedStorage = new AgentStorage(databasePath);
        var exception = await Assert.ThrowsAsync<InvalidOperationException>(
            () => reopenedStorage.InitializeAsync(CancellationToken.None));
        Assert.Contains("versión más nueva", exception.Message, StringComparison.Ordinal);
    }
}
