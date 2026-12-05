using CommunityToolkit.Mvvm.ComponentModel;
using WifiGamepad.Core.Models;
using WifiGamepad.Host.Services;

namespace WifiGamepad.Host.ViewModels;

public sealed partial class ControllerTestViewModel : ViewModelBase
{
    // ─── Buttons ──────────────────────────────────────────────────────────────
    [ObservableProperty] private bool _buttonA;
    [ObservableProperty] private bool _buttonB;
    [ObservableProperty] private bool _buttonX;
    [ObservableProperty] private bool _buttonY;
    [ObservableProperty] private bool _buttonLB;
    [ObservableProperty] private bool _buttonRB;
    [ObservableProperty] private bool _buttonStart;
    [ObservableProperty] private bool _buttonSelect;

    // ─── Triggers ─────────────────────────────────────────────────────────────
    [ObservableProperty] private float _triggerLT;
    [ObservableProperty] private float _triggerRT;
    [ObservableProperty] private string _triggerLTText = "0.00";
    [ObservableProperty] private string _triggerRTText = "0.00";

    // ─── Sticks ───────────────────────────────────────────────────────────────
    [ObservableProperty] private float _leftStickX;
    [ObservableProperty] private float _leftStickY;
    [ObservableProperty] private float _rightStickX;
    [ObservableProperty] private float _rightStickY;
    [ObservableProperty] private string _leftStickText = "(0.00, 0.00)";
    [ObservableProperty] private string _rightStickText = "(0.00, 0.00)";

    // ─── D-Pad ────────────────────────────────────────────────────────────────
    [ObservableProperty] private bool _dpadUp;
    [ObservableProperty] private bool _dpadDown;
    [ObservableProperty] private bool _dpadLeft;
    [ObservableProperty] private bool _dpadRight;

    // ─── Misc ─────────────────────────────────────────────────────────────────
    [ObservableProperty] private long _inputSequence;
    [ObservableProperty] private string _lastUpdateTime = "—";

    // ─── Latency / stats ──────────────────────────────────────────────────────
    [ObservableProperty] private string _latencyText = "—";
    [ObservableProperty] private string _avgLatencyText = "—";
    [ObservableProperty] private string _inputRateText = "—";
    [ObservableProperty] private long _totalMessages;
    [ObservableProperty] private long _droppedMessages;

    private DateTime _lastRateCheck = DateTime.UtcNow;
    private long _lastMessageCount;

    private readonly ControllerInputService _inputService;

    public ControllerTestViewModel(HostService host, ControllerInputService inputService)
    {
        _inputService = inputService;
        host.StateUpdated += (_, state) => OnUi(() => ApplyState(state, inputService));
    }

    private void ApplyState(ControllerState s, ControllerInputService svc)
    {
        ButtonA = s.Buttons.A;
        ButtonB = s.Buttons.B;
        ButtonX = s.Buttons.X;
        ButtonY = s.Buttons.Y;
        ButtonLB = s.Buttons.LB;
        ButtonRB = s.Buttons.RB;
        ButtonStart = s.Buttons.Start;
        ButtonSelect = s.Buttons.Select;

        TriggerLT = s.Triggers.LT;
        TriggerRT = s.Triggers.RT;
        TriggerLTText = s.Triggers.LT.ToString("F2");
        TriggerRTText = s.Triggers.RT.ToString("F2");

        LeftStickX = s.Sticks.LeftX;
        LeftStickY = s.Sticks.LeftY;
        RightStickX = s.Sticks.RightX;
        RightStickY = s.Sticks.RightY;
        LeftStickText = $"({s.Sticks.LeftX:F2}, {s.Sticks.LeftY:F2})";
        RightStickText = $"({s.Sticks.RightX:F2}, {s.Sticks.RightY:F2})";

        DpadUp = s.DPad.Up;
        DpadDown = s.DPad.Down;
        DpadLeft = s.DPad.Left;
        DpadRight = s.DPad.Right;

        LastUpdateTime = DateTime.Now.ToString("HH:mm:ss.fff");

        // ─── Latency & rate ───────────────────────────────────────────────
        LatencyText    = svc.LatencyMs > 0 ? $"{svc.LatencyMs:F0} ms" : "—";
        AvgLatencyText = svc.AverageLatencyMs > 0 ? $"{svc.AverageLatencyMs:F1} ms" : "—";
        TotalMessages  = svc.TotalMessages;
        DroppedMessages = svc.DroppedMessages;

        // Rolling Hz estimate over ~1 s windows
        var now     = DateTime.UtcNow;
        var elapsed = (now - _lastRateCheck).TotalSeconds;
        if (elapsed >= 1.0)
        {
            var msgs  = svc.TotalMessages - _lastMessageCount;
            var hz    = msgs / elapsed;
            InputRateText    = $"{hz:F1} Hz";
            _lastRateCheck   = now;
            _lastMessageCount = svc.TotalMessages;
        }
    }
}
