namespace WifiGamepad.Core.Models;

public sealed class ConnectedDevice
{
    public required string DeviceName { get; init; }
    public required string RemoteAddress { get; init; }
    public DateTime ConnectedAt { get; init; } = DateTime.UtcNow;
    public DateTime LastInputAt { get; set; } = DateTime.UtcNow;
    public long InputSequence { get; set; }

    /// <summary>Last reported phone battery level, or null if not yet received.</summary>
    public int? BatteryPercent { get; set; }
    public bool BatteryCharging { get; set; }

    public string DisplayName => $"{DeviceName} ({RemoteAddress})";
}
