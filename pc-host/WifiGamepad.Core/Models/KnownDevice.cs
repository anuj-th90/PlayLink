using System.Text.Json.Serialization;

namespace WifiGamepad.Core.Models;

/// <summary>
/// A device that has successfully paired with this host before.
/// Persisted locally so the host can show connection history and
/// recognize returning devices (no credential/secret is stored — the
/// PIN itself is still required for every new pairing).
/// </summary>
public sealed class KnownDevice
{
    [JsonPropertyName("deviceName")] public required string DeviceName { get; set; }
    [JsonPropertyName("lastAddress")] public required string LastAddress { get; set; }
    [JsonPropertyName("firstConnectedAt")] public DateTime FirstConnectedAt { get; set; } = DateTime.UtcNow;
    [JsonPropertyName("lastConnectedAt")] public DateTime LastConnectedAt { get; set; } = DateTime.UtcNow;
    [JsonPropertyName("connectionCount")] public int ConnectionCount { get; set; } = 1;

    public string DisplayName => $"{DeviceName} ({LastAddress})";
}
