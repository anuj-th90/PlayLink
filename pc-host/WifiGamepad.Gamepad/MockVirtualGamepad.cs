using Serilog;
using WifiGamepad.Core.Interfaces;
using WifiGamepad.Core.Models;

namespace WifiGamepad.Gamepad;

/// <summary>
/// DEVELOPMENT / FALLBACK ADAPTER — Does NOT create a real Windows gamepad device.
///
/// This adapter is used when ViGEmBus is not installed or unavailable.
/// It logs controller inputs to the Serilog sink but does NOT feed any
/// HID device. Games will NOT see this controller.
///
/// To get a real Xbox-compatible virtual controller, install ViGEmBus:
/// https://github.com/nefarius/ViGEmBus/releases
/// </summary>
public sealed class MockVirtualGamepad : IVirtualGamepad
{
    private static readonly ILogger Log = Serilog.Log.ForContext<MockVirtualGamepad>();

    public string AdapterName => "MockAdapter (NO REAL DEVICE — install ViGEmBus for game support)";
    public bool IsConnected { get; private set; }

    // No real driver to receive feedback from — never raised.
    public event EventHandler<(byte LargeMotor, byte SmallMotor)>? RumbleReceived;

    public Task<bool> ConnectAsync(CancellationToken ct = default)
    {
        IsConnected = true;
        Log.Warning("MockVirtualGamepad connected. This is a development stub — no real controller created.");
        return Task.FromResult(true);
    }

    public Task DisconnectAsync(CancellationToken ct = default)
    {
        ResetAll();
        IsConnected = false;
        Log.Warning("MockVirtualGamepad disconnected.");
        return Task.CompletedTask;
    }

    public void UpdateState(ControllerState state)
    {
        // Log at verbose level to avoid flooding at 60 Hz
        Log.Verbose("[MOCK] Buttons: A={A} B={B} X={X} Y={Y} LB={LB} RB={RB} | " +
                    "LT={LT:F2} RT={RT:F2} | LS=({LX:F2},{LY:F2}) RS=({RX:F2},{RY:F2}) | " +
                    "DPad: U={U} D={D} L={L} R={R}",
            state.Buttons.A, state.Buttons.B, state.Buttons.X, state.Buttons.Y,
            state.Buttons.LB, state.Buttons.RB,
            state.Triggers.LT, state.Triggers.RT,
            state.Sticks.LeftX, state.Sticks.LeftY,
            state.Sticks.RightX, state.Sticks.RightY,
            state.DPad.Up, state.DPad.Down, state.DPad.Left, state.DPad.Right);
    }

    public void ResetAll() => Log.Debug("[MOCK] Controller reset to neutral state.");

    public void Dispose() => IsConnected = false;
}
