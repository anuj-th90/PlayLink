namespace WifiGamepad.Core.Models;

public sealed class ConnectedDevice
{
    public required string DeviceName { get; init; }
    public required string RemoteAddress { get; init; }
    public DateTime ConnectedAt { get; init; } = DateTime.UtcNow;
    public DateTime LastInputAt { get; set; } = DateTime.UtcNow;
    public long InputSequence { get; set; }

    public string DisplayName => $"{DeviceName} ({RemoteAddress})";
}
