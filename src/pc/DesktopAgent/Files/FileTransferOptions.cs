namespace ControlPc.DesktopAgent.Files;

internal sealed record FileTransferOptions
{
    public const long DefaultMaxUploadBytes = 50L * 1024 * 1024 * 1024;
    public const int DefaultMaxChunkBytes = 4 * 1024 * 1024;
    public const int DefaultHistoryLimit = 50;
    public const int MaxHistoryLimit = 100;

    public static FileTransferOptions Default { get; } = new();

    public long MaxUploadBytes { get; init; } = DefaultMaxUploadBytes;

    public int MaxChunkBytes { get; init; } = DefaultMaxChunkBytes;

    public FileTransferOptions Validate()
    {
        if (MaxUploadBytes < 1)
        {
            throw new ArgumentOutOfRangeException(
                nameof(MaxUploadBytes),
                MaxUploadBytes,
                "El tamaño máximo de subida debe ser positivo.");
        }

        if (MaxChunkBytes < 1)
        {
            throw new ArgumentOutOfRangeException(
                nameof(MaxChunkBytes),
                MaxChunkBytes,
                "El tamaño máximo de cada bloque de subida debe ser positivo.");
        }

        return this;
    }
}
