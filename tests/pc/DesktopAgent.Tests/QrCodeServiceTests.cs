using ControlPc.DesktopAgent.Ui.Services;

namespace ControlPc.DesktopAgent.Tests;

public sealed class QrCodeServiceTests
{
    [Fact]
    public void CreateGeometryReturnsAFrozenNonEmptyVector()
    {
        var geometry = QrCodeService.CreateGeometry(
            """{"v":"1","api":"v1","host":"192.0.2.10","port":54444,"pairingId":"abc","code":"def"}""");

        Assert.False(geometry.IsEmpty());
        Assert.True(geometry.IsFrozen);
        Assert.True(geometry.Bounds.Width > 0);
        Assert.True(geometry.Bounds.Height > 0);
    }
}
