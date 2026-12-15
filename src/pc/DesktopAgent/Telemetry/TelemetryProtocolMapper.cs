using ControlPc.Core;
using ControlPc.Protocol.V1;
using Google.Protobuf.WellKnownTypes;
using CoreSensors = global::ControlPc.Core.Sensors;

namespace ControlPc.DesktopAgent.Telemetry;

internal static class TelemetryProtocolMapper
{
    public static ServerMessage CreateHello(TimeSpan sampleInterval)
    {
        return new ServerMessage
        {
            Hello = new Hello
            {
                ProtocolVersion = AgentDefaults.TelemetryProtocolVersion,
                ApiVersion = ProductInfo.ApiVersion,
                ServerName = ProductInfo.DisplayName,
                SampleIntervalMs = (int)Math.Round(sampleInterval.TotalMilliseconds, MidpointRounding.AwayFromZero)
            }
        };
    }

    public static ServerMessage CreateSnapshot(
        IReadOnlyList<CoreSensors.SensorDescriptor> sensors,
        IReadOnlyList<CoreSensors.SensorReading> readings,
        IReadOnlyList<LogicalVolumeReading> volumes,
        TelemetryStatusSnapshot status,
        ulong sequence,
        DateTimeOffset generatedAt)
    {
        var snapshot = new Snapshot
        {
            Sequence = sequence,
            GeneratedAt = Timestamp.FromDateTimeOffset(generatedAt),
            Status = MapStatus(status)
        };

        snapshot.Sensors.AddRange(sensors.Select(MapDescriptor));
        snapshot.Readings.AddRange(readings.Select(MapReading));
        snapshot.Volumes.AddRange(volumes.Select(MapVolume));

        return new ServerMessage { Snapshot = snapshot };
    }

    public static ServerMessage CreateDelta(
        IReadOnlyList<CoreSensors.SensorReading> readings,
        IReadOnlyList<CoreSensors.SensorDescriptor> updatedSensors,
        IReadOnlyList<string> removedSensorIds,
        IReadOnlyList<LogicalVolumeReading> changedVolumes,
        IReadOnlyList<string> removedVolumeIds,
        TelemetryStatusSnapshot status,
        ulong sequence,
        DateTimeOffset generatedAt)
    {
        var delta = new Delta
        {
            Sequence = sequence,
            GeneratedAt = Timestamp.FromDateTimeOffset(generatedAt),
            Status = MapStatus(status)
        };

        delta.Readings.AddRange(readings.Select(MapReading));
        delta.UpdatedSensors.AddRange(updatedSensors.Select(MapDescriptor));
        delta.RemovedSensorIds.AddRange(removedSensorIds);
        delta.ChangedVolumes.AddRange(changedVolumes.Select(MapVolume));
        delta.RemovedVolumeIds.AddRange(removedVolumeIds);

        return new ServerMessage { Delta = delta };
    }

    public static ServerMessage CreateStatus(TelemetryStatusSnapshot status)
    {
        return new ServerMessage { Status = MapStatus(status) };
    }

    public static ServerMessage CreateSubscribed(TelemetrySubscription subscription)
    {
        return new ServerMessage
        {
            Subscribed = new Subscribed
            {
                Subscription = subscription.ToProtocol()
            }
        };
    }

    public static ServerMessage CreateError(string code, string message)
    {
        return new ServerMessage
        {
            Error = new Error
            {
                Code = code,
                Message = message
            }
        };
    }

    public static string UnitForSensor(CoreSensors.SensorDescriptor descriptor)
    {
        return descriptor.SensorType switch
        {
            "temperature" => "°C",
            "load" => "%",
            "control" => "%",
            "level" => "%",
            "fan" => "RPM",
            "voltage" => "V",
            "power" => "W",
            "current" => "A",
            "energy" => "mWh",
            "flow" => "L/h",
            "clock" => "MHz",
            "frequency" => "Hz",
            "data" => "GB",
            "small_data" => "MB",
            "throughput" => "B/s",
            "time_span" => "s",
            _ => string.Empty
        };
    }

    private static SensorDescriptor MapDescriptor(CoreSensors.SensorDescriptor descriptor)
    {
        return new SensorDescriptor
        {
            Id = descriptor.Id,
            Name = descriptor.Name,
            SensorType = descriptor.SensorType,
            HardwareId = descriptor.HardwareId,
            HardwareName = descriptor.HardwareName,
            HardwareType = descriptor.HardwareType,
            HardwareGroup = descriptor.HardwareGroup,
            Unit = UnitForSensor(descriptor)
        };
    }

    private static SensorReading MapReading(CoreSensors.SensorReading reading)
    {
        var mapped = new SensorReading
        {
            Id = reading.Id,
            State = MapState(reading.State)
        };

        if (reading.Value is { } value)
        {
            mapped.Value = value;
        }

        if (reading.ObservedAtUtc is { } observedAtUtc)
        {
            mapped.ObservedAt = Timestamp.FromDateTimeOffset(observedAtUtc);
        }

        return mapped;
    }

    private static LogicalVolume MapVolume(LogicalVolumeReading volume)
    {
        return new LogicalVolume
        {
            Id = volume.Id,
            DriveLetter = volume.DriveLetter,
            Label = volume.Label,
            FileSystem = volume.FileSystem,
            UsedBytes = volume.UsedBytes,
            FreeBytes = volume.FreeBytes,
            TotalBytes = volume.TotalBytes,
            UsedPercent = volume.UsedPercent,
            TemperatureSensorId = volume.TemperatureSensorId ?? string.Empty,
            DiskModel = volume.DiskModel ?? string.Empty
        };
    }

    private static TelemetryStatus MapStatus(TelemetryStatusSnapshot status)
    {
        var mapped = new TelemetryStatus
        {
            Availability = status.Availability,
            Message = status.Message,
            VolumesAvailable = status.VolumesAvailable,
            VolumesMessage = status.VolumesMessage
        };

        if (status.LastSuccessAtUtc is { } lastSuccessAtUtc)
        {
            mapped.LastSuccessAt = Timestamp.FromDateTimeOffset(lastSuccessAtUtc);
        }

        return mapped;
    }

    private static SensorState MapState(CoreSensors.SensorState state)
    {
        return state switch
        {
            CoreSensors.SensorState.Ok => SensorState.Ok,
            CoreSensors.SensorState.NoDisponible => SensorState.NoDisponible,
            CoreSensors.SensorState.Obsoleto => SensorState.Obsoleto,
            CoreSensors.SensorState.Error => SensorState.Error,
            _ => SensorState.Unspecified
        };
    }
}
