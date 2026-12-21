using System.Text.Json;
using System.Text.Json.Serialization;

namespace ControlPc.Core.Cleanup;

public static class CleanupHelperProtocol
{
    public const string Version = "1";
    public const string PipeName = "ControlPc.CleanupHelper.v1";
    public const int MaxRequestBytes = 1024;
    public const int MaxResponseBytes = 4096;

    public const string CommandPreview = "preview";
    public const string CommandClean = "clean";

    public const string ResponseKindPreview = "preview";
    public const string ResponseKindClean = "clean";
    public const string ResponseKindError = "error";

    public const string ErrorInvalidRequest = "invalid_request";
    public const string ErrorUnknownCommand = "unknown_command";

    public static JsonSerializerOptions JsonOptions { get; } = new(JsonSerializerDefaults.Web)
    {
        DefaultIgnoreCondition = JsonIgnoreCondition.WhenWritingNull,
    };
}
