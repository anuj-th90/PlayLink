using System.Drawing;
using System.Drawing.Imaging;
using System.IO;
using System.Windows.Media.Imaging;
using QRCoder;

namespace WifiGamepad.Host.Services;

/// <summary>
/// Generates QR code images from pairing URIs.
/// </summary>
public static class QrCodeService
{
    /// <summary>
    /// Generates a QR code BitmapImage from a URI string.
    /// The QR encodes: wfgp://IP:PORT?pin=XXXX
    /// </summary>
    public static BitmapImage GenerateQrCode(string data, int size = 200)
    {
        using var generator = new QRCodeGenerator();
        var qrData = generator.CreateQrCode(data, QRCodeGenerator.ECCLevel.Q);
        using var qrCode = new QRCode(qrData);

        // White modules on transparent background → we'll invert for dark theme
        using var bitmap = qrCode.GetGraphic(
            pixelsPerModule: size / qrData.ModuleMatrix.Count,
            darkColor: Color.White,
            lightColor: Color.FromArgb(0x1A, 0x1A, 0x2E),  // dark background
            drawQuietZones: true);

        return BitmapToBitmapImage(bitmap);
    }

    private static BitmapImage BitmapToBitmapImage(Bitmap bitmap)
    {
        using var ms = new MemoryStream();
        bitmap.Save(ms, ImageFormat.Png);
        ms.Seek(0, SeekOrigin.Begin);

        var bi = new BitmapImage();
        bi.BeginInit();
        bi.StreamSource = ms;
        bi.CacheOption = BitmapCacheOption.OnLoad;
        bi.EndInit();
        bi.Freeze(); // thread-safe
        return bi;
    }
}
