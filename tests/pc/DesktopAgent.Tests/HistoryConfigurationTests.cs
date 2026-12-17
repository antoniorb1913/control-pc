using System.IO;
using ControlPc.DesktopAgent.History;

namespace ControlPc.DesktopAgent.Tests;

public sealed class HistoryConfigurationTests
{
    [Fact]
    public void MissingConfigurationUsesDefaultRetention()
    {
        using var directory = new TemporaryDirectory();

        var options = HistoryConfiguration.Load(directory.Path);

        Assert.Equal(HistoryOptions.DefaultRetentionDays, options.RetentionDays);
    }

    [Fact]
    public void ReadsRetentionDaysFromAppSettings()
    {
        using var directory = new TemporaryDirectory();
        File.WriteAllText(
            Path.Combine(directory.Path, "appsettings.json"),
            """
            {
              "History": {
                "RetentionDays": 14
              }
            }
            """);

        var options = HistoryConfiguration.Load(directory.Path);

        Assert.Equal(14, options.RetentionDays);
    }

    [Fact]
    public void RejectsRetentionDaysOutsideTheSupportedRange()
    {
        using var directory = new TemporaryDirectory();
        File.WriteAllText(
            Path.Combine(directory.Path, "appsettings.json"),
            """
            {
              "History": {
                "RetentionDays": 0
              }
            }
            """);

        Assert.Throws<InvalidDataException>(() => HistoryConfiguration.Load(directory.Path));
    }
}
