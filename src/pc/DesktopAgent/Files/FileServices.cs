using ControlPc.DesktopAgent.Storage;

namespace ControlPc.DesktopAgent.Files;

internal sealed class FileServices
{
    public FileServices(
        AgentStorage storage,
        TimeProvider? timeProvider = null,
        FileTransferOptions? options = null,
        IRecycleBin? recycleBin = null)
    {
        ArgumentNullException.ThrowIfNull(storage);

        var clock = timeProvider ?? TimeProvider.System;
        Options = (options ?? FileTransferOptions.Default).Validate();
        var bin = recycleBin ?? new WindowsRecycleBin();
        Roots = new AuthorizedRootService(storage, clock);
        Transfers = new FileTransferService(storage, clock);
        Catalog = new FileCatalogService(Roots);
        Downloads = new FileDownloadService(Roots, Transfers, storage, clock);
        Uploads = new FileUploadService(Roots, Transfers, storage, Options, clock);
        Deletions = new FileDeletionService(Roots, bin, storage, clock);
    }

    public FileTransferOptions Options { get; }

    public AuthorizedRootService Roots { get; }

    public FileTransferService Transfers { get; }

    public FileCatalogService Catalog { get; }

    public FileDownloadService Downloads { get; }

    public FileUploadService Uploads { get; }

    public FileDeletionService Deletions { get; }
}
