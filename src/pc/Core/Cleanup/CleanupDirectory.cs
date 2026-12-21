using System.Security;

namespace ControlPc.Core.Cleanup;

public sealed record CleanupDirectoryPreview(
    bool Available,
    long Files,
    long Bytes,
    string? Message);

public sealed record CleanupDirectoryOutcome(
    bool Success,
    bool Available,
    long DeletedFiles,
    long DeletedBytes,
    long SkippedFiles,
    long SkippedBytes,
    string? Message);

public static class CleanupDirectory
{
    private static readonly EnumerationOptions EntryOptions = new()
    {
        AttributesToSkip = 0,
        IgnoreInaccessible = false,
        RecurseSubdirectories = false,
        ReturnSpecialDirectories = false,
    };

    public static CleanupDirectoryPreview Preview(
        string rootPath,
        CancellationToken cancellationToken)
    {
        if (!TryValidateRoot(rootPath, out var root, out var error))
        {
            return new CleanupDirectoryPreview(false, 0, 0, error);
        }

        var counters = new ScanCounters();

        try
        {
            ScanDirectory(root, counters, cancellationToken);
        }
        catch (OperationCanceledException)
        {
            throw;
        }
        catch (Exception exception) when (IsFileSystemFailure(exception))
        {
            return new CleanupDirectoryPreview(false, 0, 0, "No se pudo leer la carpeta.");
        }

        return new CleanupDirectoryPreview(true, counters.Files, counters.Bytes, null);
    }

    public static CleanupDirectoryOutcome Clean(
        string rootPath,
        CancellationToken cancellationToken)
    {
        if (!TryValidateRoot(rootPath, out var root, out var error))
        {
            return new CleanupDirectoryOutcome(false, false, 0, 0, 0, 0, error);
        }

        var counters = new CleanCounters();

        try
        {
            CleanDirectory(root, counters, cancellationToken);
        }
        catch (OperationCanceledException)
        {
            throw;
        }
        catch (Exception exception) when (IsFileSystemFailure(exception))
        {
            return new CleanupDirectoryOutcome(
                false,
                true,
                counters.DeletedFiles,
                counters.DeletedBytes,
                counters.SkippedFiles,
                counters.SkippedBytes,
                "No se pudo limpiar la carpeta.");
        }

        return new CleanupDirectoryOutcome(
            true,
            true,
            counters.DeletedFiles,
            counters.DeletedBytes,
            counters.SkippedFiles,
            counters.SkippedBytes,
            null);
    }

    private static bool TryValidateRoot(
        string rootPath,
        out string root,
        out string? error)
    {
        root = string.Empty;
        error = null;

        if (string.IsNullOrWhiteSpace(rootPath) || !Path.IsPathFullyQualified(rootPath))
        {
            error = "La carpeta no es válida.";
            return false;
        }

        string candidate;

        try
        {
            candidate = Path.GetFullPath(rootPath);
        }
        catch (Exception exception) when (exception is ArgumentException or NotSupportedException or PathTooLongException)
        {
            error = "La carpeta no es válida.";
            return false;
        }

        var pathRoot = Path.GetPathRoot(candidate);

        if (pathRoot is null
            || string.Equals(
                Path.TrimEndingDirectorySeparator(candidate),
                Path.TrimEndingDirectorySeparator(pathRoot),
                StringComparison.OrdinalIgnoreCase))
        {
            error = "No se puede limpiar la raíz de una unidad.";
            return false;
        }

        if (!Directory.Exists(candidate) && !File.Exists(candidate))
        {
            error = "La carpeta no existe.";
            return false;
        }

        FileAttributes attributes;

        try
        {
            attributes = File.GetAttributes(candidate);
        }
        catch (Exception exception) when (IsFileSystemFailure(exception))
        {
            error = "No se pudo acceder a la carpeta.";
            return false;
        }

        if ((attributes & FileAttributes.Directory) == 0)
        {
            error = "La ruta no es una carpeta.";
            return false;
        }

        if ((attributes & FileAttributes.ReparsePoint) != 0)
        {
            error = "La carpeta es un enlace y no se limpiará.";
            return false;
        }

        root = candidate;
        return true;
    }

    private static void ScanDirectory(
        string directory,
        ScanCounters counters,
        CancellationToken cancellationToken)
    {
        var entries = new DirectoryInfo(directory).GetFileSystemInfos("*", EntryOptions);

        foreach (var entry in entries)
        {
            cancellationToken.ThrowIfCancellationRequested();
            FileAttributes attributes;

            try
            {
                attributes = entry.Attributes;
            }
            catch (Exception exception) when (IsFileSystemFailure(exception))
            {
                continue;
            }

            if ((attributes & FileAttributes.ReparsePoint) != 0)
            {
                counters.Files++;
                continue;
            }

            if ((attributes & FileAttributes.Directory) != 0)
            {
                try
                {
                    ScanDirectory(entry.FullName, counters, cancellationToken);
                }
                catch (Exception exception) when (IsFileSystemFailure(exception))
                {
                    // Una subcarpeta ilegible no impide revisar el resto de la carpeta.
                }

                continue;
            }

            try
            {
                counters.Bytes += entry is FileInfo file ? file.Length : 0;
                counters.Files++;
            }
            catch (Exception exception) when (IsFileSystemFailure(exception))
            {
                // El archivo pudo desaparecer durante el cálculo; no se cuenta.
            }
        }
    }

    private static void CleanDirectory(
        string directory,
        CleanCounters counters,
        CancellationToken cancellationToken)
    {
        var entries = new DirectoryInfo(directory).GetFileSystemInfos("*", EntryOptions);

        foreach (var entry in entries)
        {
            cancellationToken.ThrowIfCancellationRequested();
            FileAttributes attributes;

            try
            {
                attributes = entry.Attributes;
            }
            catch (Exception exception) when (IsFileSystemFailure(exception))
            {
                counters.SkippedFiles++;
                continue;
            }

            if ((attributes & FileAttributes.ReparsePoint) != 0)
            {
                DeleteReparseEntry(entry, attributes, counters);
                continue;
            }

            if ((attributes & FileAttributes.Directory) != 0)
            {
                try
                {
                    CleanDirectory(entry.FullName, counters, cancellationToken);
                }
                catch (Exception exception) when (IsFileSystemFailure(exception))
                {
                    // Si no se puede recorrer, se intenta quitar la carpeta vacía más abajo.
                }

                try
                {
                    Directory.Delete(entry.FullName, recursive: false);
                }
                catch (Exception exception) when (IsMissing(exception))
                {
                    // Ya no existe; no queda nada que borrar.
                }
                catch (Exception exception) when (IsFileSystemFailure(exception))
                {
                    // Queda algún archivo omitido o sin permiso; su contador ya lo refleja si aplica.
                }

                continue;
            }

            var fileSize = TryGetFileLength(entry);

            try
            {
                File.Delete(entry.FullName);
                counters.DeletedFiles++;
                counters.DeletedBytes += fileSize;
            }
            catch (Exception exception) when (IsMissing(exception))
            {
                // Ya no existe; no hay nada que borrar ni que contar como omitido.
            }
            catch (Exception exception) when (IsFileSystemFailure(exception))
            {
                counters.SkippedFiles++;
                counters.SkippedBytes += fileSize;
            }
        }
    }

    private static void DeleteReparseEntry(
        FileSystemInfo entry,
        FileAttributes attributes,
        CleanCounters counters)
    {
        var isDirectory = (attributes & FileAttributes.Directory) != 0;

        try
        {
            if (isDirectory)
            {
                Directory.Delete(entry.FullName, recursive: false);
            }
            else
            {
                File.Delete(entry.FullName);
            }

            counters.DeletedFiles++;
        }
        catch (Exception exception) when (IsMissing(exception))
        {
            // Ya no existe; no queda nada que borrar.
        }
        catch (Exception exception) when (IsFileSystemFailure(exception))
        {
            counters.SkippedFiles++;
        }
    }

    private static long TryGetFileLength(FileSystemInfo entry)
    {
        try
        {
            return entry is FileInfo file ? file.Length : 0;
        }
        catch (Exception exception) when (IsFileSystemFailure(exception))
        {
            return 0;
        }
    }

    private static bool IsFileSystemFailure(Exception exception)
    {
        return exception is IOException or UnauthorizedAccessException or SecurityException;
    }

    private static bool IsMissing(Exception exception)
    {
        return exception is FileNotFoundException or DirectoryNotFoundException;
    }

    private sealed class ScanCounters
    {
        public long Files { get; set; }

        public long Bytes { get; set; }
    }

    private sealed class CleanCounters
    {
        public long DeletedFiles { get; set; }

        public long DeletedBytes { get; set; }

        public long SkippedFiles { get; set; }

        public long SkippedBytes { get; set; }
    }
}
