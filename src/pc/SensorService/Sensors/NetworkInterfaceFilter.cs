using System.Net.NetworkInformation;
using System.Net.Sockets;

namespace ControlPc.SensorService.Sensors;

internal static class NetworkInterfaceFilter
{
    private const string NetworkIdentifierPrefix = "/nic/";

    public static bool IsActiveLanHardware(string hardwareIdentifier)
    {
        var networkInterfaceId = ExtractNetworkInterfaceId(hardwareIdentifier);

        if (networkInterfaceId is null)
        {
            return false;
        }

        try
        {
            var networkInterface = NetworkInterface.GetAllNetworkInterfaces()
                .FirstOrDefault(item => string.Equals(item.Id, networkInterfaceId, StringComparison.OrdinalIgnoreCase));

            if (networkInterface is null)
            {
                return false;
            }

            var hasIPv4Gateway = networkInterface.GetIPProperties().GatewayAddresses
                .Any(gateway => gateway.Address.AddressFamily == AddressFamily.InterNetwork);

            return IsUsable(
                networkInterface.OperationalStatus,
                networkInterface.NetworkInterfaceType,
                hasIPv4Gateway);
        }
        catch (NetworkInformationException)
        {
            return false;
        }
    }

    public static string? ExtractNetworkInterfaceId(string hardwareIdentifier)
    {
        if (!hardwareIdentifier.StartsWith(NetworkIdentifierPrefix, StringComparison.OrdinalIgnoreCase))
        {
            return null;
        }

        var encodedId = hardwareIdentifier[NetworkIdentifierPrefix.Length..];

        if (string.IsNullOrWhiteSpace(encodedId))
        {
            return null;
        }

        try
        {
            return Uri.UnescapeDataString(encodedId);
        }
        catch (UriFormatException)
        {
            return null;
        }
    }

    public static bool IsUsable(
        OperationalStatus status,
        NetworkInterfaceType networkInterfaceType,
        bool hasIPv4Gateway)
    {
        if (status != OperationalStatus.Up || !hasIPv4Gateway)
        {
            return false;
        }

        return networkInterfaceType is
            NetworkInterfaceType.Ethernet or
            NetworkInterfaceType.GigabitEthernet or
            NetworkInterfaceType.Wireless80211;
    }
}
