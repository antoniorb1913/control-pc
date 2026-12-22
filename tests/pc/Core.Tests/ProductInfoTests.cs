using ControlPc.Core;

namespace ControlPc.Core.Tests;

public sealed class ProductInfoTests
{
    [Fact]
    public void DisplayNameIsExpected()
    {
        Assert.Equal("Control PC", ProductInfo.DisplayName);
    }

    [Fact]
    public void ServiceNameIsExpected()
    {
        Assert.Equal("ControlPcSensorService", ProductInfo.ServiceName);
    }

    [Fact]
    public void CleanupHelperServiceNameIsExpected()
    {
        Assert.Equal("ControlPcCleanupHelper", ProductInfo.CleanupHelperServiceName);
    }

    [Fact]
    public void ApiVersionIsExpected()
    {
        Assert.Equal("v1", ProductInfo.ApiVersion);
    }
}
