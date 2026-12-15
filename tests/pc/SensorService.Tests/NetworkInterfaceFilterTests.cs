using System.Net.NetworkInformation;
using ControlPc.SensorService.Sensors;

namespace ControlPc.SensorService.Tests;

public sealed class NetworkInterfaceFilterTests
{
    [Theory]
    [InlineData(OperationalStatus.Up, NetworkInterfaceType.Ethernet, true, true)]
    [InlineData(OperationalStatus.Up, NetworkInterfaceType.GigabitEthernet, true, true)]
    [InlineData(OperationalStatus.Up, NetworkInterfaceType.Wireless80211, true, true)]
    [InlineData(OperationalStatus.Down, NetworkInterfaceType.Ethernet, true, false)]
    [InlineData(OperationalStatus.Up, NetworkInterfaceType.Ethernet, false, false)]
    [InlineData(OperationalStatus.Up, NetworkInterfaceType.Tunnel, true, false)]
    [InlineData(OperationalStatus.Up, NetworkInterfaceType.Loopback, true, false)]
    public void IsUsableOnlyForActiveLanInterfacesWithAnIPv4Gateway(
        OperationalStatus status,
        NetworkInterfaceType type,
        bool hasIPv4Gateway,
        bool expected)
    {
        Assert.Equal(expected, NetworkInterfaceFilter.IsUsable(status, type, hasIPv4Gateway));
    }

    [Fact]
    public void ExtractsTheUrlEncodedNetworkInterfaceId()
    {
        var id = NetworkInterfaceFilter.ExtractNetworkInterfaceId(
            "/nic/%7B12345678-1234-1234-1234-1234567890AB%7D");

        Assert.Equal("{12345678-1234-1234-1234-1234567890AB}", id);
    }

    [Fact]
    public void ReturnsNullForNonNetworkHardwareIdentifiers()
    {
        Assert.Null(NetworkInterfaceFilter.ExtractNetworkInterfaceId("/gpu-nvidia/0"));
    }
}
