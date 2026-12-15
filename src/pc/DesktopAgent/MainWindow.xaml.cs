using System.Windows;
using ControlPc.Core;

namespace ControlPc.DesktopAgent;

public partial class MainWindow : Window
{
    public MainWindow()
    {
        InitializeComponent();
        Title = $"{ProductInfo.DisplayName} — agente de escritorio";
    }
}
