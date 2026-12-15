namespace ControlPc.Core.Ipc;

public sealed class SensorPipeException : Exception
{
    public SensorPipeException()
        : this("error", "El servicio de sensores devolvió un error.")
    {
    }

    public SensorPipeException(string message)
        : this("error", message)
    {
    }

    public SensorPipeException(string message, Exception innerException)
        : this("error", message, innerException)
    {
    }

    public SensorPipeException(string code, string message)
        : base(message)
    {
        Code = code;
    }

    public SensorPipeException(string code, string message, Exception innerException)
        : base(message, innerException)
    {
        Code = code;
    }

    public string Code { get; }
}
