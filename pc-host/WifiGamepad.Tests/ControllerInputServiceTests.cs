using FluentAssertions;
using NSubstitute;
using WifiGamepad.Core.Interfaces;
using WifiGamepad.Core.Models;
using WifiGamepad.Core.Protocol;
using WifiGamepad.Host.Services;
using Xunit;

namespace WifiGamepad.Tests;

public class ControllerInputServiceTests
{
    private static IVirtualGamepad MockGamepad()
    {
        var g = Substitute.For<IVirtualGamepad>();
        g.IsConnected.Returns(true);
        return g;
    }

    private static ConnectedDevice Device() => new()
    {
        DeviceName    = "TestPhone",
        RemoteAddress = "192.168.1.50"
    };

    private static InputMessage MakeInput(long seq, bool aBtn = false, float lt = 0f) => new()
    {
        Sequence  = seq,
        Timestamp = DateTimeOffset.UtcNow.ToUnixTimeMilliseconds(),
        Buttons   = new ButtonsDto { A = aBtn },
        Triggers  = new TriggersDto { LT = lt, RT = 0f },
        Sticks    = new SticksDto(),
        DPad      = new DPadDto()
    };

    [Fact]
    public void ProcessInput_DiscardsStaleSequence()
    {
        var svc = new ControllerInputService(MockGamepad());
        var dev = Device();
        svc.ProcessInput(MakeInput(10, aBtn: false), dev);
        svc.ProcessInput(MakeInput(5,  aBtn: true),  dev); // stale
        svc.CurrentState.Buttons.A.Should().BeFalse();
    }

    [Fact]
    public void ProcessInput_AcceptsLargeBackwardJumpAsNewSession()
    {
        var svc = new ControllerInputService(MockGamepad());
        var dev = Device();
        svc.ProcessInput(MakeInput(5000, aBtn: false), dev);
        svc.ProcessInput(MakeInput(1,    aBtn: true),  dev); // delta > 1000 = new session
        svc.CurrentState.Buttons.A.Should().BeTrue();
    }

    [Fact]
    public void ProcessInput_TreesSmallBackwardJumpAsStale()
    {
        var svc = new ControllerInputService(MockGamepad());
        var dev = Device();
        svc.ProcessInput(MakeInput(5000, aBtn: false), dev);
        svc.ProcessInput(MakeInput(4500, aBtn: true),  dev); // delta < 1000 = stale
        svc.CurrentState.Buttons.A.Should().BeFalse();
    }

    [Fact]
    public void ProcessInput_UpdatesCurrentState()
    {
        var svc = new ControllerInputService(MockGamepad());
        svc.ProcessInput(MakeInput(1, aBtn: true, lt: 0.75f), Device());
        svc.CurrentState.Buttons.A.Should().BeTrue();
        svc.CurrentState.Triggers.LT.Should().BeApproximately(0.75f, 0.001f);
    }

    [Fact]
    public void ProcessInput_FeedsVirtualGamepad()
    {
        var gamepad = MockGamepad();
        var svc     = new ControllerInputService(gamepad);
        svc.ProcessInput(MakeInput(1, aBtn: true), Device());
        gamepad.Received(1).UpdateState(Arg.Is<ControllerState>(s => s.Buttons.A));
    }

    [Fact]
    public void ProcessInput_UpdatesDeviceSequence()
    {
        var dev = Device();
        new ControllerInputService(MockGamepad()).ProcessInput(MakeInput(42), dev);
        dev.InputSequence.Should().Be(42);
    }

    [Fact]
    public void Reset_ClearsStateToNeutral()
    {
        var svc = new ControllerInputService(MockGamepad());
        svc.ProcessInput(MakeInput(1, aBtn: true, lt: 1f), Device());
        svc.Reset();
        svc.CurrentState.Buttons.A.Should().BeFalse();
        svc.CurrentState.Triggers.LT.Should().Be(0f);
    }

    [Fact]
    public void Reset_CallsResetAllOnGamepad()
    {
        var gamepad = MockGamepad();
        var svc     = new ControllerInputService(gamepad);
        svc.Reset();
        gamepad.Received(1).ResetAll();
    }

    [Fact]
    public void Reset_RaisesStateUpdatedEventWithNeutralState()
    {
        var svc = new ControllerInputService(MockGamepad());
        ControllerState? received = null;
        svc.StateUpdated += (_, s) => received = s;
        svc.Reset();
        received!.Buttons.A.Should().BeFalse();
        received.Triggers.LT.Should().Be(0f);
    }

    [Fact]
    public void ProcessInput_RaisesStateUpdatedEvent()
    {
        var svc = new ControllerInputService(MockGamepad());
        ControllerState? received = null;
        svc.StateUpdated += (_, s) => received = s;
        svc.ProcessInput(MakeInput(1, aBtn: true), Device());
        received!.Buttons.A.Should().BeTrue();
    }

    [Fact]
    public void ProcessInput_DoesNotRaiseEvent_ForStaleSequence()
    {
        var svc   = new ControllerInputService(MockGamepad());
        var count = 0;
        svc.StateUpdated += (_, _) => count++;
        svc.ProcessInput(MakeInput(10), Device());
        svc.ProcessInput(MakeInput(5),  Device()); // stale
        count.Should().Be(1);
    }

    [Fact]
    public void ProcessInput_AcceptsSameLowSeqAfterReset()
    {
        var svc = new ControllerInputService(MockGamepad());
        var dev = Device();
        svc.ProcessInput(MakeInput(100, aBtn: false), dev);
        svc.Reset();
        svc.ProcessInput(MakeInput(1, aBtn: true), dev);
        svc.CurrentState.Buttons.A.Should().BeTrue();
    }
}
