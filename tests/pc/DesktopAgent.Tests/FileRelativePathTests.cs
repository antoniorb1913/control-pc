using ControlPc.DesktopAgent.Files;

namespace ControlPc.DesktopAgent.Tests;

public sealed class FileRelativePathTests
{
    [Theory]
    [InlineData(null)]
    [InlineData("")]
    [InlineData(" ")]
    [InlineData("../fuera.txt")]
    [InlineData("carpeta/../fuera.txt")]
    [InlineData("carpeta/./archivo.txt")]
    [InlineData("carpeta//archivo.txt")]
    [InlineData("carpeta/")]
    [InlineData("/absoluto")]
    [InlineData("\\\\servidor\\recurso\\archivo.txt")]
    [InlineData("C:\\Windows\\system.ini")]
    [InlineData("CON")]
    [InlineData("CON .txt")]
    [InlineData("carpeta/NUL.txt")]
    [InlineData("archivo.")]
    [InlineData("carpeta /archivo.txt")]
    [InlineData("archivo:flujo")]
    [InlineData(".controlpc-upload-abc.part")]
    [InlineData("carpeta/.controlpc-upload-abc.part")]
    public void RejectsUnsafeRelativePaths(string? path)
    {
        var exception = Assert.Throws<FileOperationException>(
            () => FileRelativePath.Normalize(path, allowEmpty: false, allowTrailingSeparator: false));

        Assert.Equal(FileErrorCodes.InvalidPath, exception.ErrorCode);
    }

    [Theory]
    [InlineData("archivo.txt", "archivo.txt")]
    [InlineData("carpeta\\archivo.txt", "carpeta/archivo.txt")]
    [InlineData("Mis documentos/archivo con espacios.pdf", "Mis documentos/archivo con espacios.pdf")]
    [InlineData("carpeta/área/ñandú.txt", "carpeta/área/ñandú.txt")]
    [InlineData("carpeta/archivo.tar.gz", "carpeta/archivo.tar.gz")]
    [InlineData("carpeta/_oculto", "carpeta/_oculto")]
    [InlineData("carpeta/name,with,commas.txt", "carpeta/name,with,commas.txt")]
    public void NormalizesValidRelativePaths(string path, string expected)
    {
        var normalized = FileRelativePath.Normalize(
            path,
            allowEmpty: false,
            allowTrailingSeparator: false);

        Assert.Equal(expected, normalized);
    }

    [Fact]
    public void AllowsEmptyAndTrailingSeparatorOnlyWhenRequested()
    {
        Assert.Equal(string.Empty, FileRelativePath.Normalize(null, allowEmpty: true, allowTrailingSeparator: true));
        Assert.Equal("carpeta", FileRelativePath.Normalize("carpeta/", allowEmpty: true, allowTrailingSeparator: true));
        Assert.Throws<FileOperationException>(
            () => FileRelativePath.Normalize("carpeta/", allowEmpty: false, allowTrailingSeparator: false));
        Assert.Throws<FileOperationException>(
            () => FileRelativePath.Normalize(string.Empty, allowEmpty: false, allowTrailingSeparator: true));
    }

    [Fact]
    public void RejectsPathsLongerThanTheLimit()
    {
        var path = string.Join('/', Enumerable.Repeat(new string('a', 200), 6));
        var exception = Assert.Throws<FileOperationException>(
            () => FileRelativePath.Normalize(path, allowEmpty: false, allowTrailingSeparator: false));

        Assert.Equal(FileErrorCodes.InvalidPath, exception.ErrorCode);
    }

    [Fact]
    public void SplitsAndCombinesNormalizedPaths()
    {
        Assert.Equal(("carpeta/sub", "archivo.txt"), FileRelativePath.SplitLast("carpeta/sub/archivo.txt"));
        Assert.Equal((string.Empty, "archivo.txt"), FileRelativePath.SplitLast("archivo.txt"));
        Assert.Equal("archivo.txt", FileRelativePath.Combine(string.Empty, "archivo.txt"));
        Assert.Equal("carpeta/archivo.txt", FileRelativePath.Combine("carpeta", "archivo.txt"));
        Assert.Equal("archivo.txt", FileRelativePath.GetName("carpeta/archivo.txt"));
    }
}
