namespace ControlPc.DesktopAgent.Cleanup;

internal static class CleanupErrorCodes
{
    public const string InvalidRequest = "cleanup_invalid_request";
    public const string InvalidCategory = "cleanup_invalid_category";
    public const string ConfirmationInvalid = "cleanup_confirmation_invalid";
    public const string CategoryUnavailable = "cleanup_category_unavailable";
    public const string CleanupFailed = "cleanup_failed";
}

internal sealed class CleanupOperationException : Exception
{
    public CleanupOperationException(int statusCode, string errorCode, string message)
        : base(message)
    {
        StatusCode = statusCode;
        ErrorCode = errorCode;
    }

    public int StatusCode { get; }

    public string ErrorCode { get; }
}

internal static class CleanupErrors
{
    public static CleanupOperationException InvalidRequest(string message)
    {
        return Error(400, CleanupErrorCodes.InvalidRequest, message);
    }

    public static CleanupOperationException InvalidCategory(string message)
    {
        return Error(400, CleanupErrorCodes.InvalidCategory, message);
    }

    public static CleanupOperationException ConfirmationInvalid()
    {
        return Error(
            409,
            CleanupErrorCodes.ConfirmationInvalid,
            "La vista previa ha caducado o la confirmación no es válida. Vuelve a cargar la limpieza.");
    }

    public static CleanupOperationException CategoryUnavailable(string categoryName)
    {
        return Error(
            409,
            CleanupErrorCodes.CategoryUnavailable,
            $"La categoría «{categoryName}» no está disponible en este momento. Vuelve a cargar la vista previa.");
    }

    public static CleanupOperationException CleanupFailed()
    {
        return Error(
            503,
            CleanupErrorCodes.CleanupFailed,
            "No se pudo completar la limpieza. Inténtalo de nuevo.");
    }

    private static CleanupOperationException Error(int statusCode, string errorCode, string message)
    {
        return new CleanupOperationException(statusCode, errorCode, message);
    }
}
