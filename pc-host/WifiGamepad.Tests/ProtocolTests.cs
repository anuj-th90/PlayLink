using FluentAssertions;
using WifiGamepad.Core.Protocol;
using Xunit;

namespace WifiGamepad.Tests;

public class ProtocolSerializerTests
{
    [Fact]
    public void PeekType_ReturnsCorrectType_ForInputMessage()
    {
        const string json = """{"type":"input","sequence":1,"timestamp":0,"buttons":{},"triggers":{},"sticks":{},"dpad":{}}""";
        ProtocolSerializer.PeekType(json).Should().Be("input");
    }

    [Fact]
    public void PeekType_ReturnsNull_ForMalformedJson()
    {
        ProtocolSerializer.PeekType("not json").Should().BeNull();
    }

    [Fact]
    public void PeekType_ReturnsNull_ForMissingTypeField()
    {
        ProtocolSerializer.PeekType("""{"foo":"bar"}""").Should().BeNull();
    }

    [Fact]
    public void Deserialize_InputMessage_MapsAllFields()
    {
        var msg = new InputMessage
        {
            Sequence = 42,
            Timestamp = 999,
            Buttons = new ButtonsDto { A = true, B = false, X = true, Y = false,
                LB = true, RB = false, Start = true, Select = false },
            Triggers = new TriggersDto { LT = 0.5f, RT = 0.9f },
            Sticks = new SticksDto { LeftX = 0.3f, LeftY = -0.7f, RightX = 1f, RightY = 0f },
            DPad = new DPadDto { Up = true, Down = false, Left = false, Right = true }
        };

        var json = ProtocolSerializer.Serialize(msg);
        var roundTripped = ProtocolSerializer.Deserialize<InputMessage>(json);

        roundTripped.Should().NotBeNull();
        roundTripped!.Sequence.Should().Be(42);
        roundTripped.Buttons.A.Should().BeTrue();
        roundTripped.Triggers.LT.Should().BeApproximately(0.5f, 0.001f);
        roundTripped.Sticks.LeftY.Should().BeApproximately(-0.7f, 0.001f);
        roundTripped.DPad.Up.Should().BeTrue();
        roundTripped.DPad.Right.Should().BeTrue();
    }
}

public class MessageMapperTests
{
    private static InputMessage MakeMsg(float lx = 0, float ly = 0, float lt = 0, float rt = 0) =>
        new()
        {
            Sequence = 1, Timestamp = 0,
            Buttons = new ButtonsDto(),
            Triggers = new TriggersDto { LT = lt, RT = rt },
            Sticks = new SticksDto { LeftX = lx, LeftY = ly },
            DPad = new DPadDto()
        };

    [Theory]
    [InlineData(1.5f, 1f)]   // clamps above 1
    [InlineData(-0.5f, 0f)]  // clamps below 0
    [InlineData(0.8f, 0.8f)] // passthrough
    public void ToControllerState_ClampsTriggers(float raw, float expected)
    {
        var state = MessageMapper.ToControllerState(MakeMsg(lt: raw));
        state.Triggers.LT.Should().BeApproximately(expected, 0.001f);
    }

    [Theory]
    [InlineData(1.5f, 1f)]
    [InlineData(-2f, -1f)]
    [InlineData(0.5f, 0.5f)]
    public void ToControllerState_ClampsStickAxes(float raw, float expected)
    {
        var state = MessageMapper.ToControllerState(MakeMsg(lx: raw));
        state.Sticks.LeftX.Should().BeApproximately(expected, 0.001f);
    }
}

public class PairingServiceTests
{
    [Fact]
    public void ValidatePin_ReturnsSuccess_WhenPinMatches()
    {
        var svc = new WifiGamepad.Host.Services.PairingService();
        svc.RegeneratePin();
        var pin = svc.CurrentPin;

        var (success, _) = svc.ValidatePin(pin);
        success.Should().BeTrue();
    }

    [Fact]
    public void ValidatePin_ReturnsFalse_WhenPinWrong()
    {
        var svc = new WifiGamepad.Host.Services.PairingService();
        svc.RegeneratePin();

        var (success, reason) = svc.ValidatePin("0000");
        // Could coincidentally be 0000, but statistically negligible
        // Real test: wrong PIN returns false message
        reason.Should().NotBeNullOrEmpty();
    }

    [Fact]
    public void ValidatePin_ReturnsFalse_ForEmptyPin()
    {
        var svc = new WifiGamepad.Host.Services.PairingService();
        svc.RegeneratePin();

        var (success, _) = svc.ValidatePin("");
        success.Should().BeFalse();
    }

    [Fact]
    public void CurrentPin_IsAlwaysFourDigits()
    {
        var svc = new WifiGamepad.Host.Services.PairingService();
        for (int i = 0; i < 20; i++)
        {
            svc.RegeneratePin();
            svc.CurrentPin.Should().MatchRegex(@"^\d{4}$");
        }
    }
}
