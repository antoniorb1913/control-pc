using ControlPc.DesktopAgent.Startup;

namespace ControlPc.DesktopAgent.Tests;

public sealed class WindowsStartupRegistrationTests
{
    private const string ValueName = "Control PC";
    private const string AgentPath = @"C:\Program Files\Control PC\Agent\ControlPc.DesktopAgent.exe";

    [Fact]
    public void EnableRegistersQuotedExecutable()
    {
        var store = new FakeStartupRegistryStore();
        var registration = new WindowsStartupRegistration(store, ValueName, AgentPath);

        registration.Enable();

        Assert.Equal($"\"{AgentPath}\"", store.Read(ValueName));
        Assert.True(registration.IsEnabled);
    }

    [Fact]
    public void DisableRemovesRegisteredExecutable()
    {
        var store = new FakeStartupRegistryStore();
        var registration = new WindowsStartupRegistration(store, ValueName, AgentPath);
        registration.Enable();

        registration.Disable();

        Assert.Null(store.Read(ValueName));
        Assert.False(registration.IsEnabled);
    }

    [Fact]
    public void IsEnabledIsFalseWhenRegisteredExecutableIsDifferent()
    {
        var store = new FakeStartupRegistryStore();
        store.Write(ValueName, "\"C:\\OtraRuta\\ControlPc.DesktopAgent.exe\"");
        var registration = new WindowsStartupRegistration(store, ValueName, AgentPath);

        Assert.False(registration.IsEnabled);
    }

    private sealed class FakeStartupRegistryStore : IStartupRegistryStore
    {
        private readonly Dictionary<string, string> _values = new(StringComparer.Ordinal);

        public string? Read(string valueName) =>
            _values.TryGetValue(valueName, out var value) ? value : null;

        public void Write(string valueName, string value) => _values[valueName] = value;

        public void Delete(string valueName) => _values.Remove(valueName);
    }
}
