using System.IO;

namespace ControlPc.DesktopAgent;

internal sealed class AgentPaths
{
    public AgentPaths(string dataDirectory)
    {
        ArgumentException.ThrowIfNullOrWhiteSpace(dataDirectory);
        DataDirectory = dataDirectory;
    }

    public string DataDirectory { get; }

    public string DatabasePath => Path.Combine(DataDirectory, "controlpc-agent.db");

    public string CertificatePath => Path.Combine(DataDirectory, "agent-tls.pfx.dpapi");

    public static AgentPaths Default => new(
        Path.Combine(
            Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
            "ControlPc",
            "Agent"));
}
