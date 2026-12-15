using Drawing = System.Drawing;
using Forms = System.Windows.Forms;

namespace ControlPc.DesktopAgent.Ui.Services;

internal sealed class TrayIconService : IDisposable
{
    private readonly Forms.NotifyIcon _notifyIcon;
    private readonly Forms.ContextMenuStrip _contextMenu;
    private readonly Drawing.Icon _icon;
    private bool _disposed;
    private bool _hiddenNotificationShown;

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

        _icon = (Drawing.Icon)Drawing.SystemIcons.Application.Clone();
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

    public void NotifyHiddenToTray()
    {
        if (_hiddenNotificationShown)
        {
            return;
        }

        _hiddenNotificationShown = true;
        _notifyIcon.ShowBalloonTip(
            3000,
            "Control PC",
            "El agente sigue ejecutándose en la bandeja. Haz clic en el icono para volver a abrirlo.",
            Forms.ToolTipIcon.Info);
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
