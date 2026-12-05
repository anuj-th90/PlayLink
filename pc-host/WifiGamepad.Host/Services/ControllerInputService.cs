using Serilog;
using WifiGamepad.Core.Interfaces;
using WifiGamepad.Core.Models;
using WifiGamepad.Core.Protocol;

namespace WifiGamepad.Host.Services;

/// <summary>
/// Receives parsed controller input messages, validates sequence numbers,
/// maps to domain state, and feeds the virtual gamepad.
/// </summary>
public sealed class ControllerInputService
{
    private static readonly ILogger Log = Serilog.Log.ForContext<ControllerInputService>();

    private readonly IVirtualGamepad _gamepad;
    private long _lastSequence = -1;

    public ControllerState CurrentState { get; private set; } = ControllerState.Neutral;

    public event EventHandler<ControllerState>? StateUpdated;

    public ControllerInputService(IVirtualGamepad gamepad)
    {
        _gamepad = gamepad;
    }

    public void ProcessInput(InputMessage msg, ConnectedDevice device)
    {
        // Discard stale / out-of-order messages
        // Allow wrap-around by checking if sequence jumped backwards by more than 1000
        if (msg.Sequence < _lastSequence && _lastSequence - msg.Sequence < 1000)
        {
            Log.Verbose("Discarded stale input seq={Seq} (last={Last})", msg.Sequence, _lastSequence);
            return;
        }

        _lastSequence = msg.Sequence;
        device.InputSequence = msg.Sequence;

        var state = MessageMapper.ToControllerState(msg);
        CurrentState = state;

        // Feed the virtual gamepad (ViGEm or Mock)
        _gamepad.UpdateState(state);

        // Notify UI
        StateUpdated?.Invoke(this, state);
    }

    public void Reset()
    {
        _lastSequence = -1;
        CurrentState = ControllerState.Neutral;
        _gamepad.ResetAll();
        StateUpdated?.Invoke(this, CurrentState);
    }
}
