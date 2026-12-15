using System.Net;
using Makaretu.Dns;

namespace ControlPc.DesktopAgent.Network;

internal sealed class AgentMdnsAdvertiser : IDisposable
{
    private readonly MulticastService _mdns;
    private readonly ServiceDiscovery _discovery;
    private readonly ServiceProfile _profile;
    private bool _started;
    private bool _disposed;

    public AgentMdnsAdvertiser(
        IPAddress address,
        string interfaceId,
        int port,
        string instanceName,
        string hostName)
    {
        ArgumentNullException.ThrowIfNull(address);
        ArgumentException.ThrowIfNullOrWhiteSpace(interfaceId);
        ArgumentOutOfRangeException.ThrowIfLessThan(port, 1);
        ArgumentOutOfRangeException.ThrowIfGreaterThan(port, ushort.MaxValue);
        ArgumentException.ThrowIfNullOrWhiteSpace(instanceName);
        ArgumentException.ThrowIfNullOrWhiteSpace(hostName);

        _mdns = new MulticastService(
            networkInterfaces => networkInterfaces.Where(
                networkInterface => string.Equals(
                    networkInterface.Id,
                    interfaceId,
                    StringComparison.OrdinalIgnoreCase)));
        _discovery = new ServiceDiscovery(_mdns);
        _profile = new ServiceProfile(
            new DomainName(instanceName),
            new DomainName(AgentDefaults.MdnsServiceType),
            (ushort)port,
            new[] { address });
        _profile.HostName = new DomainName(hostName);
        _profile.AddProperty("v", AgentDefaults.QrPayloadVersion);
        _profile.AddProperty("api", ControlPc.Core.ProductInfo.ApiVersion);
    }

    public void Start()
    {
        ObjectDisposedException.ThrowIf(_disposed, this);

        if (_started)
        {
            return;
        }

        _discovery.Advertise(_profile);

        try
        {
            _mdns.Start();
            _started = true;
            _discovery.Announce(_profile);
        }
        catch
        {
            Stop();
            throw;
        }
    }

    public void Stop()
    {
        if (!_started)
        {
            return;
        }

        _started = false;

        try
        {
            _discovery.Unadvertise(_profile);
        }
        finally
        {
            _mdns.Stop();
        }
    }

    public void Dispose()
    {
        if (_disposed)
        {
            return;
        }

        _disposed = true;

        try
        {
            Stop();
        }
        finally
        {
            _discovery.Dispose();
            _mdns.Dispose();
        }
    }
}
