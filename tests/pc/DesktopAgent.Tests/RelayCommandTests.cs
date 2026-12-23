using ControlPc.DesktopAgent.Ui.ViewModels;

namespace ControlPc.DesktopAgent.Tests;

public sealed class RelayCommandTests
{
    [Fact]
    public void ExecuteInvokesTheActionWhenAllowed()
    {
        var executed = false;
        var command = new RelayCommand(() => executed = true);

        command.Execute(null);

        Assert.True(executed);
    }

    [Fact]
    public void ExecuteDoesNothingWhenCanExecuteIsFalse()
    {
        var executed = false;
        var command = new RelayCommand(() => executed = true, () => false);

        Assert.False(command.CanExecute(null));

        command.Execute(null);

        Assert.False(executed);
    }
}
