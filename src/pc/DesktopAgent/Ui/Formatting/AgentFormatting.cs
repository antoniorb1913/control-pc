using System.Globalization;
using ControlPc.DesktopAgent.Devices;
using ControlPc.DesktopAgent.Network;

namespace ControlPc.DesktopAgent.Ui.Formatting;

internal static class AgentFormatting
{
    private static readonly CultureInfo SpanishCulture = CultureInfo.GetCultureInfo("es-ES");

    public static string NetworkCategory(AgentNetworkCategory category)
    {
        return category switch
        {
            AgentNetworkCategory.Private => "Privada",
            AgentNetworkCategory.Domain => "Dominio",
            AgentNetworkCategory.Public => "Pública",
            _ => "Desconocida"
        };
    }

    public static string Permissions(DevicePermissions permissions)
    {
        var labels = new List<string>(3);

        if ((permissions & DevicePermissions.Monitor) == DevicePermissions.Monitor)
        {
            labels.Add("Monitorización");
        }

        if ((permissions & DevicePermissions.Files) == DevicePermissions.Files)
        {
            labels.Add("Archivos");
        }

        if ((permissions & DevicePermissions.Cleanup) == DevicePermissions.Cleanup)
        {
            labels.Add("Limpieza");
        }

        return labels.Count == 0 ? "Sin permisos" : string.Join(", ", labels);
    }

    public static string LocalDateTime(DateTimeOffset value)
    {
        return value.ToLocalTime().ToString("g", SpanishCulture);
    }

    public static string LocalTime(DateTimeOffset value)
    {
        return value.ToLocalTime().ToString("HH:mm:ss", SpanishCulture);
    }

    public static string LocalTime(DateTimeOffset? value)
    {
        return value is null ? "pendiente" : LocalTime(value.Value);
    }
}
