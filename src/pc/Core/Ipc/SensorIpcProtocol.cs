using System.Text.Json;
using System.Text.Json.Serialization;

namespace ControlPc.Core.Ipc;

public static class SensorIpcProtocol
{
    public const string Version = "v1";
    public const string PipeName = "ControlPc.SensorService.v1";
    public const int MaxRequestBytes = 4096;
    public const int MaxResponseBytes = 2 * 1024 * 1024;

    public const string CommandGetCatalog = "get_catalog";
    public const string CommandGetSnapshot = "get_snapshot";
    public const string CommandGetStatus = "get_status";

    public const string ResponseKindCatalog = "catalog";
    public const string ResponseKindSnapshot = "snapshot";
    public const string ResponseKindStatus = "status";
    public const string ResponseKindError = "error";

    public const string ErrorUnsupportedProtocol = "unsupported_protocol";
    public const string ErrorInvalidRequest = "invalid_request";
    public const string ErrorUnknownCommand = "unknown_command";

    public static JsonSerializerOptions JsonOptions { get; } = CreateJsonOptions();

    private static JsonSerializerOptions CreateJsonOptions()
    {
        var options = new JsonSerializerOptions
        {
            PropertyNamingPolicy = JsonNamingPolicy.CamelCase,
            DefaultIgnoreCondition = JsonIgnoreCondition.WhenWritingNull,
        };

        options.Converters.Add(new JsonStringEnumConverter(JsonNamingPolicy.SnakeCaseLower));
        return options;
    }
}
