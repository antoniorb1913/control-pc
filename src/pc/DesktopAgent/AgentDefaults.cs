using ControlPc.Core;

namespace ControlPc.DesktopAgent;

internal static class AgentDefaults
{
    public const int ApiPort = 54444;
    public const string MdnsServiceType = "_controlpc._tcp";
    public const int PairingLifetimeSeconds = 120;
    public const int PairingMaxAttempts = 5;
    public const int DeviceNameMaxLength = 80;
    public const int DeviceIdBytes = 16;
    public const int DeviceTokenBytes = 32;
    public const int PairingIdBytes = 16;
    public const int PairingCodeBytes = 16;
    public const string QrPayloadVersion = "1";
    public const int TelemetrySampleIntervalMilliseconds = 1000;
    public const string TelemetryProtocolVersion = "1";
    public const string SingleInstanceMutexName = "ControlPc.DesktopAgent";
    // Debe coincidir con el valor que borra el desinstalador en installer/ControlPc.iss.
    public const string StartupRegistryValueName = "Control PC";

    public static string ApiBasePath => $"/api/{ProductInfo.ApiVersion}";

    public static string HealthPath => $"{ApiBasePath}/health";

    public static string MePath => $"{ApiBasePath}/me";

    public static string PairingCompletePath => $"{ApiBasePath}/pairing/complete";

    public static string TelemetryPath => $"{ApiBasePath}/telemetry";

    public static string HistoryPath => $"{ApiBasePath}/history";

    public static string AlertsEventsPath => $"{ApiBasePath}/alerts/events";

    public static string FileRootsPath => $"{ApiBasePath}/files/roots";

    public static string FileRootEntriesPath => $"{FileRootsPath}/{{rootId}}/entries";

    public static string FileRootMetadataPath => $"{FileRootsPath}/{{rootId}}/metadata";

    public static string FileRootContentPath => $"{FileRootsPath}/{{rootId}}/content";

    public static string FileUploadsPath => $"{ApiBasePath}/files/uploads";

    public static string FileUploadPath => $"{FileUploadsPath}/{{uploadId}}";

    public static string FileTransfersPath => $"{ApiBasePath}/files/transfers";

    public static string FileTransferPath => $"{FileTransfersPath}/{{transferId}}";

    public static string CleanupPreviewPath => $"{ApiBasePath}/cleanup/preview";

    public static string CleanupExecutePath => $"{ApiBasePath}/cleanup/execute";
}
