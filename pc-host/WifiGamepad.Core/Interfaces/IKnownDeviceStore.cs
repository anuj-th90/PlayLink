using WifiGamepad.Core.Models;

namespace WifiGamepad.Core.Interfaces;

/// <summary>
/// Persists the set of devices that have successfully paired with this
/// host, so the dashboard can show connection history across restarts.
/// </summary>
public interface IKnownDeviceStore
{
    /// <summary>All known devices, most recently connected first.</summary>
    IReadOnlyList<KnownDevice> Devices { get; }

    /// <summary>Loads persisted devices from disk. Safe to call multiple times.</summary>
    Task LoadAsync(CancellationToken ct = default);

    /// <summary>Records a successful pairing, creating or updating the device's entry, then persists.</summary>
    Task RememberAsync(string deviceName, string address, CancellationToken ct = default);

    /// <summary>Removes one device from history and persists.</summary>
    Task ForgetAsync(string deviceName, string address, CancellationToken ct = default);

    /// <summary>Clears all history and persists.</summary>
    Task ClearAsync(CancellationToken ct = default);
}
