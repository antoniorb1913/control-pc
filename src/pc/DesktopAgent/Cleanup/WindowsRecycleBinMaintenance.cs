using System.Runtime.ExceptionServices;
using System.Runtime.InteropServices;

namespace ControlPc.DesktopAgent.Cleanup;

internal sealed class WindowsRecycleBinMaintenance : IRecycleBinMaintenance
{
    private const uint EmptyFlags = 0x00000001 | 0x00000002 | 0x00000004;
    private const string EmptyFailureMessage =
        "No se pudo vaciar la papelera de reciclaje. Cierra los archivos que estén en uso y vuelve a intentarlo.";
    private const string QueryFailureMessage = "No se pudo consultar la papelera de reciclaje.";

    public RecycleBinStats Query()
    {
        return RunOnSta(QueryCore);
    }

    public RecycleBinEmptyOutcome Empty()
    {
        return RunOnSta(EmptyCore);
    }

    private static RecycleBinStats QueryCore()
    {
        var info = new RecycleBinInfo
        {
            Size = (uint)Marshal.SizeOf<RecycleBinInfo>(),
        };
        var result = SHQueryRecycleBin(null, ref info);

        if (result < 0)
        {
            throw new InvalidOperationException(QueryFailureMessage);
        }

        return new RecycleBinStats(info.Files, info.Bytes);
    }

    private static RecycleBinEmptyOutcome EmptyCore()
    {
        var before = QueryCore();

        if (before.Files == 0 && before.Bytes == 0)
        {
            return new RecycleBinEmptyOutcome(true, 0, 0, 0, 0, null);
        }

        var result = SHEmptyRecycleBin(IntPtr.Zero, null, EmptyFlags);
        var after = QueryCore();
        var deletedFiles = Math.Max(0, before.Files - after.Files);
        var deletedBytes = Math.Max(0, before.Bytes - after.Bytes);

        return new RecycleBinEmptyOutcome(
            result >= 0,
            deletedFiles,
            deletedBytes,
            after.Files,
            after.Bytes,
            result >= 0 ? null : EmptyFailureMessage);
    }

    private static T RunOnSta<T>(Func<T> operation)
    {
        T result = default!;
        Exception? failure = null;
        var worker = new Thread(
            () =>
            {
                try
                {
                    result = operation();
                }
                catch (Exception exception)
                {
                    failure = exception;
                }
            });
        worker.SetApartmentState(ApartmentState.STA);
        worker.IsBackground = true;
        worker.Start();
        worker.Join();

        if (failure is not null)
        {
            ExceptionDispatchInfo.Capture(failure).Throw();
        }

        return result;
    }

    [DllImport("shell32.dll", CharSet = CharSet.Unicode, EntryPoint = "SHQueryRecycleBinW", PreserveSig = true)]
    private static extern int SHQueryRecycleBin(string? rootPath, ref RecycleBinInfo info);

    [DllImport("shell32.dll", CharSet = CharSet.Unicode, EntryPoint = "SHEmptyRecycleBinW", PreserveSig = true)]
    private static extern int SHEmptyRecycleBin(IntPtr window, string? rootPath, uint flags);

    [StructLayout(LayoutKind.Sequential)]
    private struct RecycleBinInfo
    {
        public uint Size;

        public long Bytes;

        public long Files;
    }
}
