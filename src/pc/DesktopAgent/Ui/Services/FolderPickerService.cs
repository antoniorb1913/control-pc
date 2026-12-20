using Microsoft.Win32;
using Window = System.Windows.Window;

namespace ControlPc.DesktopAgent.Ui.Services;

internal interface IFolderPicker
{
    string? PickFolder();
}

internal sealed class WpfFolderPicker : IFolderPicker
{
    public string? PickFolder()
    {
        var dialog = new OpenFolderDialog
        {
            Title = "Selecciona una carpeta para autorizarla",
            Multiselect = false,
        };
        var owner = System.Windows.Application.Current?.MainWindow;
        var result = owner is Window window ? dialog.ShowDialog(window) : dialog.ShowDialog();
        return result == true ? dialog.FolderName : null;
    }
}
