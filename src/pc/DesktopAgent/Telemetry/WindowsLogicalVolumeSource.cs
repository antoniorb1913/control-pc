using System.Globalization;
using System.IO;
using System.Management;

namespace ControlPc.DesktopAgent.Telemetry;

internal sealed class WindowsLogicalVolumeSource : ILogicalVolumeSource
{
    private static readonly TimeSpan DiskMappingLifetime = TimeSpan.FromSeconds(30);

    private readonly TimeProvider _timeProvider;
    private Dictionary<string, string> _diskModelByDriveLetter =
        new Dictionary<string, string>(StringComparer.OrdinalIgnoreCase);
    private DateTimeOffset _diskMappingExpiresAtUtc = DateTimeOffset.MinValue;

    public WindowsLogicalVolumeSource(TimeProvider? timeProvider = null)
    {
        _timeProvider = timeProvider ?? TimeProvider.System;
    }

    public async Task<IReadOnlyList<DiscoveredLogicalVolume>> ReadAsync(CancellationToken cancellationToken)
    {
        return await Task.Run(() => ReadVolumes(cancellationToken), cancellationToken).ConfigureAwait(false);
    }

    private DiscoveredLogicalVolume[] ReadVolumes(CancellationToken cancellationToken)
    {
        cancellationToken.ThrowIfCancellationRequested();

        var drives = DriveInfo.GetDrives()
            .Where(drive => drive.DriveType == DriveType.Fixed && drive.IsReady && drive.Name.Length >= 2)
            .ToArray();

        if (drives.Length == 0)
        {
            return [];
        }

        if (_diskMappingExpiresAtUtc <= _timeProvider.GetUtcNow())
        {
            _diskModelByDriveLetter = ReadDiskModels(drives, cancellationToken);
            _diskMappingExpiresAtUtc = _timeProvider.GetUtcNow() + DiskMappingLifetime;
        }

        var volumes = new List<DiscoveredLogicalVolume>(drives.Length);

        foreach (var drive in drives)
        {
            cancellationToken.ThrowIfCancellationRequested();
            var driveLetter = GetDriveLetter(drive);
            var totalBytes = checked((ulong)drive.TotalSize);
            var freeBytes = checked((ulong)drive.AvailableFreeSpace);
            var usedBytes = totalBytes >= freeBytes ? totalBytes - freeBytes : 0;
            _diskModelByDriveLetter.TryGetValue(driveLetter, out var diskModel);

            volumes.Add(new DiscoveredLogicalVolume(
                driveLetter,
                drive.VolumeLabel ?? string.Empty,
                drive.DriveFormat ?? string.Empty,
                usedBytes,
                freeBytes,
                totalBytes,
                diskModel));
        }

        return volumes
            .OrderBy(volume => volume.DriveLetter, StringComparer.OrdinalIgnoreCase)
            .ToArray();
    }

    private static Dictionary<string, string> ReadDiskModels(
        IReadOnlyList<DriveInfo> drives,
        CancellationToken cancellationToken)
    {
        cancellationToken.ThrowIfCancellationRequested();
        var modelsByIndex = ReadDiskDriveModels();
        var modelsByDriveLetter = new Dictionary<string, string>(StringComparer.OrdinalIgnoreCase);

        foreach (var drive in drives)
        {
            cancellationToken.ThrowIfCancellationRequested();
            var diskIndex = FindDiskIndex(GetDriveLetter(drive));

            if (diskIndex is not null && modelsByIndex.TryGetValue(diskIndex.Value, out var model))
            {
                modelsByDriveLetter[GetDriveLetter(drive)] = model;
            }
        }

        return modelsByDriveLetter;
    }

    private static Dictionary<int, string> ReadDiskDriveModels()
    {
        var models = new Dictionary<int, string>();

        using var searcher = new ManagementObjectSearcher("SELECT Index, Model FROM Win32_DiskDrive");
        using var results = searcher.Get();

        foreach (ManagementObject drive in results)
        {
            using (drive)
            {
                if (drive["Index"] is null || drive["Model"] is not string model || string.IsNullOrWhiteSpace(model))
                {
                    continue;
                }

                var index = Convert.ToInt32(drive["Index"], CultureInfo.InvariantCulture);
                models[index] = model.Trim();
            }
        }

        return models;
    }

    private static int? FindDiskIndex(string driveLetter)
    {
        var query =
            $"ASSOCIATORS OF {{Win32_LogicalDisk.DeviceID='{driveLetter}'}} " +
            "WHERE AssocClass=Win32_LogicalDiskToPartition";

        using var searcher = new ManagementObjectSearcher(query);
        using var results = searcher.Get();

        foreach (ManagementObject partition in results)
        {
            using (partition)
            {
                if (partition["DiskIndex"] is null)
                {
                    continue;
                }

                return Convert.ToInt32(partition["DiskIndex"], CultureInfo.InvariantCulture);
            }
        }

        return null;
    }

    private static string GetDriveLetter(DriveInfo drive)
    {
        return drive.Name[..2].ToUpperInvariant();
    }
}
