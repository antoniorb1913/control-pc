using System.IO;

namespace ControlPc.DesktopAgent.Files;

internal static class AuthorizedPathResolver
{
    private const int MaxRootNameLength = 120;
    private static readonly char[] PathSeparators = [Path.DirectorySeparatorChar, Path.AltDirectorySeparatorChar];

    public static string NormalizeRootPath(string selectedPath, out string name)
    {
        if (string.IsNullOrWhiteSpace(selectedPath))
        {
            throw FileErrors.InvalidRootPath("Selecciona una carpeta.");
        }

        if (selectedPath.Contains('\0'))
        {
            throw FileErrors.InvalidRootPath();
        }

        string fullPath;

        try
        {
            if (!Path.IsPathFullyQualified(selectedPath))
            {
                throw FileErrors.InvalidRootPath();
            }

            fullPath = Path.GetFullPath(selectedPath);
        }
        catch (FileOperationException)
        {
            throw;
        }
        catch (Exception exception) when (exception is ArgumentException or NotSupportedException or PathTooLongException)
        {
            throw FileErrors.InvalidRootPath();
        }

        var pathRoot = Path.GetPathRoot(fullPath);

        if (string.IsNullOrEmpty(pathRoot) || pathRoot.StartsWith(@"\\", StringComparison.Ordinal))
        {
            throw FileErrors.UnsupportedRootDrive();
        }

        DriveInfo drive;

        try
        {
            drive = new DriveInfo(pathRoot);
        }
        catch (Exception exception) when (exception is ArgumentException or NotSupportedException)
        {
            throw FileErrors.InvalidRootPath();
        }

        if (!drive.IsReady || drive.DriveType != DriveType.Fixed)
        {
            throw FileErrors.UnsupportedRootDrive();
        }

        FileAttributes attributes;

        try
        {
            attributes = File.GetAttributes(fullPath);
        }
        catch (Exception exception) when (exception is FileNotFoundException or DirectoryNotFoundException)
        {
            throw FileErrors.InvalidRootPath("La carpeta seleccionada no existe.");
        }
        catch (UnauthorizedAccessException)
        {
            throw FileErrors.AccessDenied();
        }

        if ((attributes & FileAttributes.Directory) == 0)
        {
            throw FileErrors.InvalidRootPath("La ruta seleccionada no es una carpeta.");
        }

        if ((attributes & FileAttributes.ReparsePoint) != 0)
        {
            throw FileErrors.InvalidRootPath("La carpeta no puede ser un enlace ni un punto de unión.");
        }

        if (!string.Equals(Path.GetPathRoot(fullPath), fullPath, StringComparison.OrdinalIgnoreCase))
        {
            fullPath = TrimTrailingSeparators(fullPath);
        }

        name = BuildRootName(fullPath);
        return fullPath;
    }

    public static bool IsDriveRoot(string path)
    {
        if (string.IsNullOrWhiteSpace(path))
        {
            return false;
        }

        try
        {
            var fullPath = Path.GetFullPath(path);
            var pathRoot = Path.GetPathRoot(fullPath);
            return !string.IsNullOrEmpty(pathRoot)
                && string.Equals(
                    TrimTrailingSeparators(fullPath),
                    TrimTrailingSeparators(pathRoot),
                    StringComparison.OrdinalIgnoreCase);
        }
        catch (Exception exception) when (exception is ArgumentException or NotSupportedException or PathTooLongException)
        {
            return false;
        }
    }

    public static ResolvedEntry ResolveDirectory(AuthorizedRoot root, string normalizedPath)
    {
        ArgumentNullException.ThrowIfNull(root);
        var rootFullPath = EnsureRootAvailable(root);
        var fullPath = BuildFullPath(root, rootFullPath, normalizedPath);

        if (normalizedPath.Length == 0)
        {
            var rootAttributes = ReadAttributes(rootFullPath, FileErrors.RootNotFound());

            if ((rootAttributes & FileAttributes.Directory) == 0)
            {
                throw FileErrors.RootNotFound();
            }

            EnsureNotReparse(rootAttributes);
            return BuildEntry(root, normalizedPath, rootFullPath, rootAttributes);
        }

        var attributes = ResolveAttributes(rootFullPath, normalizedPath, FileErrors.DirectoryNotFound());

        if ((attributes & FileAttributes.Directory) == 0)
        {
            throw FileErrors.NotADirectory();
        }

        return BuildEntry(root, normalizedPath, fullPath, attributes);
    }

    public static ResolvedEntry ResolveEntry(AuthorizedRoot root, string normalizedPath)
    {
        ArgumentNullException.ThrowIfNull(root);
        var rootFullPath = EnsureRootAvailable(root);
        var fullPath = BuildFullPath(root, rootFullPath, normalizedPath);

        if (normalizedPath.Length == 0)
        {
            var rootAttributes = ReadAttributes(rootFullPath, FileErrors.RootNotFound());

            if ((rootAttributes & FileAttributes.Directory) == 0)
            {
                throw FileErrors.RootNotFound();
            }

            EnsureNotReparse(rootAttributes);
            return BuildEntry(root, string.Empty, rootFullPath, rootAttributes);
        }

        var attributes = ResolveAttributes(rootFullPath, normalizedPath, FileErrors.FileNotFound());
        return BuildEntry(root, normalizedPath, fullPath, attributes);
    }

    public static string CombineChildPath(ResolvedEntry parent, string name)
    {
        ArgumentNullException.ThrowIfNull(parent);
        ArgumentException.ThrowIfNullOrEmpty(name);

        if (!parent.Entry.IsDirectory)
        {
            throw FileErrors.NotADirectory();
        }

        if (!FileRelativePath.IsValidSegment(name))
        {
            throw FileErrors.InvalidPath();
        }

        var fullPath = Path.Combine(parent.FullPath, name);
        EnsureWithinRoot(parent.FullPath, fullPath);
        return fullPath;
    }

    public static FileAttributes? GetAttributesIfExists(string fullPath)
    {
        ArgumentException.ThrowIfNullOrWhiteSpace(fullPath);

        try
        {
            return File.GetAttributes(fullPath);
        }
        catch (Exception exception) when (exception is FileNotFoundException or DirectoryNotFoundException)
        {
            return null;
        }
        catch (UnauthorizedAccessException)
        {
            throw FileErrors.AccessDenied();
        }
        catch (PathTooLongException)
        {
            throw FileErrors.InvalidPath("La ruta es demasiado larga.");
        }
        catch (IOException)
        {
            throw FileErrors.FileOperationFailed();
        }
    }

    public static DateTimeOffset GetCreationTimeUtc(string fullPath)
    {
        return ToUtcOffset(File.GetCreationTimeUtc(fullPath));
    }

    public static DateTimeOffset GetLastWriteTimeUtc(string fullPath)
    {
        return ToUtcOffset(File.GetLastWriteTimeUtc(fullPath));
    }

    public static DateTimeOffset ToUtcOffset(DateTime value)
    {
        return new DateTimeOffset(DateTime.SpecifyKind(value, DateTimeKind.Utc));
    }

    private static string EnsureRootAvailable(AuthorizedRoot root)
    {
        string rootFullPath;

        try
        {
            rootFullPath = Path.GetFullPath(root.Path);
        }
        catch (Exception exception) when (exception is ArgumentException or NotSupportedException or PathTooLongException)
        {
            throw FileErrors.RootNotFound();
        }

        var attributes = ReadAttributes(rootFullPath, FileErrors.RootNotFound());

        if ((attributes & FileAttributes.Directory) == 0)
        {
            throw FileErrors.RootNotFound();
        }

        EnsureNotReparse(attributes);
        return rootFullPath;
    }

    private static string BuildFullPath(AuthorizedRoot root, string rootFullPath, string normalizedPath)
    {
        if (normalizedPath.Length == 0)
        {
            return rootFullPath;
        }

        var windowsPath = normalizedPath.Replace('/', Path.DirectorySeparatorChar);
        var fullPath = Path.Combine(rootFullPath, windowsPath);

        try
        {
            fullPath = Path.GetFullPath(fullPath);
        }
        catch (Exception exception) when (exception is ArgumentException or NotSupportedException or PathTooLongException)
        {
            throw FileErrors.InvalidPath("La ruta es demasiado larga.");
        }

        EnsureWithinRoot(rootFullPath, fullPath);
        return fullPath;
    }

    private static FileAttributes ResolveAttributes(
        string rootFullPath,
        string normalizedPath,
        FileOperationException notFound)
    {
        var currentPath = rootFullPath;
        var segments = normalizedPath.Split('/');

        for (var index = 0; index < segments.Length; index++)
        {
            currentPath = Path.Combine(currentPath, segments[index]);
            var attributes = ReadAttributes(currentPath, notFound);
            EnsureNotReparse(attributes);

            if (index < segments.Length - 1 && (attributes & FileAttributes.Directory) == 0)
            {
                throw notFound;
            }

            if (index == segments.Length - 1)
            {
                return attributes;
            }
        }

        throw FileErrors.FileNotFound();
    }

    private static FileAttributes ReadAttributes(string fullPath, FileOperationException notFound)
    {
        try
        {
            return File.GetAttributes(fullPath);
        }
        catch (Exception exception) when (exception is FileNotFoundException or DirectoryNotFoundException)
        {
            throw notFound;
        }
        catch (UnauthorizedAccessException)
        {
            throw FileErrors.AccessDenied();
        }
        catch (PathTooLongException)
        {
            throw FileErrors.InvalidPath("La ruta es demasiado larga.");
        }
        catch (IOException)
        {
            throw FileErrors.FileOperationFailed();
        }
    }

    private static void EnsureNotReparse(FileAttributes attributes)
    {
        if ((attributes & FileAttributes.ReparsePoint) != 0)
        {
            throw FileErrors.InvalidPath("La ruta cruza un enlace o punto de unión no permitido.");
        }
    }

    private static ResolvedEntry BuildEntry(
        AuthorizedRoot root,
        string normalizedPath,
        string fullPath,
        FileAttributes attributes)
    {
        var isDirectory = (attributes & FileAttributes.Directory) != 0;
        var name = normalizedPath.Length == 0 ? root.Name : FileRelativePath.GetName(normalizedPath);
        long? sizeBytes = null;

        try
        {
            if (!isDirectory)
            {
                sizeBytes = new FileInfo(fullPath).Length;
            }

            var createdAtUtc = GetCreationTimeUtc(fullPath);
            var modifiedAtUtc = GetLastWriteTimeUtc(fullPath);
            var entry = new FileEntry(name, normalizedPath, isDirectory, sizeBytes, createdAtUtc, modifiedAtUtc);
            return new ResolvedEntry(entry, fullPath);
        }
        catch (Exception exception) when (exception is FileNotFoundException or DirectoryNotFoundException)
        {
            throw FileErrors.FileNotFound();
        }
        catch (UnauthorizedAccessException)
        {
            throw FileErrors.AccessDenied();
        }
        catch (IOException)
        {
            throw FileErrors.FileOperationFailed();
        }
    }

    private static void EnsureWithinRoot(string rootFullPath, string fullPath)
    {
        var rootPrefix = EnsureTrailingSeparator(rootFullPath);

        if (!fullPath.StartsWith(rootPrefix, StringComparison.OrdinalIgnoreCase)
            && !string.Equals(TrimTrailingSeparators(fullPath), TrimTrailingSeparators(rootFullPath), StringComparison.OrdinalIgnoreCase))
        {
            throw FileErrors.InvalidPath();
        }
    }

    private static string EnsureTrailingSeparator(string path)
    {
        return path.EndsWith(Path.DirectorySeparatorChar)
            ? path
            : $"{path}{Path.DirectorySeparatorChar}";
    }

    private static string TrimTrailingSeparators(string path)
    {
        var trimmed = path.TrimEnd(PathSeparators);
        return trimmed.Length == 0 ? path : trimmed;
    }

    private static string BuildRootName(string fullPath)
    {
        var trimmed = TrimTrailingSeparators(fullPath);
        var name = Path.GetFileName(trimmed);

        if (string.IsNullOrEmpty(name))
        {
            name = fullPath;
        }

        return name.Length <= MaxRootNameLength ? name : name[..MaxRootNameLength];
    }
}
