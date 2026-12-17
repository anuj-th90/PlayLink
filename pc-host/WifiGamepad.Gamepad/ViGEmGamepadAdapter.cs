using Nefarius.ViGEm.Client;
using Nefarius.ViGEm.Client.Targets;
using Nefarius.ViGEm.Client.Targets.Xbox360;
using Serilog;
using WifiGamepad.Core.Interfaces;
using WifiGamepad.Core.Models;

namespace WifiGamepad.Gamepad;

/// <summary>
/// Virtual gamepad adapter using the ViGEmBus kernel driver.
///
/// Requirements:
/// ─────────────
/// • ViGEmBus driver must be installed on the target Windows PC.
///   Download: https://github.com/nefarius/ViGEmBus/releases
///   The installer is named ViGEmBus_Setup_*.exe.
///
/// • The Nefarius.ViGEm.Client NuGet package provides the .NET API.
///   It targets .NET Standard 2.0 and works on .NET 10.
///
/// What this creates:
/// ─────────────────
/// An Xbox 360 HID device that Windows recognizes as a standard gamepad.
/// Games using XInput or DirectInput will see it as "Xbox 360 Controller".
/// You can verify it in: Control Panel → Devices → Game Controllers.
///
/// Thread safety: UpdateState and ResetAll are called from the networking
/// thread and must not block. ViGEm updates are synchronous but very fast.
/// </summary>
public sealed class ViGEmGamepadAdapter : WifiGamepad.Core.Interfaces.IVirtualGamepad
{
    private static readonly ILogger Log = Serilog.Log.ForContext<ViGEmGamepadAdapter>();

    private ViGEmClient? _client;
    private IXbox360Controller? _controller;
    private readonly object _lock = new();

    public string AdapterName => "ViGEmBus Xbox 360 Controller";
    public bool IsConnected { get; private set; }

    public event EventHandler<(byte LargeMotor, byte SmallMotor)>? RumbleReceived;

    public Task<bool> ConnectAsync(CancellationToken ct = default)
    {
        try
        {
            _client = new ViGEmClient();
            _controller = _client.CreateXbox360Controller();
            // Subscribed with a lambda (parameter types omitted) rather than a
            // named method: the compiler infers both parameter types from
            // IXbox360Controller.FeedbackReceived's own delegate signature, so
            // this line compiles without this file needing to name the
            // event-args type — its exact namespace differs across
            // Nefarius.ViGEm.Client versions, which is what broke the build.
            _controller.FeedbackReceived += (sender, e) =>
            {
                try
                {
                    RumbleReceived?.Invoke(this, (e.LargeMotor, e.SmallMotor));
                }
                catch (Exception ex)
                {
                    Log.Warning("RumbleReceived handler threw: {Message}", ex.Message);
                }
            };
            _controller.Connect();
            IsConnected = true;
            Log.Information("ViGEmBus Xbox 360 virtual controller connected");
            return Task.FromResult(true);
        }
        catch (Exception ex)
        {
            Log.Error(ex, "Failed to connect ViGEmBus adapter. Is ViGEmBus driver installed?");
            Cleanup();
            return Task.FromResult(false);
        }
    }

    public Task DisconnectAsync(CancellationToken ct = default)
    {
        ResetAll();
        Cleanup();
        Log.Information("ViGEmBus Xbox 360 virtual controller disconnected");
        return Task.CompletedTask;
    }

    public void UpdateState(ControllerState state)
    {
        lock (_lock)
        {
            if (_controller is null || !IsConnected) return;
            try
            {
                // Face Buttons
                _controller.SetButtonState(Xbox360Button.A, state.Buttons.A);
                _controller.SetButtonState(Xbox360Button.B, state.Buttons.B);
                _controller.SetButtonState(Xbox360Button.X, state.Buttons.X);
                _controller.SetButtonState(Xbox360Button.Y, state.Buttons.Y);

                // Shoulder buttons
                _controller.SetButtonState(Xbox360Button.LeftShoulder, state.Buttons.LB);
                _controller.SetButtonState(Xbox360Button.RightShoulder, state.Buttons.RB);

                // Menu buttons
                _controller.SetButtonState(Xbox360Button.Start, state.Buttons.Start);
                _controller.SetButtonState(Xbox360Button.Back, state.Buttons.Select);
                _controller.SetButtonState(Xbox360Button.Guide, state.Buttons.Guide);

                // Stick clicks
                _controller.SetButtonState(Xbox360Button.LeftThumb, state.Buttons.LeftStickClick);
                _controller.SetButtonState(Xbox360Button.RightThumb, state.Buttons.RightStickClick);

                // D-Pad
                _controller.SetButtonState(Xbox360Button.Up, state.DPad.Up);
                _controller.SetButtonState(Xbox360Button.Down, state.DPad.Down);
                _controller.SetButtonState(Xbox360Button.Left, state.DPad.Left);
                _controller.SetButtonState(Xbox360Button.Right, state.DPad.Right);

                // Triggers: 0–1 → 0–255
                _controller.SetSliderValue(
                    Xbox360Slider.LeftTrigger,
                    FloatToByte(state.Triggers.LT));

                _controller.SetSliderValue(
                    Xbox360Slider.RightTrigger,
                    FloatToByte(state.Triggers.RT));

                // Analog sticks
                _controller.SetAxisValue(
                    Xbox360Axis.LeftThumbX,
                    FloatToShort(state.Sticks.LeftX));

                _controller.SetAxisValue(
                    Xbox360Axis.LeftThumbY,
                    FloatToShort(state.Sticks.LeftY));

                _controller.SetAxisValue(
                    Xbox360Axis.RightThumbX,
                    FloatToShort(state.Sticks.RightX));

                _controller.SetAxisValue(
                    Xbox360Axis.RightThumbY,
                    FloatToShort(state.Sticks.RightY));
            }
            catch (Exception ex)
            {
                Log.Warning("UpdateState failed: {Message}", ex.Message);
            }
        }
    }

    public void ResetAll() => UpdateState(ControllerState.Neutral);

    private static byte FloatToByte(float v) => (byte)Math.Clamp(v * 255f, 0f, 255f);

    private static short FloatToShort(float v) =>
        (short)Math.Clamp(v * 32767f, -32768f, 32767f);

    private void Cleanup()
    {
        IsConnected = false;
        // The feedback subscription is a lambda, not a named method, so it
        // can't be individually unsubscribed by reference — Disconnect()
        // below detaches the controller from the driver, and dropping the
        // _controller reference afterward lets the whole object (handler
        // included) be garbage collected. No leak as long as a new
        // ConnectAsync() always replaces this instance rather than reusing it.
        try { _controller?.Disconnect(); } catch { /* ignore */ }
        try { _client?.Dispose(); } catch { /* ignore */ }
        _controller = null;
        _client = null;
    }

    public void Dispose() => Cleanup();
}
