using ControlPc.SensorProbe;

namespace ControlPc.SensorProbe.Tests;

public sealed class SensorProbeTests
{
    [Fact]
    public void NormalizeReturnsNullForNull()
    {
        Assert.Null(SensorInventoryCollector.Normalize(null));
    }

    [Fact]
    public void NormalizeKeepsFiniteValue()
    {
        Assert.Equal(42.5f, SensorInventoryCollector.Normalize(42.5f));
    }

    [Theory]
    [InlineData(float.NaN)]
    [InlineData(float.PositiveInfinity)]
    [InlineData(float.NegativeInfinity)]
    public void NormalizeRejectsNonFiniteValue(float value)
    {
        Assert.Null(SensorInventoryCollector.Normalize(value));
    }

    [Fact]
    public void ParseArgumentsReadsJsonPath()
    {
        var ok = Program.TryParseArguments(["--json", "inventario.json"], out var jsonPath, out var error);

        Assert.True(ok);
        Assert.Equal("inventario.json", jsonPath);
        Assert.Null(error);
    }

    [Fact]
    public void ParseArgumentsRejectsUnknownArgument()
    {
        var ok = Program.TryParseArguments(["--desconocido"], out _, out var error);

        Assert.False(ok);
        Assert.Equal("Argumento no reconocido: --desconocido", error);
    }

    [Fact]
    public void ParseArgumentsRequiresJsonPath()
    {
        var ok = Program.TryParseArguments(["--json"], out _, out var error);

        Assert.False(ok);
        Assert.Equal("Falta la ruta después de --json.", error);
    }
}
