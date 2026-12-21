using System.IO;
using ControlPc.Core.Cleanup;

namespace ControlPc.DesktopAgent.Tests;

public sealed class CleanupDirectoryTests
{
    [Fact]
    public void PreviewCountsNestedFilesWithoutDeletingThem()
    {
        using var directory = new TemporaryDirectory();
        var nested = Path.Combine(directory.Path, "subcarpeta");
        Directory.CreateDirectory(nested);
        var first = Path.Combine(directory.Path, "primero.txt");
        var second = Path.Combine(nested, "segundo.txt");
        File.WriteAllText(first, "12345");
        File.WriteAllText(second, "xyz");

        var preview = CleanupDirectory.Preview(directory.Path, CancellationToken.None);

        Assert.True(preview.Available);
        Assert.Equal(2, preview.Files);
        Assert.Equal(8, preview.Bytes);
        Assert.Null(preview.Message);
        Assert.True(File.Exists(first));
        Assert.True(File.Exists(second));
    }

    [Fact]
    public void CleanDeletesContentsAndKeepsTheRootFolder()
    {
        using var directory = new TemporaryDirectory();
        var nested = Path.Combine(directory.Path, "subcarpeta");
        Directory.CreateDirectory(nested);
        File.WriteAllText(Path.Combine(directory.Path, "primero.txt"), "12345");
        File.WriteAllText(Path.Combine(nested, "segundo.txt"), "xyz");

        var outcome = CleanupDirectory.Clean(directory.Path, CancellationToken.None);

        Assert.True(outcome.Success);
        Assert.True(outcome.Available);
        Assert.Equal(2, outcome.DeletedFiles);
        Assert.Equal(8, outcome.DeletedBytes);
        Assert.Equal(0, outcome.SkippedFiles);
        Assert.True(Directory.Exists(directory.Path));
        Assert.Empty(Directory.EnumerateFileSystemEntries(directory.Path));
    }

    [Fact]
    public void CleanSkipsLockedFilesAndReportsThem()
    {
        using var directory = new TemporaryDirectory();
        var lockedPath = Path.Combine(directory.Path, "bloqueado.txt");
        var freePath = Path.Combine(directory.Path, "libre.txt");
        File.WriteAllText(lockedPath, "bloqueado");
        File.WriteAllText(freePath, "libre");

        using (new FileStream(lockedPath, FileMode.Open, FileAccess.Read, FileShare.None))
        {
            var preview = CleanupDirectory.Preview(directory.Path, CancellationToken.None);

            Assert.True(preview.Available);
            Assert.Equal(2, preview.Files);

            var outcome = CleanupDirectory.Clean(directory.Path, CancellationToken.None);

            Assert.True(outcome.Success);
            Assert.Equal(1, outcome.DeletedFiles);
            Assert.Equal(5, outcome.DeletedBytes);
            Assert.Equal(1, outcome.SkippedFiles);
            Assert.Equal(9, outcome.SkippedBytes);
        }

        Assert.True(File.Exists(lockedPath));
        Assert.False(File.Exists(freePath));
    }

    [Fact]
    public void CleanRemovesJunctionsWithoutTouchingTheirTargets()
    {
        using var directory = new TemporaryDirectory();
        using var target = new TemporaryDirectory();
        var targetFile = Path.Combine(target.Path, "objetivo.txt");
        File.WriteAllText(targetFile, "no se toca");
        var link = Path.Combine(directory.Path, "enlace");

        if (!TestJunctions.TryCreate(link, target.Path))
        {
            return;
        }

        var preview = CleanupDirectory.Preview(directory.Path, CancellationToken.None);

        Assert.True(preview.Available);
        Assert.Equal(1, preview.Files);

        var outcome = CleanupDirectory.Clean(directory.Path, CancellationToken.None);

        Assert.True(outcome.Success);
        Assert.Equal(1, outcome.DeletedFiles);
        Assert.False(Directory.Exists(link));
        Assert.True(File.Exists(targetFile));
        Assert.Equal("no se toca", File.ReadAllText(targetFile));
    }

    [Fact]
    public void MissingOrFileRootsAreUnavailable()
    {
        using var directory = new TemporaryDirectory();
        var missing = Path.Combine(directory.Path, "no-existe");
        var file = Path.Combine(directory.Path, "archivo.txt");
        File.WriteAllText(file, "hola");

        var missingPreview = CleanupDirectory.Preview(missing, CancellationToken.None);
        var filePreview = CleanupDirectory.Preview(file, CancellationToken.None);

        Assert.False(missingPreview.Available);
        Assert.Equal("La carpeta no existe.", missingPreview.Message);
        Assert.False(filePreview.Available);
        Assert.Equal("La ruta no es una carpeta.", filePreview.Message);
    }
}
