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
        var ok = Program.TryParseArguments(
            ["--json", "inventario.json"],
            out var jsonPath,
            out var pipeCommand,
            out var error);

        Assert.True(ok);
        Assert.Equal("inventario.json", jsonPath);
        Assert.Null(pipeCommand);
        Assert.Null(error);
    }

    [Fact]
    public void ParseArgumentsReadsPipeCommand()
    {
        var ok = Program.TryParseArguments(
            ["--pipe", "snapshot"],
            out var jsonPath,
            out var pipeCommand,
            out var error);

        Assert.True(ok);
        Assert.Null(jsonPath);
        Assert.Equal("snapshot", pipeCommand);
        Assert.Null(error);
    }

    [Fact]
    public void ParseArgumentsRejectsUnknownArgument()
    {
        var ok = Program.TryParseArguments(["--desconocido"], out _, out _, out var error);

        Assert.False(ok);
        Assert.Equal("Argumento no reconocido: --desconocido", error);
    }

    [Fact]
    public void ParseArgumentsRequiresJsonPath()
    {
        var ok = Program.TryParseArguments(["--json"], out _, out _, out var error);

        Assert.False(ok);
        Assert.Equal("Falta la ruta después de --json.", error);
    }

    [Fact]
    public void ParseArgumentsRequiresPipeCommand()
    {
        var ok = Program.TryParseArguments(["--pipe"], out _, out _, out var error);

        Assert.False(ok);
        Assert.Equal("Falta el comando después de --pipe.", error);
    }

    [Fact]
    public void ParseArgumentsRejectsUnknownPipeCommand()
    {
        var ok = Program.TryParseArguments(["--pipe", "dump"], out _, out _, out var error);

        Assert.False(ok);
        Assert.Equal("Comando de pipe no reconocido: dump", error);
    }

    [Fact]
    public void ParseArgumentsRejectsCombiningJsonAndPipe()
    {
        var ok = Program.TryParseArguments(
            ["--json", "inventario.json", "--pipe", "status"],
            out _,
            out _,
            out var error);

        Assert.False(ok);
        Assert.Equal("No se puede combinar --json con --pipe.", error);
    }

    [Fact]
    public async Task UnexpectedErrorsAreReportedInsteadOfEscaping()
    {
        using var error = new StringWriter();
        var exitCode = await Program.RunGuardedAsync(
            () => Task.FromException<int>(new UnauthorizedAccessException("Acceso denegado.")),
            error);

        Assert.Equal(6, exitCode);
        Assert.Contains("Error inesperado de SensorProbe", error.ToString());
        Assert.Contains("Acceso denegado.", error.ToString());
    }
}
