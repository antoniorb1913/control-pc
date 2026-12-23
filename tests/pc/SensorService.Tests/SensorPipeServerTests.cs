using System.Diagnostics;
using System.IO.Pipes;
using System.Security.AccessControl;
using System.Security.Principal;
using ControlPc.Core.Ipc;
using ControlPc.Core.Sensors;
using ControlPc.SensorService.Ipc;
using ControlPc.SensorService.Sensors;
using Microsoft.Extensions.Logging.Abstractions;

namespace ControlPc.SensorService.Tests;

public sealed class SensorPipeServerTests
{
    [Fact]
    public async Task ClientCanQueryCatalogSnapshotAndStatus()
    {
        var pipeName = NewPipeName();
        var descriptor = TestSensors.Descriptor();
        var source = new FakeSensorSource().Enqueue(TestSensors.Ok(descriptor, 42.5f));
        var runtime = new SensorRuntime(
            source,
            new SensorServiceOptions(),
            NullLogger<SensorRuntime>.Instance);
        await runtime.RefreshAsync(CancellationToken.None);

        var server = new SensorPipeServer(
            new SensorRequestDispatcher(runtime),
            NullLogger<SensorPipeServer>.Instance,
            pipeName,
            _ => true);
        var client = new SensorPipeClient(pipeName);
        var started = false;

        try
        {
            await server.StartAsync(CancellationToken.None);
            started = true;

            using var timeout = new CancellationTokenSource(TimeSpan.FromSeconds(10));
            await client.ConnectAsync(timeout.Token);

            var status = await client.GetStatusAsync(timeout.Token);
            var catalog = await client.GetCatalogAsync(timeout.Token);
            var snapshot = await client.GetSnapshotAsync(timeout.Token);

            Assert.Equal("Fake source", status.SourceName);
            Assert.True(status.IsInitialized);
            Assert.Equal(1, status.SensorCount);
            Assert.Equal(descriptor, Assert.Single(catalog.Sensors));
            var reading = Assert.Single(snapshot.Readings);
            Assert.Equal(SensorState.Ok, reading.State);
            Assert.Equal(42.5f, reading.Value);
        }
        finally
        {
            await client.DisposeAsync();

            if (started)
            {
                await server.StopAsync(CancellationToken.None).WaitAsync(TimeSpan.FromSeconds(10));
            }

            server.Dispose();
        }
    }

    [Fact]
    public async Task StoppingTheServerClosesAnIdleClient()
    {
        var pipeName = NewPipeName();
        var source = new FakeSensorSource();
        var runtime = new SensorRuntime(
            source,
            new SensorServiceOptions(),
            NullLogger<SensorRuntime>.Instance);
        var server = new SensorPipeServer(
            new SensorRequestDispatcher(runtime),
            NullLogger<SensorPipeServer>.Instance,
            pipeName,
            _ => true);
        var clientStream = new NamedPipeClientStream(
            ".",
            pipeName,
            PipeDirection.InOut,
            PipeOptions.Asynchronous);
        var started = false;

        try
        {
            await server.StartAsync(CancellationToken.None);
            started = true;

            using var timeout = new CancellationTokenSource(TimeSpan.FromSeconds(10));
            await clientStream.ConnectAsync(timeout.Token);
            await server.StopAsync(CancellationToken.None).WaitAsync(TimeSpan.FromSeconds(10));
        }
        finally
        {
            await clientStream.DisposeAsync();

            if (started)
            {
                server.Dispose();
            }
        }
    }

    [Fact]
    public async Task TwoClientsCanQueryAtTheSameTime()
    {
        var pipeName = NewPipeName();
        var descriptor = TestSensors.Descriptor();
        var source = new FakeSensorSource().Enqueue(TestSensors.Ok(descriptor, 42.5f));
        var runtime = new SensorRuntime(
            source,
            new SensorServiceOptions(),
            NullLogger<SensorRuntime>.Instance);
        await runtime.RefreshAsync(CancellationToken.None);

        var server = new SensorPipeServer(
            new SensorRequestDispatcher(runtime),
            NullLogger<SensorPipeServer>.Instance,
            pipeName,
            _ => true);
        var firstClient = new SensorPipeClient(pipeName);
        var secondClient = new SensorPipeClient(pipeName);
        var started = false;

        try
        {
            await server.StartAsync(CancellationToken.None);
            started = true;

            using var timeout = new CancellationTokenSource(TimeSpan.FromSeconds(10));
            await firstClient.ConnectAsync(timeout.Token);
            await secondClient.ConnectAsync(timeout.Token);

            var statuses = await Task.WhenAll(
                firstClient.GetStatusAsync(timeout.Token),
                secondClient.GetStatusAsync(timeout.Token));

            Assert.All(statuses, status => Assert.Equal(1, status.SensorCount));
        }
        finally
        {
            await firstClient.DisposeAsync();
            await secondClient.DisposeAsync();

            if (started)
            {
                await server.StopAsync(CancellationToken.None).WaitAsync(TimeSpan.FromSeconds(10));
            }

            server.Dispose();
        }
    }

    [Fact]
    public void PipeSecurityOnlyAllowsTheServiceAccountAndInteractiveUsers()
    {
        var security = SensorPipeServer.CreatePipeSecurity();
        var rules = security
            .GetAccessRules(includeExplicit: true, includeInherited: true, targetType: typeof(SecurityIdentifier))
            .Cast<PipeAccessRule>()
            .ToList();
        using var identity = WindowsIdentity.GetCurrent();
        var currentUser = Assert.IsType<SecurityIdentifier>(identity.User);
        var interactive = new SecurityIdentifier(WellKnownSidType.InteractiveSid, null);
        var everyone = new SecurityIdentifier(WellKnownSidType.WorldSid, null);

        Assert.Contains(
            rules,
            rule => rule.AccessControlType == AccessControlType.Allow &&
                    rule.IdentityReference.Equals(currentUser) &&
                    rule.PipeAccessRights == PipeAccessRights.FullControl);
        Assert.Contains(
            rules,
            rule => rule.AccessControlType == AccessControlType.Allow &&
                    rule.IdentityReference.Equals(interactive) &&
                    rule.PipeAccessRights == (PipeAccessRights.ReadWrite | PipeAccessRights.Synchronize));
        Assert.DoesNotContain(
            rules,
            rule => rule.AccessControlType == AccessControlType.Allow &&
                    rule.IdentityReference.Equals(everyone));
    }

    [Fact]
    public async Task SessionGuardReadsTheClientSessionAndRejectsOtherSessions()
    {
        var pipeName = NewPipeName();
        using var server = new NamedPipeServerStream(
            pipeName,
            PipeDirection.InOut,
            1,
            PipeTransmissionMode.Byte,
            PipeOptions.Asynchronous);
        using var client = new NamedPipeClientStream(
            ".",
            pipeName,
            PipeDirection.InOut,
            PipeOptions.Asynchronous);
        var accept = server.WaitForConnectionAsync();
        using var timeout = new CancellationTokenSource(TimeSpan.FromSeconds(10));

        await client.ConnectAsync(timeout.Token);
        await accept.WaitAsync(timeout.Token);

        var currentSessionId = (uint)Process.GetCurrentProcess().SessionId;
        Assert.True(PipeClientSessionGuard.TryGetClientSessionId(server.SafePipeHandle, out var clientSessionId));
        Assert.Equal(currentSessionId, clientSessionId);
        Assert.True(PipeClientSessionGuard.IsAllowed(clientSessionId, currentSessionId));
        Assert.False(PipeClientSessionGuard.IsAllowed(clientSessionId, currentSessionId + 1u));
        Assert.False(PipeClientSessionGuard.IsAllowed(clientSessionId, uint.MaxValue));
    }

    [Fact]
    public async Task RejectedSessionClientCannotQueryTheService()
    {
        var pipeName = NewPipeName();
        var runtime = new SensorRuntime(
            new FakeSensorSource(),
            new SensorServiceOptions(),
            NullLogger<SensorRuntime>.Instance);
        var server = new SensorPipeServer(
            new SensorRequestDispatcher(runtime),
            NullLogger<SensorPipeServer>.Instance,
            pipeName,
            _ => false);
        var client = new SensorPipeClient(pipeName);
        var started = false;

        try
        {
            await server.StartAsync(CancellationToken.None);
            started = true;

            using var timeout = new CancellationTokenSource(TimeSpan.FromSeconds(10));
            await Assert.ThrowsAsync<IOException>(async () =>
            {
                await client.ConnectAsync(timeout.Token);
                await client.GetStatusAsync(timeout.Token);
            });
        }
        finally
        {
            await client.DisposeAsync();

            if (started)
            {
                await server.StopAsync(CancellationToken.None).WaitAsync(TimeSpan.FromSeconds(10));
            }

            server.Dispose();
        }
    }

    private static string NewPipeName() =>
        $"ControlPc.SensorService.Tests.{Guid.NewGuid():N}";
}
