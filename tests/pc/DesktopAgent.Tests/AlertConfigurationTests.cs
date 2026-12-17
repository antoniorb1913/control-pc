using System.IO;
using ControlPc.DesktopAgent.Alerts;

namespace ControlPc.DesktopAgent.Tests;

public sealed class AlertConfigurationTests
{
    [Fact]
    public void MissingAlertsSectionUsesEmptyDefaults()
    {
        using var directory = new TemporaryDirectory();

        var options = AlertConfiguration.Load(directory.Path);

        Assert.True(options.Enabled);
        Assert.Null(options.QuietHours);
        Assert.Empty(options.Rules);
    }

    [Fact]
    public void ReadsRulesAndQuietHoursFromAppSettings()
    {
        using var directory = new TemporaryDirectory();
        File.WriteAllText(
            Path.Combine(directory.Path, "appsettings.json"),
            """
            {
              "Alerts": {
                "Enabled": true,
                "QuietHours": {
                  "Start": "23:00",
                  "End": "06:00"
                },
                "Rules": [
                  {
                    "Id": "cpu-high",
                    "Name": "Temperatura de CPU alta",
                    "SensorId": "cpu-temp",
                    "Comparison": "Above",
                    "Threshold": 85.5,
                    "DurationSeconds": 30,
                    "Hysteresis": 5,
                    "CooldownSeconds": 600,
                    "Enabled": true
                  },
                  {
                    "Id": "disk-low",
                    "Name": "Disco casi lleno",
                    "SensorId": "monitoring-volume:C:free_percent",
                    "Comparison": "below",
                    "Threshold": 10
                  }
                ]
              }
            }
            """);

        var options = AlertConfiguration.Load(directory.Path);

        Assert.True(options.Enabled);
        Assert.NotNull(options.QuietHours);
        Assert.Equal(new TimeOnly(23, 0), options.QuietHours.Start);
        Assert.Equal(new TimeOnly(6, 0), options.QuietHours.End);
        Assert.Collection(
            options.Rules,
            rule =>
            {
                Assert.Equal("cpu-high", rule.Id);
                Assert.Equal("Temperatura de CPU alta", rule.Name);
                Assert.Equal("cpu-temp", rule.SensorId);
                Assert.Equal(AlertComparison.Above, rule.Comparison);
                Assert.Equal(85.5, rule.Threshold);
                Assert.Equal(30, rule.DurationSeconds);
                Assert.Equal(5, rule.Hysteresis);
                Assert.Equal(600, rule.CooldownSeconds);
                Assert.True(rule.Enabled);
            },
            rule =>
            {
                Assert.Equal("disk-low", rule.Id);
                Assert.Equal(AlertComparison.Below, rule.Comparison);
                Assert.Equal(0, rule.DurationSeconds);
                Assert.Equal(0, rule.Hysteresis);
                Assert.Equal(0, rule.CooldownSeconds);
                Assert.True(rule.Enabled);
            });
    }

    [Fact]
    public void RejectsInvalidRuleConfiguration()
    {
        using var directory = new TemporaryDirectory();
        File.WriteAllText(
            Path.Combine(directory.Path, "appsettings.json"),
            """
            {
              "Alerts": {
                "Rules": [
                  {
                    "Id": "cpu-high",
                    "Name": "CPU alta",
                    "SensorId": "cpu-temp",
                    "Comparison": "Sideways",
                    "Threshold": 80
                  }
                ]
              }
            }
            """);

        Assert.Throws<InvalidDataException>(() => AlertConfiguration.Load(directory.Path));
    }

    [Fact]
    public void RejectsEqualQuietHoursBoundaries()
    {
        using var directory = new TemporaryDirectory();
        File.WriteAllText(
            Path.Combine(directory.Path, "appsettings.json"),
            """
            {
              "Alerts": {
                "QuietHours": {
                  "Start": "23:00",
                  "End": "23:00"
                }
              }
            }
            """);

        Assert.Throws<InvalidDataException>(() => AlertConfiguration.Load(directory.Path));
    }

    [Fact]
    public void RejectsDuplicateRuleIds()
    {
        using var directory = new TemporaryDirectory();
        File.WriteAllText(
            Path.Combine(directory.Path, "appsettings.json"),
            """
            {
              "Alerts": {
                "Rules": [
                  {
                    "Id": "cpu-high",
                    "Name": "CPU alta",
                    "SensorId": "cpu-temp",
                    "Comparison": "Above",
                    "Threshold": 80
                  },
                  {
                    "Id": "cpu-high",
                    "Name": "CPU crítica",
                    "SensorId": "cpu-temp",
                    "Comparison": "Above",
                    "Threshold": 95
                  }
                ]
              }
            }
            """);

        Assert.Throws<InvalidDataException>(() => AlertConfiguration.Load(directory.Path));
    }
}
