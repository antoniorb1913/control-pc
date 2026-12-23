using System.ComponentModel;
using System.Diagnostics;
using System.Runtime.InteropServices;

namespace ControlPc.DesktopAgent.Services;

internal sealed class WindowsServiceControl : IAgentServiceControl
{
    private const uint ScManagerConnect = 0x0001;
    private const uint ServiceQueryStatus = 0x0004;
    private const uint ServiceStart = 0x0010;
    private const uint ServiceStopped = 0x00000001;
    private const uint ServiceStartPending = 0x00000002;
    private const uint ServiceRunning = 0x00000004;
    private const int ErrorServiceAlreadyRunning = 1056;
    private const int ErrorServiceDoesNotExist = 1060;

    public void EnsureRunning(string serviceName, TimeSpan timeout)
    {
        ArgumentException.ThrowIfNullOrWhiteSpace(serviceName);
        ArgumentOutOfRangeException.ThrowIfLessThanOrEqual(timeout, TimeSpan.Zero);

        var serviceManager = OpenSCManager(null, null, ScManagerConnect);
        if (serviceManager == IntPtr.Zero)
        {
            throw CreateWin32Exception(
                "No se pudo abrir el administrador de servicios de Windows."
            );
        }

        try
        {
            var service = OpenService(
                serviceManager,
                serviceName,
                ServiceQueryStatus | ServiceStart
            );
            if (service == IntPtr.Zero)
            {
                var error = Marshal.GetLastWin32Error();
                if (error == ErrorServiceDoesNotExist)
                {
                    throw new InvalidOperationException(
                        $"El servicio de Windows {serviceName} no está instalado.",
                        new Win32Exception(error)
                    );
                }

                throw CreateWin32Exception(
                    $"No se pudo abrir el servicio de Windows {serviceName}.",
                    error
                );
            }

            try
            {
                EnsureServiceRunning(service, serviceName, timeout);
            }
            finally
            {
                _ = CloseServiceHandle(service);
            }
        }
        finally
        {
            _ = CloseServiceHandle(serviceManager);
        }
    }

    private static void EnsureServiceRunning(
        IntPtr service,
        string serviceName,
        TimeSpan timeout)
    {
        var state = QueryServiceState(service, serviceName);

        if (state == ServiceRunning)
        {
            return;
        }

        if (state == ServiceStopped)
        {
            if (!StartService(service, 0, IntPtr.Zero))
            {
                var error = Marshal.GetLastWin32Error();
                if (error != ErrorServiceAlreadyRunning)
                {
                    throw CreateWin32Exception(
                        $"No se pudo iniciar el servicio de Windows {serviceName}.",
                        error
                    );
                }
            }
        }
        else if (state != ServiceStartPending)
        {
            throw new InvalidOperationException(
                $"El servicio de Windows {serviceName} no se puede iniciar en su estado actual ({state})."
            );
        }

        var stopwatch = Stopwatch.StartNew();
        while (stopwatch.Elapsed < timeout)
        {
            var currentState = QueryServiceState(service, serviceName);
            if (currentState == ServiceRunning)
            {
                return;
            }

            if (currentState == ServiceStopped)
            {
                throw new InvalidOperationException(
                    $"El servicio de Windows {serviceName} se detuvo antes de terminar de arrancar."
                );
            }

            Thread.Sleep(100);
        }

        throw new TimeoutException(
            $"El servicio de Windows {serviceName} no alcanzó el estado En ejecución en {timeout.TotalSeconds:0} s."
        );
    }

    private static uint QueryServiceState(IntPtr service, string serviceName)
    {
        if (!QueryServiceStatus(service, out var status))
        {
            throw CreateWin32Exception(
                $"No se pudo consultar el estado del servicio de Windows {serviceName}."
            );
        }

        return status.CurrentState;
    }

    private static Win32Exception CreateWin32Exception(string message, int error = 0)
    {
        var code = error != 0 ? error : Marshal.GetLastWin32Error();
        var systemMessage = new Win32Exception(code).Message;
        return new Win32Exception(code, $"{message} Código {code}: {systemMessage}");
    }

    [StructLayout(LayoutKind.Sequential)]
    private struct ServiceStatus
    {
        public uint ServiceType;
        public uint CurrentState;
        public uint ControlsAccepted;
        public uint Win32ExitCode;
        public uint ServiceSpecificExitCode;
        public uint CheckPoint;
        public uint WaitHint;
    }

    [DllImport("advapi32.dll", EntryPoint = "OpenSCManagerW", CharSet = CharSet.Unicode, SetLastError = true)]
    private static extern IntPtr OpenSCManager(
        string? machineName,
        string? databaseName,
        uint desiredAccess
    );

    [DllImport("advapi32.dll", EntryPoint = "OpenServiceW", CharSet = CharSet.Unicode, SetLastError = true)]
    private static extern IntPtr OpenService(
        IntPtr serviceManager,
        string serviceName,
        uint desiredAccess
    );

    [DllImport("advapi32.dll", EntryPoint = "StartServiceW", SetLastError = true)]
    [return: MarshalAs(UnmanagedType.Bool)]
    private static extern bool StartService(
        IntPtr service,
        int argumentCount,
        IntPtr arguments
    );

    [DllImport("advapi32.dll", SetLastError = true)]
    [return: MarshalAs(UnmanagedType.Bool)]
    private static extern bool QueryServiceStatus(
        IntPtr service,
        out ServiceStatus serviceStatus
    );

    [DllImport("advapi32.dll", SetLastError = true)]
    [return: MarshalAs(UnmanagedType.Bool)]
    private static extern bool CloseServiceHandle(IntPtr serviceHandle);
}
