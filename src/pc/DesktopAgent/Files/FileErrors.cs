namespace ControlPc.DesktopAgent.Files;

internal static class FileErrorCodes
{
    public const string InvalidPath = "invalid_path";
    public const string InvalidRequest = "invalid_file_request";
    public const string RootNotFound = "file_root_not_found";
    public const string RootExists = "file_root_exists";
    public const string InvalidRootPath = "invalid_root_path";
    public const string UnsupportedRootDrive = "unsupported_root_drive";
    public const string FileNotFound = "file_not_found";
    public const string DirectoryNotFound = "directory_not_found";
    public const string FileConflict = "file_conflict";
    public const string NotAFile = "not_a_file";
    public const string NotADirectory = "not_a_directory";
    public const string AccessDenied = "file_access_denied";
    public const string UploadNotFound = "upload_not_found";
    public const string UploadConflict = "upload_conflict";
    public const string UploadLost = "upload_lost";
    public const string InvalidSha256 = "invalid_sha256";
    public const string InvalidContentRange = "invalid_content_range";
    public const string FileTooLarge = "file_too_large";
    public const string InsufficientSpace = "insufficient_space";
    public const string HashMismatch = "hash_mismatch";
    public const string RangeNotSatisfiable = "range_not_satisfiable";
    public const string FilesUnavailable = "files_unavailable";
    public const string FileOperationFailed = "file_operation_failed";
    public const string DeleteFailed = "file_delete_failed";
    public const string TransferNotFound = "file_transfer_not_found";
    public const string TransferInProgress = "file_transfer_in_progress";
}

internal sealed class FileOperationException : Exception
{
    public FileOperationException(
        int statusCode,
        string errorCode,
        string message,
        long? fileLength = null)
        : base(message)
    {
        StatusCode = statusCode;
        ErrorCode = errorCode;
        FileLength = fileLength;
    }

    public int StatusCode { get; }

    public string ErrorCode { get; }

    public long? FileLength { get; }
}

internal static class FileErrors
{
    public static FileOperationException InvalidPath(string message = "La ruta no es válida.")
    {
        return Error(400, FileErrorCodes.InvalidPath, message);
    }

    public static FileOperationException InvalidRequest(string message = "La petición de archivos no es válida.")
    {
        return Error(400, FileErrorCodes.InvalidRequest, message);
    }

    public static FileOperationException RootNotFound()
    {
        return Error(404, FileErrorCodes.RootNotFound, "La carpeta autorizada no existe o ya no está disponible.");
    }

    public static FileOperationException RootExists()
    {
        return Error(409, FileErrorCodes.RootExists, "Esa carpeta ya está autorizada.");
    }

    public static FileOperationException InvalidRootPath(string message = "La carpeta seleccionada no se puede autorizar.")
    {
        return Error(400, FileErrorCodes.InvalidRootPath, message);
    }

    public static FileOperationException UnsupportedRootDrive()
    {
        return Error(
            400,
            FileErrorCodes.UnsupportedRootDrive,
            "Solo se pueden autorizar carpetas de discos locales fijos.");
    }

    public static FileOperationException FileNotFound(string message = "El archivo o la carpeta no existe.")
    {
        return Error(404, FileErrorCodes.FileNotFound, message);
    }

    public static FileOperationException DirectoryNotFound(string message = "La carpeta indicada no existe.")
    {
        return Error(404, FileErrorCodes.DirectoryNotFound, message);
    }

    public static FileOperationException FileConflict(string message = "Ya existe un archivo o carpeta con ese nombre.")
    {
        return Error(409, FileErrorCodes.FileConflict, message);
    }

    public static FileOperationException NotAFile()
    {
        return Error(400, FileErrorCodes.NotAFile, "La ruta indicada no es un archivo.");
    }

    public static FileOperationException NotADirectory()
    {
        return Error(400, FileErrorCodes.NotADirectory, "La ruta indicada no es una carpeta.");
    }

    public static FileOperationException AccessDenied()
    {
        return Error(403, FileErrorCodes.AccessDenied, "Windows no permite acceder a esa ruta.");
    }

    public static FileOperationException UploadNotFound()
    {
        return Error(404, FileErrorCodes.UploadNotFound, "La subida no existe o no pertenece a este dispositivo.");
    }

    public static FileOperationException UploadConflict(string message = "La subida no está en el estado esperado.")
    {
        return Error(409, FileErrorCodes.UploadConflict, message);
    }

    public static FileOperationException UploadLost()
    {
        return Error(
            410,
            FileErrorCodes.UploadLost,
            "El archivo temporal de la subida ya no está disponible. Hay que iniciarla de nuevo.");
    }

    public static FileOperationException InvalidSha256()
    {
        return Error(
            400,
            FileErrorCodes.InvalidSha256,
            "El SHA-256 debe ser una cadena hexadecimal de 64 caracteres.");
    }

    public static FileOperationException InvalidContentRange(string message = "La cabecera Content-Range no es válida.")
    {
        return Error(400, FileErrorCodes.InvalidContentRange, message);
    }

    public static FileOperationException FileTooLarge()
    {
        return Error(413, FileErrorCodes.FileTooLarge, "El archivo supera el tamaño máximo permitido para una subida.");
    }

    public static FileOperationException InsufficientSpace()
    {
        return Error(507, FileErrorCodes.InsufficientSpace, "No hay espacio libre suficiente en el disco.");
    }

    public static FileOperationException HashMismatch()
    {
        return Error(422, FileErrorCodes.HashMismatch, "El SHA-256 del archivo no coincide con el esperado.");
    }

    public static FileOperationException RangeNotSatisfiable(long fileLength)
    {
        return new FileOperationException(
            416,
            FileErrorCodes.RangeNotSatisfiable,
            "El rango solicitado no es válido.",
            fileLength);
    }

    public static FileOperationException FilesUnavailable()
    {
        return Error(503, FileErrorCodes.FilesUnavailable, "No se pudieron consultar los archivos. Inténtalo de nuevo.");
    }

    public static FileOperationException FileOperationFailed(string message = "No se pudo completar la operación con el archivo.")
    {
        return Error(503, FileErrorCodes.FileOperationFailed, message);
    }

    public static FileOperationException DeleteFailed()
    {
        return Error(
            503,
            FileErrorCodes.DeleteFailed,
            "No se pudo enviar el archivo a la papelera de reciclaje.");
    }

    public static FileOperationException TransferNotFound()
    {
        return Error(
            404,
            FileErrorCodes.TransferNotFound,
            "La transferencia no existe o no pertenece a este dispositivo.");
    }

    public static FileOperationException TransferInProgress()
    {
        return Error(
            409,
            FileErrorCodes.TransferInProgress,
            "No se puede borrar una transferencia en curso.");
    }

    private static FileOperationException Error(int statusCode, string errorCode, string message)
    {
        return new FileOperationException(statusCode, errorCode, message);
    }
}
