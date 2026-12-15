using System.Text.Json;
using System.Text.Json.Serialization;

namespace ControlPc.DesktopAgent.Api;

internal static class AgentJson
{
    public static JsonSerializerOptions Options { get; } = new(JsonSerializerDefaults.Web)
    {
        DefaultIgnoreCondition = JsonIgnoreCondition.WhenWritingNull
    };
}
