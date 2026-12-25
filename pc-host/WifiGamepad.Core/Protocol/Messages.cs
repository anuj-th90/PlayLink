using System.Text.Json;
using System.Text.Json.Serialization;

namespace WifiGamepad.Core.Protocol;

// ─── Shared serializer options ───────────────────────────────────────────────

public static class ProtocolSerializer
{
    public static readonly JsonSerializerOptions Options = new()
    {
        PropertyNamingPolicy = JsonNamingPolicy.CamelCase,
        DefaultIgnoreCondition = JsonIgnoreCondition.WhenWritingNull,
        WriteIndented = false
    };

    public static string Serialize<T>(T message) =>
        JsonSerializer.Serialize(message, Options);

    public static T? Deserialize<T>(string json) =>
        JsonSerializer.Deserialize<T>(json, Options);

    /// <summary>Reads the "type" field without full deserialization.</summary>
    public static string? PeekType(string json)
    {
        try
        {
            using var doc = JsonDocument.Parse(json);
            return doc.RootElement.TryGetProperty("type", out var t)
                ? t.GetString()
                : null;
        }
        catch { return null; }
    }
}

// ─── Message type constants ───────────────────────────────────────────────────

public static class MessageType
{
    public const string Pair = "pair";
    public const string PairResult = "pair_result";
    public const string Input = "input";
    public const string Ping = "ping";
    public const string Pong = "pong";
    public const string Disconnect = "disconnect";
    public const string Rumble = "rumble";
    public const string Battery = "battery";
}

// ─── Android → PC messages ────────────────────────────────────────────────────

public sealed class PairMessage
{
    [JsonPropertyName("type")] public string Type => MessageType.Pair;
    [JsonPropertyName("pin")] public required string Pin { get; init; }
    [JsonPropertyName("deviceName")] public required string DeviceName { get; init; }
}

public sealed class InputMessage
{
    [JsonPropertyName("type")] public string Type => MessageType.Input;
    [JsonPropertyName("sequence")] public long Sequence { get; init; }
    [JsonPropertyName("timestamp")] public long Timestamp { get; init; }
    [JsonPropertyName("buttons")] public required ButtonsDto Buttons { get; init; }
    [JsonPropertyName("triggers")] public required TriggersDto Triggers { get; init; }
    [JsonPropertyName("sticks")] public required SticksDto Sticks { get; init; }
    [JsonPropertyName("dpad")] public required DPadDto DPad { get; init; }
}

public sealed class ButtonsDto
{
    [JsonPropertyName("a")] public bool A { get; init; }
    [JsonPropertyName("b")] public bool B { get; init; }
    [JsonPropertyName("x")] public bool X { get; init; }
    [JsonPropertyName("y")] public bool Y { get; init; }
    [JsonPropertyName("lb")] public bool LB { get; init; }
    [JsonPropertyName("rb")] public bool RB { get; init; }
    [JsonPropertyName("start")] public bool Start { get; init; }
    [JsonPropertyName("select")] public bool Select { get; init; }
    [JsonPropertyName("ls")] public bool LS { get; init; }
    [JsonPropertyName("rs")] public bool RS { get; init; }
    [JsonPropertyName("guide")] public bool Guide { get; init; }
}

public sealed class TriggersDto
{
    [JsonPropertyName("lt")] public float LT { get; init; }
    [JsonPropertyName("rt")] public float RT { get; init; }
}

public sealed class SticksDto
{
    [JsonPropertyName("leftX")] public float LeftX { get; init; }
    [JsonPropertyName("leftY")] public float LeftY { get; init; }
    [JsonPropertyName("rightX")] public float RightX { get; init; }
    [JsonPropertyName("rightY")] public float RightY { get; init; }
}

public sealed class DPadDto
{
    [JsonPropertyName("up")] public bool Up { get; init; }
    [JsonPropertyName("down")] public bool Down { get; init; }
    [JsonPropertyName("left")] public bool Left { get; init; }
    [JsonPropertyName("right")] public bool Right { get; init; }
}

public sealed class PingMessage
{
    [JsonPropertyName("type")] public string Type => MessageType.Ping;
    [JsonPropertyName("timestamp")] public long Timestamp { get; init; }
}

/// <summary>
/// Phone battery level, sent periodically (and on significant change) so the
/// dashboard can warn before the controller dies mid-session.
/// </summary>
public sealed class BatteryMessage
{
    [JsonPropertyName("type")] public string Type => MessageType.Battery;
    [JsonPropertyName("percent")] public int Percent { get; init; }
    [JsonPropertyName("charging")] public bool Charging { get; init; }
}

// ─── PC → Android messages ────────────────────────────────────────────────────

public sealed class PairResultMessage
{
    [JsonPropertyName("type")] public string Type => MessageType.PairResult;
    [JsonPropertyName("success")] public bool Success { get; init; }
    [JsonPropertyName("message")] public required string Message { get; init; }
}

public sealed class PongMessage
{
    [JsonPropertyName("type")] public string Type => MessageType.Pong;
    [JsonPropertyName("timestamp")] public long Timestamp { get; init; }
}

public sealed class DisconnectMessage
{
    [JsonPropertyName("type")] public string Type => MessageType.Disconnect;
    [JsonPropertyName("reason")] public required string Reason { get; init; }
}

/// <summary>
/// Force-feedback (rumble) command from the game, relayed from the virtual
/// gamepad's XInput feedback to the Android client. Motor values are 0–255,
/// matching XInput's native range (large = low-frequency/strong, small =
/// high-frequency/sharp).
/// </summary>
public sealed class RumbleMessage
{
    [JsonPropertyName("type")] public string Type => MessageType.Rumble;
    [JsonPropertyName("largeMotor")] public byte LargeMotor { get; init; }
    [JsonPropertyName("smallMotor")] public byte SmallMotor { get; init; }
}

// ─── UDP discovery beacon ─────────────────────────────────────────────────────

public sealed class DiscoveryBeacon
{
    [JsonPropertyName("type")] public string Type => "beacon";
    [JsonPropertyName("name")] public required string Name { get; init; }
    [JsonPropertyName("ip")] public required string Ip { get; init; }
    [JsonPropertyName("port")] public int Port { get; init; }
    [JsonPropertyName("version")] public string Version => "1";
}
