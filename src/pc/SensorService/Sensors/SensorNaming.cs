using System.Text.Json;

namespace ControlPc.SensorService.Sensors;

internal static class SensorNaming
{
    public static string ToProtocolName(string enumName) =>
        JsonNamingPolicy.SnakeCaseLower.ConvertName(enumName);
}
