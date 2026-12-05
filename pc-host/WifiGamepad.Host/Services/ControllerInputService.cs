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

    // ─── Latency tracking ────────────────────────────────────────────────────
    // One-way latency from Android timestamp → PC receive time.
    // Clocks may not be synchronised, so treat as a relative/comparative measure.

    private const int LatencyWindowSize = 60; // rolling window (≈1 s at 60 Hz)
    private readonly Queue<double> _latencyWindow = new(LatencyWindowSize);
    private long _totalMessages;
    private long _droppedMessages;

    /// <summary>Latest one-way latency estimate in milliseconds.</summary>
    public double LatencyMs { get; private set; }

    /// <summary>Rolling average latency over the last <see cref="LatencyWindowSize"/> messages.</summary>
    public double AverageLatencyMs { get; private set; }

    /// <summary>Total accepted input messages since last Reset.</summary>
    public long TotalMessages => _totalMessages;

    /// <summary>Total stale/dropped messages since last Reset.</summary>
    public long DroppedMessages => _droppedMessages;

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
            _droppedMessages++;
            return;
        }

        _lastSequence = msg.Sequence;
        _totalMessages++;
        device.InputSequence = msg.Sequence;

        // ─── Latency estimate ─────────────────────────────────────────────
        if (msg.Timestamp > 0)
        {
            var nowMs  = DateTimeOffset.UtcNow.ToUnixTimeMilliseconds();
            var deltaMs = nowMs - msg.Timestamp;

            // Only trust positive deltas — clocks may be skewed
            if (deltaMs is >= 0 and < 10_000)
            {
                LatencyMs = deltaMs;

                if (_latencyWindow.Count >= LatencyWindowSize)
                    _latencyWindow.Dequeue();
                _latencyWindow.Enqueue(deltaMs);
                AverageLatencyMs = _latencyWindow.Average();

                Log.Verbose("Input latency={LatMs:F1}ms avg={AvgMs:F1}ms seq={Seq}",
                    deltaMs, AverageLatencyMs, msg.Sequence);
            }
        }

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
        _totalMessages = 0;
        _droppedMessages = 0;
        _latencyWindow.Clear();
        LatencyMs = 0;
        AverageLatencyMs = 0;
        CurrentState = ControllerState.Neutral;
        _gamepad.ResetAll();
        StateUpdated?.Invoke(this, CurrentState);
    }
}
