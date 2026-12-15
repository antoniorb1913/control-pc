using System.Globalization;
using System.Management;
using System.Net;
using System.Net.NetworkInformation;
using System.Net.Sockets;
using Microsoft.Win32;

namespace ControlPc.DesktopAgent.Network;

internal static class AgentNetworkProbe
{
    private const string NetworkProfileQuery =
        "SELECT InterfaceIndex, NetworkCategory FROM MSFT_NetConnectionProfile";

    private const string FirewallServiceQuery =
        "SELECT State FROM Win32_Service WHERE Name = 'mpssvc'";

    public static AgentNetworkEvaluation Evaluate()
    {
        Dictionary<int, AgentNetworkCategory> networkCategories;

        try
        {
            networkCategories = ReadNetworkCategories();
        }
        catch (ManagementException)
        {
            return Blocked(
                AgentNetworkCategory.Unknown,
                firewallEnabled: false,
                "No se pudo comprobar el perfil de red de Windows. La API local no se expone.");
        }

        var firewallServiceRunning = IsFirewallServiceRunning();
        var candidates = new List<NetworkCandidate>();
        var sawLanInterface = false;
        var sawPublicNetwork = false;
        var sawUnknownProfile = false;
        var sawDisabledFirewall = false;

        foreach (var networkInterface in NetworkInterface.GetAllNetworkInterfaces())
        {
            if (networkInterface.OperationalStatus != OperationalStatus.Up
                || networkInterface.NetworkInterfaceType is not (
                    NetworkInterfaceType.Ethernet
                    or NetworkInterfaceType.GigabitEthernet
                    or NetworkInterfaceType.Wireless80211))
            {
                continue;
            }

            var ipProperties = networkInterface.GetIPProperties();

            if (!ipProperties.GatewayAddresses.Any(
                    gateway => gateway.Address.AddressFamily == AddressFamily.InterNetwork
                        && !IPAddress.Any.Equals(gateway.Address)))
            {
                continue;
            }

            var address = ipProperties.UnicastAddresses
                .Select(unicast => unicast.Address)
                .FirstOrDefault(candidate =>
                    candidate.AddressFamily == AddressFamily.InterNetwork
                    && IsPrivateLanAddress(candidate));

            if (address is null)
            {
                continue;
            }

            int interfaceIndex;

            try
            {
                interfaceIndex = ipProperties.GetIPv4Properties().Index;
            }
            catch (NetworkInformationException)
            {
                continue;
            }

            sawLanInterface = true;

            if (!networkCategories.TryGetValue(interfaceIndex, out var category))
            {
                sawUnknownProfile = true;
                continue;
            }

            if (category == AgentNetworkCategory.Public)
            {
                sawPublicNetwork = true;
                continue;
            }

            var firewallEnabled = firewallServiceRunning && IsFirewallEnabled(category);

            if (category is AgentNetworkCategory.Private or AgentNetworkCategory.Domain)
            {
                if (!firewallEnabled)
                {
                    sawDisabledFirewall = true;
                    continue;
                }

                candidates.Add(new NetworkCandidate(
                    networkInterface,
                    address,
                    interfaceIndex,
                    category,
                    firewallEnabled));
            }
        }

        if (candidates.Count > 0)
        {
            var selected = candidates
                .OrderBy(candidate => candidate.NetworkInterface.NetworkInterfaceType == NetworkInterfaceType.Wireless80211)
                .ThenBy(candidate => candidate.InterfaceIndex)
                .First();

            return new AgentNetworkEvaluation(
                CanExposeApi: true,
                selected.Address,
                selected.NetworkInterface.Id,
                selected.InterfaceIndex,
                selected.NetworkInterface.Name,
                selected.Category,
                selected.FirewallEnabled,
                "Red privada detectada. La API local se expone solo en esta interfaz.");
        }

        if (sawPublicNetwork)
        {
            return Blocked(
                AgentNetworkCategory.Public,
                firewallEnabled: firewallServiceRunning,
                "La red activa está configurada como pública. La API local no se expone.");
        }

        if (sawDisabledFirewall)
        {
            return Blocked(
                AgentNetworkCategory.Private,
                firewallEnabled: false,
                "El firewall de Windows no está activado para este perfil de red. La API local no se expone.");
        }

        if (sawUnknownProfile)
        {
            return Blocked(
                AgentNetworkCategory.Unknown,
                firewallEnabled: false,
                "No se pudo comprobar el perfil de red de Windows. La API local no se expone.");
        }

        return Blocked(
            AgentNetworkCategory.Unknown,
            firewallEnabled: firewallServiceRunning,
            sawLanInterface
                ? "No se encontró una red privada local utilizable. La API local no se expone."
                : "No hay ninguna red local activa. La API local no se expone.");
    }

    private static bool IsPrivateLanAddress(IPAddress address)
    {
        var bytes = address.GetAddressBytes();

        return bytes[0] == 10
            || (bytes[0] == 172 && bytes[1] is >= 16 and <= 31)
            || (bytes[0] == 192 && bytes[1] == 168);
    }

    private static Dictionary<int, AgentNetworkCategory> ReadNetworkCategories()
    {
        var categories = new Dictionary<int, AgentNetworkCategory>();
        using var searcher = new ManagementObjectSearcher("root\\StandardCimv2", NetworkProfileQuery);
        using var results = searcher.Get();

        foreach (ManagementObject profile in results)
        {
            using (profile)
            {
                var interfaceIndex = Convert.ToInt32(
                    profile["InterfaceIndex"],
                    CultureInfo.InvariantCulture);
                var categoryValue = Convert.ToUInt32(
                    profile["NetworkCategory"],
                    CultureInfo.InvariantCulture);

                categories[interfaceIndex] = categoryValue switch
                {
                    0 => AgentNetworkCategory.Public,
                    1 => AgentNetworkCategory.Private,
                    2 => AgentNetworkCategory.Domain,
                    _ => AgentNetworkCategory.Unknown
                };
            }
        }

        return categories;
    }

    private static bool IsFirewallServiceRunning()
    {
        try
        {
            using var searcher = new ManagementObjectSearcher("root\\CIMV2", FirewallServiceQuery);
            using var results = searcher.Get();

            foreach (ManagementObject service in results)
            {
                using (service)
                {
                    return string.Equals(
                        Convert.ToString(service["State"], CultureInfo.InvariantCulture),
                        "Running",
                        StringComparison.OrdinalIgnoreCase);
                }
            }

            return false;
        }
        catch (ManagementException)
        {
            return false;
        }
    }

    private static bool IsFirewallEnabled(AgentNetworkCategory category)
    {
        var profileName = category switch
        {
            AgentNetworkCategory.Domain => "DomainProfile",
            AgentNetworkCategory.Public => "PublicProfile",
            _ => "StandardProfile"
        };

        var path = $@"SYSTEM\CurrentControlSet\Services\SharedAccess\Parameters\FirewallPolicy\{profileName}";
        var value = Registry.GetValue($@"HKEY_LOCAL_MACHINE\{path}", "EnableFirewall", defaultValue: null);
        return value is int enabled && enabled == 1;
    }

    private static AgentNetworkEvaluation Blocked(
        AgentNetworkCategory category,
        bool firewallEnabled,
        string message)
    {
        return new AgentNetworkEvaluation(
            CanExposeApi: false,
            Address: null,
            InterfaceId: null,
            InterfaceIndex: 0,
            InterfaceName: null,
            category,
            firewallEnabled,
            message);
    }

    private sealed record NetworkCandidate(
        NetworkInterface NetworkInterface,
        IPAddress Address,
        int InterfaceIndex,
        AgentNetworkCategory Category,
        bool FirewallEnabled);
}
