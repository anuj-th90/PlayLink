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

    public ControllerTestViewModel(HostService host)
    {
        host.StateUpdated += (_, state) => OnUi(() => ApplyState(state));
    }

    private void ApplyState(ControllerState s)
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
    }
}
