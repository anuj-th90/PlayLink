using Serilog;
using WifiGamepad.Core.Interfaces;

namespace WifiGamepad.Gamepad;

/// <summary>
/// Creates the best available virtual gamepad adapter.
/// Order of preference: ViGEmBus → Mock (never silent).
/// </summary>
public static class GamepadFactory
{
    private static readonly ILogger Log = Serilog.Log.ForContext(typeof(GamepadFactory));

    public static IVirtualGamepad Create()
    {
        // Check if ViGEmBus types can be loaded (driver may not be installed)
        try
        {
            var adapter = new ViGEmGamepadAdapter();
            Log.Information("ViGEmBus adapter selected");
            return adapter;
        }
        catch (Exception ex)
        {
            Log.Warning(ex, "ViGEmBus unavailable; falling back to MockVirtualGamepad. " +
                "Install ViGEmBus for real controller support: " +
                "https://github.com/nefarius/ViGEmBus/releases");
            return new MockVirtualGamepad();
        }
    }
}
