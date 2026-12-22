namespace ControlPc.DesktopAgent.Tests;

public sealed class SingleInstanceGuardTests
{
    [Fact]
    public void SecondGuardForSameNameIsNotFirstInstance()
    {
        var name = CreateName();
        using var first = new SingleInstanceGuard(name);
        using var second = new SingleInstanceGuard(name);

        Assert.True(first.IsFirstInstance);
        Assert.False(second.IsFirstInstance);
    }

    [Fact]
    public void NameCanBeReusedAfterGuardIsDisposed()
    {
        var name = CreateName();
        var first = new SingleInstanceGuard(name);
        Assert.True(first.IsFirstInstance);
        first.Dispose();

        using var second = new SingleInstanceGuard(name);
        Assert.True(second.IsFirstInstance);
    }

    private static string CreateName() => "ControlPc.Tests." + Guid.NewGuid().ToString("N");
}
