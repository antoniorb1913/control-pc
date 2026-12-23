using Drawing = System.Drawing;
using Forms = System.Windows.Forms;

namespace ControlPc.DesktopAgent.Ui.Services;

internal sealed class TrayIconService : IDisposable
{
    private const string AppIconResourceUri = "pack://application:,,,/Assets/ControlPc.ico";

    private readonly Forms.NotifyIcon _notifyIcon;
    private readonly Forms.ContextMenuStrip _contextMenu;
    private readonly Drawing.Icon _icon;
    private bool _disposed;

    public TrayIconService(
        Action openMain,
        Action openStatus,
        Action openPairing,
        Action exit)
    {
        ArgumentNullException.ThrowIfNull(openMain);
        ArgumentNullException.ThrowIfNull(openStatus);
        ArgumentNullException.ThrowIfNull(openPairing);
        ArgumentNullException.ThrowIfNull(exit);

        _icon = LoadIcon();
        _contextMenu = new Forms.ContextMenuStrip();
        _contextMenu.Items.Add("Abrir Control PC", image: null, (_, _) => InvokeOnUi(openMain));
        _contextMenu.Items.Add("Ver estado", image: null, (_, _) => InvokeOnUi(openStatus));
        _contextMenu.Items.Add("Emparejar dispositivo", image: null, (_, _) => InvokeOnUi(openPairing));
        _contextMenu.Items.Add(new Forms.ToolStripSeparator());
        _contextMenu.Items.Add("Salir", image: null, (_, _) => InvokeOnUi(exit));

        _notifyIcon = new Forms.NotifyIcon
        {
            Icon = _icon,
            Text = "Control PC — agente local",
            ContextMenuStrip = _contextMenu,
            Visible = true
        };
        _notifyIcon.DoubleClick += (_, _) => InvokeOnUi(openMain);
    }

    public void UpdateApiStatus(bool isRunning)
    {
        _notifyIcon.Text = isRunning
            ? "Control PC — API local activa"
            : "Control PC — API local detenida";
    }

    public void Dispose()
    {
        if (_disposed)
        {
            return;
        }

        _disposed = true;
        _notifyIcon.Visible = false;
        _notifyIcon.Dispose();
        _contextMenu.Dispose();
        _icon.Dispose();
    }

    private static Drawing.Icon LoadIcon()
    {
        var resource = System.Windows.Application.GetResourceStream(
            new Uri(AppIconResourceUri, UriKind.Absolute)
        );
        if (resource is not null)
        {
            using var stream = resource.Stream;
            return new Drawing.Icon(stream, Forms.SystemInformation.SmallIconSize);
        }

        var executablePath = Environment.ProcessPath;
        if (!string.IsNullOrWhiteSpace(executablePath))
        {
            var associatedIcon = Drawing.Icon.ExtractAssociatedIcon(executablePath);
            if (associatedIcon is not null)
            {
                return associatedIcon;
            }
        }

        throw new InvalidOperationException(
            "No se pudo cargar el icono de la aplicación."
        );
    }

    private static void InvokeOnUi(Action action)
    {
        var dispatcher = System.Windows.Application.Current?.Dispatcher;

        if (dispatcher is null || dispatcher.CheckAccess())
        {
            action();
        }
        else
        {
            dispatcher.BeginInvoke(action);
        }
    }
}
