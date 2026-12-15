using System.Globalization;
using ControlPc.Core;
using ControlPc.SensorService;
using ControlPc.SensorService.Ipc;
using ControlPc.SensorService.Sensors;
using Microsoft.Extensions.Configuration;
using Microsoft.Extensions.Hosting;

var builder = Host.CreateApplicationBuilder(new HostApplicationBuilderSettings
{
    Args = args,
    ContentRootPath = AppContext.BaseDirectory,
});

builder.Services.AddWindowsService(options => options.ServiceName = ProductInfo.ServiceName);

var sensorServiceOptions = ReadSensorServiceOptions(builder.Configuration);
builder.Services.AddSingleton(sensorServiceOptions);
builder.Services.AddSingleton<ISensorSource, LibreHardwareMonitorSource>();
builder.Services.AddSingleton<SensorRuntime>();
builder.Services.AddSingleton<SensorRequestDispatcher>();
builder.Services.AddHostedService<SensorMonitoringService>();
builder.Services.AddHostedService<SensorPipeServer>();

var host = builder.Build();
host.Run();

static SensorServiceOptions ReadSensorServiceOptions(IConfiguration configuration)
{
    var configuredValue = configuration["SensorService:SampleIntervalMilliseconds"];

    if (string.IsNullOrWhiteSpace(configuredValue))
    {
        return new SensorServiceOptions().Validate();
    }

    if (!int.TryParse(configuredValue, NumberStyles.Integer, CultureInfo.InvariantCulture, out var sampleInterval))
    {
        throw new InvalidOperationException(
            "SensorService:SampleIntervalMilliseconds debe ser un número entero.");
    }

    return new SensorServiceOptions { SampleIntervalMilliseconds = sampleInterval }.Validate();
}
