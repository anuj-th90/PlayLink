using WifiGamepad.Core.Models;

namespace WifiGamepad.Core.Interfaces;

/// <summary>
/// Abstraction over a Windows virtual gamepad device.
/// Implementations must be thread-safe.
/// </summary>
public interface IVirtualGamepad : IDisposable
{
    /// <summary>Human-readable name of the driver/adapter in use.</summary>
    string AdapterName { get; }

    /// <summary>True if the virtual controller is currently active.</summary>
    bool IsConnected { get; }

    /// <summary>
    /// Attempts to connect (register) the virtual controller with the driver.
    /// Must be called before any state updates.
    /// </summary>
    Task<bool> ConnectAsync(CancellationToken ct = default);

    /// <summary>
    /// Disconnects the virtual controller from the driver.
    /// Automatically resets all inputs before disconnecting.
    /// </summary>
    Task DisconnectAsync(CancellationToken ct = default);

    /// <summary>
    /// Applies a complete controller state snapshot to the virtual device.
    /// </summary>
    void UpdateState(ControllerState state);

    /// <summary>Resets all axes and buttons to neutral (zero) state.</summary>
    void ResetAll();

    /// <summary>
    /// Raised when the game sends force-feedback (rumble) to the virtual
    /// controller. Large/small motor values are 0–255 (XInput native range).
    /// May be raised on a driver callback thread.
    /// </summary>
    event EventHandler<(byte LargeMotor, byte SmallMotor)>? RumbleReceived;
}
