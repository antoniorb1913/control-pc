using System.IO;
using ControlPc.CleanupHelper;
using ControlPc.DesktopAgent.Cleanup;

namespace ControlPc.DesktopAgent.Tests;

public sealed class CleanupHelperClientTests
{
    [Fact]
    public async Task PreviewsAndCleansTheHelperFolderOverThePipe()
    {
        await using var context = await HelperContext.StartAsync();
        var first = Path.Combine(context.Directory.Path, "primero.txt");
        var nestedDirectory = Path.Combine(context.Directory.Path, "subcarpeta");
        var second = Path.Combine(nestedDirectory, "segundo.txt");
        Directory.CreateDirectory(nestedDirectory);
        File.WriteAllBytes(first, new byte[4]);
        File.WriteAllBytes(second, new byte[6]);

        var preview = await context.Client.PreviewAsync(CancellationToken.None);

        Assert.True(preview.Available);
        Assert.Equal(2, preview.Files);
        Assert.Equal(10, preview.Bytes);
        Assert.True(File.Exists(first));

        var outcome = await context.Client.CleanAsync(CancellationToken.None);

        Assert.True(outcome.Success);
        Assert.True(outcome.Available);
        Assert.Equal(2, outcome.DeletedFiles);
        Assert.Equal(10, outcome.DeletedBytes);
        Assert.Equal(0, outcome.SkippedFiles);
        Assert.False(File.Exists(first));
        Assert.False(File.Exists(second));
        Assert.True(Directory.Exists(context.Directory.Path));

        var secondPreview = await context.Client.PreviewAsync(CancellationToken.None);
        Assert.True(secondPreview.Available);
        Assert.Equal(0, secondPreview.Files);
        Assert.Equal(0, secondPreview.Bytes);
    }

    [Fact]
    public async Task ReportsHelperUnavailableWhenThePipeDoesNotExist()
    {
        var pipeName = $"ControlPc.CleanupHelper.Tests.{Guid.NewGuid():N}";
        var client = new CleanupHelperClient(pipeName);

        var preview = await client.PreviewAsync(CancellationToken.None);

        Assert.False(preview.Available);
        Assert.Contains("ayudante", preview.Message, StringComparison.OrdinalIgnoreCase);
    }

    [Fact]
    public async Task DoesNotCleanWhenTheClientIsRejectedByTheSessionGuard()
    {
        await using var context = await HelperContext.StartAsync(allowClient: false);
        var filePath = Path.Combine(context.Directory.Path, "no-borrar.txt");
        File.WriteAllBytes(filePath, new byte[4]);

        var outcome = await context.Client.CleanAsync(CancellationToken.None);

        Assert.False(outcome.Success);
        Assert.False(outcome.Available);
        Assert.True(File.Exists(filePath));
    }

    private sealed class HelperContext : IAsyncDisposable
    {
        private readonly CleanupPipeServer _server;
        private readonly CancellationTokenSource _cancellation;
        private readonly Task _run;

        private HelperContext(
            TemporaryDirectory directory,
            CleanupHelperClient client,
            CleanupPipeServer server,
            CancellationTokenSource cancellation,
            Task run)
        {
            Directory = directory;
            Client = client;
            _server = server;
            _cancellation = cancellation;
            _run = run;
        }

        public TemporaryDirectory Directory { get; }

        public CleanupHelperClient Client { get; }

        public static async Task<HelperContext> StartAsync(bool allowClient = true)
        {
            var directory = new TemporaryDirectory();
            var pipeName = $"ControlPc.CleanupHelper.Tests.{Guid.NewGuid():N}";
            var server = new CleanupPipeServer(directory.Path, pipeName, _ => allowClient);
            var cancellation = new CancellationTokenSource();
            var run = server.RunAsync(cancellation.Token);

            try
            {
                await server.Started.WaitAsync(TimeSpan.FromSeconds(5)).ConfigureAwait(false);
            }
            catch
            {
                cancellation.Cancel();
                cancellation.Dispose();
                server.Dispose();
                directory.Dispose();
                throw;
            }

            return new HelperContext(
                directory,
                new CleanupHelperClient(pipeName),
                server,
                cancellation,
                run);
        }

        public async ValueTask DisposeAsync()
        {
            _cancellation.Cancel();

            try
            {
                await _run.ConfigureAwait(false);
            }
            catch (OperationCanceledException)
            {
                // El servidor cancelado termina así al desmontar el test.
            }

            _server.Dispose();
            _cancellation.Dispose();
            Directory.Dispose();
        }
    }
}
