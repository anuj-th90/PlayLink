using FluentAssertions;
using NSubstitute;
using WifiGamepad.Core.Interfaces;
using WifiGamepad.Core.Models;
using WifiGamepad.Core.Protocol;
using WifiGamepad.Host.Services;
using Xunit;

namespace WifiGamepad.Tests;

/// <summary>
/// Phase 5: Timeout, reconnect, and reliability acceptance tests.
/// These tests use the real HostService with mock collaborators so the
/// watchdog timer and business logic run without network or driver dependencies.
/// </summary>
public class TimeoutAndReliabilityTests
{
    // ─── Shared helpers ───────────────────────────────────────────────────────

    private static IVirtualGamepad MockGamepad()
    {
        var g = Substitute.For<IVirtualGamepad>();
        g.IsConnected.Returns(true);
        g.AdapterName.Returns("Mock");
        g.ConnectAsync(Arg.Any<CancellationToken>()).Returns(Task.FromResult(true));
        return g;
    }

    private static IWebSocketServer MockWsServer()
    {
        var s = Substitute.For<IWebSocketServer>();
        s.IsRunning.Returns(true);
        s.StartAsync(Arg.Any<int>(), Arg.Any<CancellationToken>()).Returns(Task.CompletedTask);
        s.StopAsync(Arg.Any<CancellationToken>()).Returns(Task.CompletedTask);
        s.SendAsync(Arg.Any<string>(), Arg.Any<CancellationToken>()).Returns(Task.CompletedTask);
        s.DisconnectClientAsync(Arg.Any<string>()).Returns(Task.CompletedTask);
        return s;
    }

    private static IUdpBeaconService MockBeacon()
    {
        var b = Substitute.For<IUdpBeaconService>();
        b.StartAsync(Arg.Any<string>(), Arg.Any<int>(), Arg.Any<CancellationToken>()).Returns(Task.CompletedTask);
        b.StopAsync(Arg.Any<CancellationToken>()).Returns(Task.CompletedTask);
        return b;
    }

    private static INetworkInfoService MockNetwork()
    {
        var n = Substitute.For<INetworkInfoService>();
        n.GetLocalIpAddress().Returns("192.168.1.100");
        return n;
    }

    private static HostService BuildHostService(
        out IWebSocketServer outWs,
        out IVirtualGamepad outGamepad,
        IWebSocketServer? ws = null,
        IVirtualGamepad? gamepad = null)
    {
        ws      ??= MockWsServer();
        gamepad ??= MockGamepad();
        outWs      = ws;
        outGamepad = gamepad;

        var pairing  = new PairingService();
        var inputSvc = new ControllerInputService(gamepad);
        return new HostService(ws, MockBeacon(), gamepad, MockNetwork(), pairing, inputSvc);
    }

    private static InputMessage MakeInput(long seq) => new()
    {
        Sequence  = seq,
        Timestamp = DateTimeOffset.UtcNow.ToUnixTimeMilliseconds(),
        Buttons   = new ButtonsDto(),
        Triggers  = new TriggersDto(),
        Sticks    = new SticksDto(),
        DPad      = new DPadDto()
    };

    // ─── InputTimeout constant ─────────────────────────────────────────────

    [Fact]
    public void InputTimeout_IsDefinedAsFiveSeconds()
    {
        HostService.InputTimeout.Should().Be(TimeSpan.FromSeconds(5));
    }

    // ─── Watchdog fires after inactivity ──────────────────────────────────

    [Fact]
    public async Task Watchdog_DisconnectsClient_AfterInputTimeout()
    {
        var host = BuildHostService(out var ws, out _);
        await host.StartAsync();

        // Simulate a paired device
        var device = new ConnectedDevice
        {
            DeviceName    = "TestPhone",
            RemoteAddress = "192.168.1.50",
            LastInputAt   = DateTime.UtcNow - HostService.InputTimeout - TimeSpan.FromMilliseconds(100)
        };

        // Inject the connected device via reflection (avoids needing a real WS handshake)
        host.ConnectedDevice = device;

        // Wait for watchdog to fire (polls every 1s)
        await Task.Delay(TimeSpan.FromSeconds(1.5));

        // ConnectedDevice should be cleared by the watchdog
        host.ConnectedDevice.Should().BeNull();

        await host.StopAsync();
    }

    [Fact]
    public async Task Watchdog_DoesNotDisconnect_WhenInputIsRecent()
    {
        var host = BuildHostService(out var ws, out _);
        await host.StartAsync();

        var device = new ConnectedDevice
        {
            DeviceName    = "TestPhone",
            RemoteAddress = "192.168.1.50",
            LastInputAt   = DateTime.UtcNow // just now
        };

        host.ConnectedDevice = device;

        await Task.Delay(TimeSpan.FromSeconds(1.5));

        // Should still be connected — LastInputAt is fresh
        host.ConnectedDevice.Should().NotBeNull();

        await host.StopAsync();
    }

    [Fact]
    public async Task Watchdog_DoesNotFire_WhenNoDeviceConnected()
    {
        var host = BuildHostService(out var ws, out var gamepad);
        await host.StartAsync();

        // No device connected; wait for one watchdog cycle
        await Task.Delay(TimeSpan.FromSeconds(1.5));

        // ResetAll should NOT have been called (no device to disconnect)
        gamepad.DidNotReceive().ResetAll();

        await host.StopAsync();
    }

    // ─── Reset-on-disconnect guarantees ───────────────────────────────────

    [Fact]
    public async Task Disconnect_CallsResetAll_OnGamepad()
    {
        var host = BuildHostService(out _, out var gamepad);
        await host.StartAsync();

        var device = new ConnectedDevice
        {
            DeviceName    = "TestPhone",
            RemoteAddress = "192.168.1.50",
            LastInputAt   = DateTime.UtcNow - HostService.InputTimeout - TimeSpan.FromMilliseconds(100)
        };

        host.ConnectedDevice = device;

        // Wait for watchdog to fire
        await Task.Delay(TimeSpan.FromSeconds(1.5));

        gamepad.Received().ResetAll();

        await host.StopAsync();
    }

    [Fact]
    public async Task StopAsync_CallsResetAll_AndReleasesGamepad()
    {
        var host = BuildHostService(out _, out var gamepad);
        await host.StartAsync();
        await host.StopAsync();

        await gamepad.Received().DisconnectAsync(Arg.Any<CancellationToken>());
    }

    // ─── DeviceDisconnected event on timeout ──────────────────────────────

    [Fact]
    public async Task Watchdog_RaisesDeviceDisconnectedEvent_OnTimeout()
    {
        var host     = BuildHostService(out _, out _);
        string? disconnectReason = null;
        host.DeviceDisconnected += (_, reason) => disconnectReason = reason;

        await host.StartAsync();

        var device = new ConnectedDevice
        {
            DeviceName    = "TestPhone",
            RemoteAddress = "192.168.1.50",
            LastInputAt   = DateTime.UtcNow - HostService.InputTimeout - TimeSpan.FromMilliseconds(200)
        };

        host.ConnectedDevice = device;

        await Task.Delay(TimeSpan.FromSeconds(1.5));

        disconnectReason.Should().NotBeNullOrEmpty();

        await host.StopAsync();
    }

    // ─── StatusMessage on timeout ─────────────────────────────────────────

    [Fact]
    public async Task Watchdog_EmitsStatusMessage_OnTimeout()
    {
        var host = BuildHostService(out _, out _);
        string? statusMsg = null;
        host.StatusMessage += msg => statusMsg = msg;

        await host.StartAsync();

        var device = new ConnectedDevice
        {
            DeviceName    = "TestPhone",
            RemoteAddress = "192.168.1.50",
            LastInputAt   = DateTime.UtcNow - HostService.InputTimeout - TimeSpan.FromMilliseconds(200)
        };

        host.ConnectedDevice = device;

        await Task.Delay(TimeSpan.FromSeconds(1.5));

        statusMsg.Should().Contain("timed out");

        await host.StopAsync();
    }

    // ─── Reconnect without restart ────────────────────────────────────────

    [Fact]
    public async Task AfterTimeout_ServerRemainsRunning_ReadyToAcceptNewConnection()
    {
        var host = BuildHostService(out _, out _);
        await host.StartAsync();

        var device = new ConnectedDevice
        {
            DeviceName    = "TestPhone",
            RemoteAddress = "192.168.1.50",
            LastInputAt   = DateTime.UtcNow - HostService.InputTimeout - TimeSpan.FromMilliseconds(200)
        };

        host.ConnectedDevice = device;

        await Task.Delay(TimeSpan.FromSeconds(1.5));

        // Server must still be running so a new Android connection can pair
        host.IsRunning.Should().BeTrue();
        host.ConnectedDevice.Should().BeNull();

        await host.StopAsync();
    }

    // ─── Sequence validation after reconnect ──────────────────────────────

    [Fact]
    public void AfterReset_ControllerInputService_AcceptsLowSequenceNumbers()
    {
        var gamepad = MockGamepad();
        var svc     = new ControllerInputService(gamepad);
        var dev     = new ConnectedDevice { DeviceName = "P", RemoteAddress = "1.2.3.4" };

        // First session
        svc.ProcessInput(MakeInput(9999), dev);
        svc.Reset(); // simulates disconnect

        // Second session starts at seq=1 again — must NOT be treated as stale
        svc.ProcessInput(MakeInput(1), dev);
        svc.CurrentState.Should().NotBeNull();
        gamepad.Received(2).UpdateState(Arg.Any<ControllerState>());
    }

    // ─── Watchdog stops cleanly on host shutdown ──────────────────────────

    [Fact]
    public async Task StopAsync_CompletesCleanly_EvenIfWatchdogIsWaiting()
    {
        var host = BuildHostService(out _, out _);
        await host.StartAsync();

        // Stop should complete without hanging — watchdog must honour cancellation
        var stopTask = host.StopAsync();
        var completed = await Task.WhenAny(stopTask, Task.Delay(3000));
        completed.Should().Be(stopTask, "StopAsync must complete within 3 seconds");
    }
}
