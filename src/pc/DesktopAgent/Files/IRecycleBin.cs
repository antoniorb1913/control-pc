using System.Runtime.InteropServices;
using System.Text;

namespace ControlPc.DesktopAgent.Files;

internal interface IRecycleBin
{
    bool DeleteToRecycleBin(string fullPath);
}

internal sealed class WindowsRecycleBin : IRecycleBin
{
    private const uint DeleteOperation = 0x0003;
    private const ushort DeleteFlags = 0x0004 | 0x0010 | 0x0040 | 0x0400 | 0x4000;

    public bool DeleteToRecycleBin(string fullPath)
    {
        ArgumentException.ThrowIfNullOrWhiteSpace(fullPath);

        var completed = false;
        Exception? failure = null;
        var worker = new Thread(
            () =>
            {
                try
                {
                    completed = DeleteCore(fullPath);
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
            throw failure;
        }

        return completed;
    }

    private static bool DeleteCore(string fullPath)
    {
        // SHFileOperation espera una lista terminada en doble NUL, incluso con una sola ruta.
        var fromBytes = Encoding.Unicode.GetBytes(fullPath + "\0\0");
        var from = Marshal.AllocHGlobal(fromBytes.Length);

        try
        {
            Marshal.Copy(fromBytes, 0, from, fromBytes.Length);
            var operation = new FileOperation
            {
                Function = DeleteOperation,
                From = from,
                To = IntPtr.Zero,
                Flags = DeleteFlags,
                NameMappings = IntPtr.Zero,
                ProgressTitle = IntPtr.Zero,
            };
            return SHFileOperation(ref operation) == 0 && operation.AnyOperationsAborted == 0;
        }
        finally
        {
            Marshal.FreeHGlobal(from);
        }
    }

    [DllImport("shell32.dll", CharSet = CharSet.Unicode, EntryPoint = "SHFileOperationW", SetLastError = true)]
    private static extern int SHFileOperation(ref FileOperation operation);

    [StructLayout(LayoutKind.Sequential, CharSet = CharSet.Unicode)]
    private struct FileOperation
    {
        public IntPtr Window;

        public uint Function;

        public IntPtr From;

        public IntPtr To;

        public ushort Flags;

        public int AnyOperationsAborted;

        public IntPtr NameMappings;

        public IntPtr ProgressTitle;
    }
}
