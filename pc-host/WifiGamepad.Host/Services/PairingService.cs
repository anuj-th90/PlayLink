using Serilog;

namespace WifiGamepad.Host.Services;

/// <summary>
/// Manages the 4-digit PIN for secure device pairing.
/// </summary>
public sealed class PairingService
{
    private static readonly ILogger Log = Serilog.Log.ForContext<PairingService>();
    private readonly Random _rng = new();

    public string CurrentPin { get; private set; } = "0000";
    public string? PendingClientAddress { get; private set; }

    public void RegeneratePin()
    {
        CurrentPin = _rng.Next(1000, 9999).ToString("D4");
        Log.Information("Pairing PIN generated: {PIN}", CurrentPin);
    }

    public void SetPendingClient(string address)
    {
        PendingClientAddress = address;
    }

    public (bool success, string reason) ValidatePin(string pin)
    {
        if (string.IsNullOrWhiteSpace(pin))
            return (false, "No PIN provided");

        if (pin != CurrentPin)
        {
            Log.Warning("Invalid PIN attempt: {Provided} vs {Expected}", pin, CurrentPin);
            return (false, "Invalid PIN");
        }

        return (true, "Connected");
    }
}
