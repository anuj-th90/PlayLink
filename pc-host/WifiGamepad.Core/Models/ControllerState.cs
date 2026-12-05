namespace WifiGamepad.Core.Models;

/// <summary>
/// Immutable snapshot of all controller inputs at a given moment.
/// </summary>
public sealed record ControllerState
{
    public ButtonState Buttons { get; init; } = new();
    public TriggerState Triggers { get; init; } = new();
    public StickState Sticks { get; init; } = new();
    public DPadState DPad { get; init; } = new();

    public static ControllerState Neutral => new();
}

public sealed record ButtonState
{
    public bool A { get; init; }
    public bool B { get; init; }
    public bool X { get; init; }
    public bool Y { get; init; }
    public bool LB { get; init; }
    public bool RB { get; init; }
    public bool Start { get; init; }
    public bool Select { get; init; }
    public bool LeftStickClick { get; init; }
    public bool RightStickClick { get; init; }
    public bool Guide { get; init; }
}

public sealed record TriggerState
{
    /// <summary>Left trigger: 0.0 (released) to 1.0 (fully pressed).</summary>
    public float LT { get; init; }
    /// <summary>Right trigger: 0.0 (released) to 1.0 (fully pressed).</summary>
    public float RT { get; init; }
}

public sealed record StickState
{
    /// <summary>Left stick X axis: -1.0 (left) to +1.0 (right).</summary>
    public float LeftX { get; init; }
    /// <summary>Left stick Y axis: -1.0 (down) to +1.0 (up).</summary>
    public float LeftY { get; init; }
    /// <summary>Right stick X axis: -1.0 (left) to +1.0 (right).</summary>
    public float RightX { get; init; }
    /// <summary>Right stick Y axis: -1.0 (down) to +1.0 (up).</summary>
    public float RightY { get; init; }
}

public sealed record DPadState
{
    public bool Up { get; init; }
    public bool Down { get; init; }
    public bool Left { get; init; }
    public bool Right { get; init; }
}
