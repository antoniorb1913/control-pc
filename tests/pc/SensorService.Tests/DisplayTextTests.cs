using ControlPc.SensorService.Sensors;

namespace ControlPc.SensorService.Tests;

public sealed class DisplayTextTests
{
    [Fact]
    public void KeepsNormalNamesAndAccents()
    {
        Assert.Equal("Conexión de área local", DisplayText.GetDisplayName("Conexión de área local", "fallback"));
    }

    [Fact]
    public void CollapsesWhitespace()
    {
        Assert.Equal("CPU Fan", DisplayText.GetDisplayName("  CPU   Fan  ", "fallback"));
    }

    [Fact]
    public void FallsBackWhenTheNameContainsControlCharacters()
    {
        Assert.Equal("fallback", DisplayText.GetDisplayName("Sensor\u0000 roto\n", "fallback"));
    }

    [Fact]
    public void FallsBackWhenTheNameIsEmpty()
    {
        Assert.Equal("fallback", DisplayText.GetDisplayName("   ", "fallback"));
    }

    [Fact]
    public void KeepsValidSurrogatePairs()
    {
        Assert.Equal("Sensor \U0001F600", DisplayText.GetDisplayName("Sensor \U0001F600", "fallback"));
    }
}
