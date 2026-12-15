using System.ComponentModel;
using System.Windows;
using System.Windows.Controls;
using ControlPc.DesktopAgent.Ui;
using ControlPc.DesktopAgent.Ui.ViewModels;

namespace ControlPc.DesktopAgent;

public partial class MainWindow : Window
{
    private bool _allowClose;

    internal MainWindow(MainViewModel viewModel)
    {
        ArgumentNullException.ThrowIfNull(viewModel);

        InitializeComponent();
        DataContext = viewModel;
        IsVisibleChanged += OnWindowIsVisibleChanged;
    }

    public event EventHandler? HiddenToTray;

    public void AllowClose()
    {
        _allowClose = true;
    }

    internal void ShowPage(MainPage page)
    {
        ShowWindowCore();

        if (PageTabs.SelectedIndex != (int)page)
        {
            PageTabs.SelectedIndex = (int)page;
        }

        Activate();
    }

    public void ShowWindow()
    {
        ShowWindowCore();
        Activate();
    }

    protected override void OnClosing(CancelEventArgs e)
    {
        if (!_allowClose)
        {
            e.Cancel = true;
            Hide();

            if (DataContext is MainViewModel viewModel)
            {
                _ = viewModel.OnWindowHiddenAsync();
            }

            HiddenToTray?.Invoke(this, EventArgs.Empty);
        }

        base.OnClosing(e);
    }

    protected override void OnStateChanged(EventArgs e)
    {
        base.OnStateChanged(e);

        if (WindowState == WindowState.Minimized && DataContext is MainViewModel viewModel)
        {
            _ = viewModel.OnWindowHiddenAsync();
        }
        else if (IsVisible && DataContext is MainViewModel normalViewModel)
        {
            _ = normalViewModel.OnWindowShownAsync();
        }
    }

    private void OnWindowIsVisibleChanged(object sender, DependencyPropertyChangedEventArgs e)
    {
        if (IsVisible && e.NewValue is true && DataContext is MainViewModel viewModel)
        {
            _ = viewModel.OnWindowShownAsync();
        }
    }

    private async void PageTabsSelectionChanged(object sender, SelectionChangedEventArgs e)
    {
        if (!ReferenceEquals(e.Source, PageTabs) || DataContext is not MainViewModel viewModel)
        {
            return;
        }

        await viewModel.SelectPageAsync(PageTabs.SelectedIndex);
    }

    private void ExitButtonClick(object sender, RoutedEventArgs e)
    {
        if (System.Windows.Application.Current is App app)
        {
            app.RequestExit();
        }
    }

    private void ShowWindowCore()
    {
        if (!IsVisible)
        {
            Show();
        }

        if (WindowState == WindowState.Minimized)
        {
            WindowState = WindowState.Normal;
        }
    }
}
