using WifiGamepad.Core.Models;

namespace WifiGamepad.Core.Protocol;

public static class MessageMapper
{
    public static ControllerState ToControllerState(InputMessage msg) => new()
    {
        Buttons = new ButtonState
        {
            A = msg.Buttons.A,
            B = msg.Buttons.B,
            X = msg.Buttons.X,
            Y = msg.Buttons.Y,
            LB = msg.Buttons.LB,
            RB = msg.Buttons.RB,
            Start = msg.Buttons.Start,
            Select = msg.Buttons.Select,
            LeftStickClick = msg.Buttons.LS,
            RightStickClick = msg.Buttons.RS,
            Guide = msg.Buttons.Guide
        },
        Triggers = new TriggerState
        {
            LT = Clamp01(msg.Triggers.LT),
            RT = Clamp01(msg.Triggers.RT)
        },
        Sticks = new StickState
        {
            LeftX = ClampAxis(msg.Sticks.LeftX),
            LeftY = ClampAxis(msg.Sticks.LeftY),
            RightX = ClampAxis(msg.Sticks.RightX),
            RightY = ClampAxis(msg.Sticks.RightY)
        },
        DPad = new DPadState
        {
            Up = msg.DPad.Up,
            Down = msg.DPad.Down,
            Left = msg.DPad.Left,
            Right = msg.DPad.Right
        }
    };

    private static float Clamp01(float v) => Math.Clamp(v, 0f, 1f);
    private static float ClampAxis(float v) => Math.Clamp(v, -1f, 1f);
}
