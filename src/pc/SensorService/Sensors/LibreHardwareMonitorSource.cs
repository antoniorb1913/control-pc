using System.Diagnostics.CodeAnalysis;
using System.Security.Principal;
using ControlPc.Core.Sensors;
using LibreHardwareMonitor.Hardware;
using PawnIoDriver = LibreHardwareMonitor.PawnIo.PawnIo;

namespace ControlPc.SensorService.Sensors;

internal sealed partial class LibreHardwareMonitorSource : ISensorSource
{
    private readonly ILogger<LibreHardwareMonitorSource> _logger;
    private readonly Dictionary<string, string> _loggedUpdateErrors = new(StringComparer.Ordinal);
    private Computer? _computer;
    private bool _diagnosticsLogged;

    public LibreHardwareMonitorSource(ILogger<LibreHardwareMonitorSource> logger)
    {
        _logger = logger;
        Info = new SensorSourceInfo(
            "LibreHardwareMonitor",
            IsAdministrator(),
            PawnIoDriver.IsInstalled,
            PawnIoDriver.Version?.ToString());
    }

    public SensorSourceInfo Info { get; }

    public async Task<IReadOnlyList<SensorObservation>> ReadAsync(CancellationToken cancellationToken)
    {
        cancellationToken.ThrowIfCancellationRequested();
        return await Task.Run(() => ReadCore(cancellationToken), cancellationToken).ConfigureAwait(false);
    }

    public ValueTask DisposeAsync()
    {
        _computer?.Close();
        _computer = null;
        _loggedUpdateErrors.Clear();
        return ValueTask.CompletedTask;
    }

    private List<SensorObservation> ReadCore(CancellationToken cancellationToken)
    {
        var computer = EnsureOpened();
        var observations = new List<SensorObservation>();

        foreach (var hardware in computer.Hardware)
        {
            cancellationToken.ThrowIfCancellationRequested();

            if (hardware.HardwareType == HardwareType.Network &&
                !NetworkInterfaceFilter.IsActiveLanHardware(hardware.Identifier.ToString()))
            {
                continue;
            }

            VisitHardware(hardware, hardware.HardwareType, observations, cancellationToken);
        }

        return observations;
    }

    private Computer EnsureOpened()
    {
        if (!_diagnosticsLogged)
        {
            _diagnosticsLogged = true;

            if (!Info.IsPawnIoInstalled)
            {
                LogPawnIoMissing(_logger);
            }

            if (!Info.IsAdministrator)
            {
                LogNotAdministrator(_logger);
            }
        }

        if (_computer is not null)
        {
            return _computer;
        }

        var computer = new Computer
        {
            IsCpuEnabled = true,
            IsGpuEnabled = true,
            IsMemoryEnabled = true,
            IsMotherboardEnabled = true,
            IsControllerEnabled = true,
            IsNetworkEnabled = true,
            IsStorageEnabled = true,
            IsBatteryEnabled = false,
            IsPsuEnabled = true,
            IsPowerMonitorEnabled = true,
        };

        computer.Open();
        _computer = computer;
        return computer;
    }

    [SuppressMessage(
        "Design",
        "CA1031:Do not catch general exception types",
        Justification = "Un hardware que falla no debe impedir la lectura del resto de sensores.")]
    private void VisitHardware(
        IHardware hardware,
        HardwareType rootType,
        List<SensorObservation> observations,
        CancellationToken cancellationToken)
    {
        cancellationToken.ThrowIfCancellationRequested();

        var hardwareIdentifier = hardware.Identifier.ToString();
        var failed = false;

        try
        {
            hardware.Update();
            _loggedUpdateErrors.Remove(hardwareIdentifier);
        }
        catch (Exception exception)
        {
            failed = true;
            LogUpdateErrorOnce(hardware, exception, hardwareIdentifier);
        }

        var hardwareKey = SensorIdentity.CreateHardwareKey(hardware);
        var hardwareId = SensorIdentity.CreateHardwareId(hardwareKey);
        var hardwareType = SensorNaming.ToProtocolName(hardware.HardwareType.ToString());
        var hardwareGroup = SensorNaming.ToProtocolName(rootType.ToString());
        var hardwareName = DisplayText.GetDisplayName(
            hardware.Name,
            GetHardwareFallbackName(hardware, hardwareType));

        foreach (var sensor in hardware.Sensors)
        {
            if (!SensorCatalogFilters.IsMeasurement(sensor.SensorType, sensor.Name))
            {
                continue;
            }

            var sensorType = SensorNaming.ToProtocolName(sensor.SensorType.ToString());
            var relativeIdentifier = SensorIdentity.CreateSensorRelativeIdentifier(hardware, sensor);
            var descriptor = new SensorDescriptor(
                SensorIdentity.CreateSensorId(hardwareKey, relativeIdentifier, sensorType),
                DisplayText.GetDisplayName(sensor.Name, sensorType),
                sensorType,
                hardwareId,
                hardwareName,
                hardwareType,
                hardwareGroup);
            var value = failed ? null : Normalize(sensor.Value);
            var state = failed
                ? SensorObservationState.Error
                : value.HasValue ? SensorObservationState.Ok : SensorObservationState.Unavailable;

            observations.Add(new SensorObservation(descriptor, value, state));
        }

        foreach (var subHardware in hardware.SubHardware)
        {
            VisitHardware(subHardware, rootType, observations, cancellationToken);
        }
    }

    private void LogUpdateErrorOnce(IHardware hardware, Exception exception, string hardwareIdentifier)
    {
        var errorKey = $"{exception.GetType().FullName}: {exception.Message}";

        if (_loggedUpdateErrors.TryGetValue(hardwareIdentifier, out var previousError) &&
            string.Equals(previousError, errorKey, StringComparison.Ordinal))
        {
            return;
        }

        _loggedUpdateErrors[hardwareIdentifier] = errorKey;
        LogHardwareUpdateFailed(_logger, hardware.HardwareType.ToString(), hardware.Name, exception);
    }

    private static string GetHardwareFallbackName(IHardware hardware, string protocolHardwareType)
    {
        const string memoryPrefix = "/memory/dimm/";
        var identifier = hardware.Identifier.ToString();

        if (hardware.HardwareType == HardwareType.Memory &&
            identifier.StartsWith(memoryPrefix, StringComparison.Ordinal))
        {
            return $"DIMM #{identifier[memoryPrefix.Length..]}";
        }

        return protocolHardwareType;
    }

    private static float? Normalize(float? value) =>
        value is float number && !float.IsFinite(number) ? null : value;

    private static bool IsAdministrator()
    {
        using var identity = WindowsIdentity.GetCurrent();
        var principal = new WindowsPrincipal(identity);
        return principal.IsInRole(WindowsBuiltInRole.Administrator);
    }

    [LoggerMessage(
        EventId = 1001,
        Level = LogLevel.Warning,
        Message = "PawnIO no está instalado; los sensores que dependen del driver no estarán disponibles.")]
    private static partial void LogPawnIoMissing(ILogger logger);

    [LoggerMessage(
        EventId = 1002,
        Level = LogLevel.Warning,
        Message = "El servicio de sensores no se ejecuta como administrador; faltarán sensores.")]
    private static partial void LogNotAdministrator(ILogger logger);

    [LoggerMessage(
        EventId = 1003,
        Level = LogLevel.Warning,
        Message = "No se pudo actualizar el hardware {HardwareType} '{HardwareName}'.")]
    private static partial void LogHardwareUpdateFailed(
        ILogger logger,
        string hardwareType,
        string hardwareName,
        Exception exception);
}
