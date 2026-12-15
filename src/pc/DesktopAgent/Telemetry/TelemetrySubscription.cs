using ControlPc.Protocol.V1;
using CoreSensors = global::ControlPc.Core.Sensors;

namespace ControlPc.DesktopAgent.Telemetry;

internal sealed class TelemetrySubscription
{
    private const int MaxHardwareGroups = 32;
    private const int MaxSensorIds = 512;
    private const int MaxTextLength = 128;

    private readonly HashSet<string> _hardwareGroups;
    private readonly HashSet<string> _sensorIds;

    private TelemetrySubscription(
        bool allSensors,
        string[] hardwareGroups,
        string[] sensorIds,
        bool includeVolumes)
    {
        AllSensors = allSensors;
        HardwareGroups = hardwareGroups;
        SensorIds = sensorIds;
        IncludeVolumes = includeVolumes;
        _hardwareGroups = new HashSet<string>(hardwareGroups, StringComparer.OrdinalIgnoreCase);
        _sensorIds = new HashSet<string>(sensorIds, StringComparer.Ordinal);
    }

    public static TelemetrySubscription All { get; } = new(true, [], [], true);

    public bool AllSensors { get; }

    public IReadOnlyList<string> HardwareGroups { get; }

    public IReadOnlyList<string> SensorIds { get; }

    public bool IncludeVolumes { get; }

    public bool Includes(CoreSensors.SensorDescriptor descriptor)
    {
        return AllSensors
            || _hardwareGroups.Contains(descriptor.HardwareGroup)
            || _sensorIds.Contains(descriptor.Id);
    }

    public static bool TryCreate(
        Subscription message,
        out TelemetrySubscription subscription,
        out string? error)
    {
        ArgumentNullException.ThrowIfNull(message);

        subscription = All;
        error = null;

        if (message.AllSensors)
        {
            subscription = new TelemetrySubscription(true, [], [], message.IncludeVolumes);
            return true;
        }

        if (message.HardwareGroups.Count > MaxHardwareGroups)
        {
            error = $"La suscripción admite como máximo {MaxHardwareGroups} grupos.";
            return false;
        }

        if (message.SensorIds.Count > MaxSensorIds)
        {
            error = $"La suscripción admite como máximo {MaxSensorIds} sensores.";
            return false;
        }

        var groups = new SortedSet<string>(StringComparer.Ordinal);
        var groupLookup = new HashSet<string>(StringComparer.OrdinalIgnoreCase);
        var sensorIds = new SortedSet<string>(StringComparer.Ordinal);

        foreach (var rawGroup in message.HardwareGroups)
        {
            var group = rawGroup.Trim();

            if (group.Length == 0)
            {
                continue;
            }

            if (group.Length > MaxTextLength)
            {
                error = $"Cada grupo de la suscripción admite como máximo {MaxTextLength} caracteres.";
                return false;
            }

            if (groupLookup.Add(group))
            {
                groups.Add(group);
            }
        }

        foreach (var rawSensorId in message.SensorIds)
        {
            var sensorId = rawSensorId.Trim();

            if (sensorId.Length == 0)
            {
                continue;
            }

            if (sensorId.Length > MaxTextLength)
            {
                error = $"Cada identificador de sensor admite como máximo {MaxTextLength} caracteres.";
                return false;
            }

            sensorIds.Add(sensorId);
        }

        subscription = new TelemetrySubscription(
            false,
            groups.ToArray(),
            sensorIds.ToArray(),
            message.IncludeVolumes);
        return true;
    }

    public Subscription ToProtocol()
    {
        var subscription = new Subscription
        {
            AllSensors = AllSensors,
            IncludeVolumes = IncludeVolumes
        };

        subscription.HardwareGroups.AddRange(HardwareGroups);
        subscription.SensorIds.AddRange(SensorIds);
        return subscription;
    }
}
