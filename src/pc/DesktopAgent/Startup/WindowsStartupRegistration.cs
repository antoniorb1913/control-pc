using Microsoft.Win32;

namespace ControlPc.DesktopAgent.Startup;

internal interface IStartupRegistryStore
{
    string? Read(string valueName);

    void Write(string valueName, string value);

    void Delete(string valueName);
}

internal sealed class RegistryStartupStore : IStartupRegistryStore
{
    private const string RunKeyPath = @"Software\Microsoft\Windows\CurrentVersion\Run";

    public string? Read(string valueName)
    {
        using var key = Registry.CurrentUser.OpenSubKey(RunKeyPath);
        return key?.GetValue(valueName) as string;
    }

    public void Write(string valueName, string value)
    {
        using var key =
            Registry.CurrentUser.CreateSubKey(RunKeyPath, writable: true)
            ?? throw new InvalidOperationException(
                "No se pudo abrir la clave de inicio automático de Windows."
            );
        key.SetValue(valueName, value, RegistryValueKind.String);
    }

    public void Delete(string valueName)
    {
        using var key = Registry.CurrentUser.OpenSubKey(RunKeyPath, writable: true);
        key?.DeleteValue(valueName, throwOnMissingValue: false);
    }
}

internal interface IStartupRegistration
{
    bool IsEnabled { get; }

    void Enable();

    void Disable();
}

internal sealed class WindowsStartupRegistration : IStartupRegistration
{
    private readonly IStartupRegistryStore _store;
    private readonly string _valueName;
    private readonly string _executablePath;

    public WindowsStartupRegistration()
        : this(
            new RegistryStartupStore(),
            AgentDefaults.StartupRegistryValueName,
            ResolveExecutablePath()
        )
    { }

    internal WindowsStartupRegistration(
        IStartupRegistryStore store,
        string valueName,
        string executablePath
    )
    {
        ArgumentNullException.ThrowIfNull(store);
        ArgumentException.ThrowIfNullOrWhiteSpace(valueName);
        ArgumentException.ThrowIfNullOrWhiteSpace(executablePath);

        _store = store;
        _valueName = valueName;
        _executablePath = executablePath;
    }

    public bool IsEnabled =>
        string.Equals(
            _store.Read(_valueName),
            BuildCommand(),
            StringComparison.OrdinalIgnoreCase
        );

    public void Enable() => _store.Write(_valueName, BuildCommand());

    public void Disable() => _store.Delete(_valueName);

    private string BuildCommand() => $"\"{_executablePath}\"";

    private static string ResolveExecutablePath()
    {
        var executablePath = Environment.ProcessPath;
        if (!string.IsNullOrWhiteSpace(executablePath))
        {
            return executablePath;
        }

        throw new InvalidOperationException(
            "No se pudo determinar la ruta del agente de escritorio."
        );
    }
}
