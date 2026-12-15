using System.Windows.Media;
using Net.Codecrete.QrCodeGenerator;

namespace ControlPc.DesktopAgent.Ui.Services;

internal static class QrCodeService
{
    public static Geometry CreateGeometry(string payload)
    {
        ArgumentException.ThrowIfNullOrWhiteSpace(payload);

        var qrCode = QrCode.EncodeText(payload, QrCode.Ecc.Medium);
        // El margen blanco de 4 módulos lo aporta el borde de la vista.
        var geometry = Geometry.Parse(qrCode.ToGraphicsPath(0));
        geometry.Freeze();
        return geometry;
    }
}
