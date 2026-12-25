using Serilog;
using WifiGamepad.Core.Interfaces;
using WifiGamepad.Core.Models;
using WifiGamepad.Core.Protocol;

namespace WifiGamepad.Host.Services;

/// <summary>
/// Central orchestrator: coordinates WebSocket server, UDP beacon, pairing, and gamepad state.
/// </summary>
public sealed class HostService : IAsyncDisposable
{
    private static readonly ILogger Log = Serilog.Log.ForContext<HostService>();

    private readonly IWebSocketServer _wsServer;
    private readonly IUdpBeaconService _udpBeacon;
    private readonly IVirtualGamepad _gamepad;
    private readonly INetworkInfoService _networkInfo;
    private readonly PairingService _pairing;
    private readonly ControllerInputService _inputService;
    private readonly IKnownDeviceStore _knownDevices;

    private CancellationTokenSource? _cts;
    private Task? _watchdogTask;

    /// <summary>Idle threshold before the connection is considered stale and dropped.</summary>
    public static readonly TimeSpan InputTimeout = TimeSpan.FromSeconds(5);

    // ─── Observable state ─────────────────────────────────────────────────────
    public string LocalIpAddress { get; private set; } = string.Empty;
    public bool IsRunning { get; private set; }
    public ConnectedDevice? ConnectedDevice { get; internal set; }
    public ControllerState CurrentState => _inputService.CurrentState;
    public double LatencyMs => _inputService.LatencyMs;
    public double AverageLatencyMs => _inputService.AverageLatencyMs;
    public long TotalInputMessages => _inputService.TotalMessages;
    public long DroppedInputMessages => _inputService.DroppedMessages;

    // Events raised on background threads → subscribers must marshal to UI thread
    public event EventHandler? ServerStarted;
    public event EventHandler? ServerStopped;
    public event EventHandler<ConnectedDevice>? DeviceConnected;
    public event EventHandler<string>? DeviceDisconnected;
    public event EventHandler<ControllerState>? StateUpdated;
    public event Action<string>? StatusMessage;

    /// <summary>Raised whenever the connected device's battery level/charging state changes.</summary>
    public event EventHandler<ConnectedDevice>? BatteryUpdated;

    /// <summary>Raised whenever the known-device list changes (remember/forget/clear).</summary>
    public event EventHandler? KnownDevicesChanged;

    public IReadOnlyList<WifiGamepad.Core.Models.KnownDevice> KnownDevices => _knownDevices.Devices;

    public const int WebSocketPort = 55556;

    public HostService(
        IWebSocketServer wsServer,
        IUdpBeaconService udpBeacon,
        IVirtualGamepad gamepad,
        INetworkInfoService networkInfo,
        PairingService pairing,
        ControllerInputService inputService,
        IKnownDeviceStore knownDevices)
    {
        _wsServer = wsServer;
        _udpBeacon = udpBeacon;
        _gamepad = gamepad;
        _networkInfo = networkInfo;
        _pairing = pairing;
        _inputService = inputService;
        _knownDevices = knownDevices;

        // Wire events
        _wsServer.ClientConnected += OnClientConnected;
        _wsServer.ClientDisconnected += OnClientDisconnected;
        _wsServer.MessageReceived += OnMessageReceived;
        _inputService.StateUpdated += (_, state) => StateUpdated?.Invoke(this, state);
        _gamepad.RumbleReceived += OnRumbleReceived;
    }

    // ─── Rumble (force feedback) relay ────────────────────────────────────────
    //
    // Games can set force-feedback at a high rate (some update every frame).
    // We don't need to forward every single event — only when the motor
    // values actually change — which keeps the socket quiet during steady
    // rumble and avoids flooding the 60Hz input channel.
    private byte _lastLargeMotor;
    private byte _lastSmallMotor;

    private async void OnRumbleReceived(object? sender, (byte LargeMotor, byte SmallMotor) feedback)
    {
        if (ConnectedDevice is null) return;
        if (feedback.LargeMotor == _lastLargeMotor && feedback.SmallMotor == _lastSmallMotor) return;

        _lastLargeMotor = feedback.LargeMotor;
        _lastSmallMotor = feedback.SmallMotor;

        try
        {
            var msg = new RumbleMessage { LargeMotor = feedback.LargeMotor, SmallMotor = feedback.SmallMotor };
            await _wsServer.SendAsync(ProtocolSerializer.Serialize(msg));
        }
        catch (Exception ex)
        {
            Log.Warning("Failed to relay rumble: {Message}", ex.Message);
        }
    }

    public async Task StartAsync(CancellationToken ct = default)
    {
        if (IsRunning) return;

        _cts = CancellationTokenSource.CreateLinkedTokenSource(ct);
        LocalIpAddress = _networkInfo.GetLocalIpAddress();

        // Load device history (safe to call repeatedly)
        await _knownDevices.LoadAsync(_cts.Token);
        KnownDevicesChanged?.Invoke(this, EventArgs.Empty);

        // Start WebSocket server
        await _wsServer.StartAsync(WebSocketPort, _cts.Token);

        // Probe the virtual gamepad driver now (so the dashboard can warn
        // immediately if ViGEmBus isn't installed), but don't leave the
        // virtual Xbox 360 controller registered yet — that would make it
        // appear to Windows/Steam/games as soon as the server starts, before
        // any phone has actually paired. The real connect happens in
        // HandlePairAsync below, once a device is actually controlling it,
        // and it's torn down again on disconnect.
        var gamepadOk = await _gamepad.ConnectAsync(_cts.Token);
        if (!gamepadOk)
        {
            StatusMessage?.Invoke($"⚠ Virtual gamepad using MOCK adapter. Install ViGEmBus for real controller support.");
        }
        else
        {
            await _gamepad.DisconnectAsync(_cts.Token);
        }

        // Start UDP beacon
        await _udpBeacon.StartAsync(LocalIpAddress, WebSocketPort, _cts.Token);

        // Generate pairing PIN
        _pairing.RegeneratePin();

        IsRunning = true;
        _watchdogTask = RunInputWatchdogAsync(_cts.Token);
        Log.Information("Host service started on {IP}:{Port}", LocalIpAddress, WebSocketPort);
        ServerStarted?.Invoke(this, EventArgs.Empty);
    }

    public async Task StopAsync(CancellationToken ct = default)
    {
        if (!IsRunning) return;

        // Notify client
        if (ConnectedDevice is not null)
        {
            var msg = ProtocolSerializer.Serialize(new DisconnectMessage { Reason = "server_shutdown" });
            await _wsServer.SendAsync(msg, ct);
        }

        _cts?.Cancel();
        if (_watchdogTask is not null)
            await _watchdogTask.ConfigureAwait(false);
        _watchdogTask = null;

        await _udpBeacon.StopAsync(ct);
        await _wsServer.StopAsync(ct);
        await _gamepad.DisconnectAsync(ct);

        ConnectedDevice = null;
        IsRunning = false;
        _cts?.Dispose();
        _cts = null;

        Log.Information("Host service stopped");
        ServerStopped?.Invoke(this, EventArgs.Empty);
    }

    public async Task DisconnectClientAsync()
    {
        var device = ConnectedDevice;
        if (device is null) return;

        const string reason = "Connection timed out due to inactivity.";

        // Clear state first to prevent duplicate event notifications
        ConnectedDevice = null;

        _inputService.Reset();
        _lastLargeMotor = 0;
        _lastSmallMotor = 0;

        var msg = ProtocolSerializer.Serialize(
            new DisconnectMessage { Reason = "host_disconnect" });

        await _wsServer.SendAsync(msg);
        await _wsServer.DisconnectClientAsync(reason);

        // Unregister the virtual controller so Windows/Steam see it vanish
        // along with the phone, instead of staying "connected" and idle.
        await _gamepad.DisconnectAsync();

        DeviceDisconnected?.Invoke(this, reason);

        Log.Information("Device {Device} disconnected: {Reason}",
            device.DisplayName, reason);
    }

    // ─── WebSocket event handlers ─────────────────────────────────────────────

    private void OnClientConnected(object? sender, ClientConnectedEventArgs e)
    {
        Log.Information("Client connected from {IP}", e.RemoteAddress);
        // Pairing state is pending — wait for pair message
        _pairing.SetPendingClient(e.RemoteAddress);
    }

    private void OnClientDisconnected(
        object? sender,
        ClientDisconnectedEventArgs e)
    {
        Log.Information(
            "Client disconnected from {IP}: {Reason}",
            e.RemoteAddress,
            e.Reason);

        // If already cleared by DisconnectClientAsync() or
        // HandleClientInitiatedDisconnect(), the disconnect event has
        // already been handled.
        if (ConnectedDevice is null)
            return;

        _inputService.Reset();
        _lastLargeMotor = 0;
        _lastSmallMotor = 0;

        ConnectedDevice = null;

        // Unregister the virtual controller — see DisconnectClientAsync for why.
        _ = _gamepad.DisconnectAsync();

        DeviceDisconnected?.Invoke(this, e.Reason);
    }

    private async void OnMessageReceived(object? sender, MessageReceivedEventArgs e)
    {
        var msgType = ProtocolSerializer.PeekType(e.Message);
        switch (msgType)
        {
            case MessageType.Pair:
                await HandlePairAsync(e.Message);
                break;

            case MessageType.Input:
                HandleInput(e.Message);
                break;

            case MessageType.Ping:
                await HandlePingAsync(e.Message);
                break;

            case MessageType.Battery:
                HandleBattery(e.Message);
                break;

            case MessageType.Disconnect:
                HandleClientInitiatedDisconnect(e.Message);
                break;

            default:
                Log.Warning("Unknown message type: {Type}", msgType);
                break;
        }
    }

    private async Task HandlePairAsync(string json)
    {
        var msg = ProtocolSerializer.Deserialize<PairMessage>(json);
        if (msg is null) return;

        var (success, reason) = _pairing.ValidatePin(msg.Pin);
        var result = new PairResultMessage { Success = success, Message = reason };
        await _wsServer.SendAsync(ProtocolSerializer.Serialize(result));

        if (success)
        {
            // Only register the virtual Xbox 360 controller with the driver
            // now, on an actual pairing — not at server start. Otherwise
            // Windows (and anything watching for controller hotplug, like
            // Steam) sees "Xbox 360 Controller connected" the moment the
            // server starts, before any phone is actually attached to it.
            var gamepadOk = await _gamepad.ConnectAsync();
            if (!gamepadOk)
            {
                StatusMessage?.Invoke("⚠ Virtual gamepad using MOCK adapter. Install ViGEmBus for real controller support.");
            }

            ConnectedDevice = new ConnectedDevice
            {
                DeviceName = msg.DeviceName,
                RemoteAddress = _pairing.PendingClientAddress ?? "unknown"
            };
            Log.Information("Device paired: {Device}", ConnectedDevice.DisplayName);
            DeviceConnected?.Invoke(this, ConnectedDevice);
            _pairing.RegeneratePin(); // Invalidate used PIN

            await _knownDevices.RememberAsync(ConnectedDevice.DeviceName, ConnectedDevice.RemoteAddress);
            KnownDevicesChanged?.Invoke(this, EventArgs.Empty);
        }
        else
        {
            Log.Warning("Pairing failed for {Device}: {Reason}", msg.DeviceName, reason);
        }
    }

    private void HandleInput(string json)
    {
        if (ConnectedDevice is null) return; // Reject unauthenticated input

        var msg = ProtocolSerializer.Deserialize<InputMessage>(json);
        if (msg is null) return;

        // Update last-seen timestamps
        ConnectedDevice.LastInputAt = DateTime.UtcNow;
        _inputService.ProcessInput(msg, ConnectedDevice);
    }

    private async Task HandlePingAsync(string json)
    {
        if (ConnectedDevice is null)
            return;

        var ping = ProtocolSerializer.Deserialize<PingMessage>(json);
        if (ping is null)
            return;

        // Keep the connection alive even when no controller input is sent.
        ConnectedDevice.LastInputAt = DateTime.UtcNow;

        var pong = new PongMessage
        {
            Timestamp = ping.Timestamp
        };

        await _wsServer.SendAsync(
            ProtocolSerializer.Serialize(pong));
    }
    private void HandleBattery(string json)
    {
        if (ConnectedDevice is null) return;

        var msg = ProtocolSerializer.Deserialize<BatteryMessage>(json);
        if (msg is null) return;

        ConnectedDevice.BatteryPercent = msg.Percent;
        ConnectedDevice.BatteryCharging = msg.Charging;
        BatteryUpdated?.Invoke(this, ConnectedDevice);

        if (!msg.Charging && msg.Percent is > 0 and <= 15)
            StatusMessage?.Invoke($"⚠ {ConnectedDevice.DeviceName} battery at {msg.Percent}% — plug in soon.");
    }

    /// <summary>
    /// The Android app sends a "disconnect" message right before it closes its
    /// WebSocket (user tapped Disconnect in-app, or backgrounded/exited the
    /// app). We must clear our state here rather than waiting for the TCP
    /// close to propagate through the receive loop — otherwise ConnectedDevice
    /// and the virtual gamepad stay "occupied" for however long that close
    /// takes (or indefinitely, if it never cleanly completes), and the next
    /// pairing attempt from the same device is silently rejected while the PC
    /// UI still shows "Connected".
    /// </summary>
    private void HandleClientInitiatedDisconnect(string json)
    {
        if (ConnectedDevice is null) return;

        var msg = ProtocolSerializer.Deserialize<DisconnectMessage>(json);
        var reason = msg?.Reason ?? "client_disconnect";
        var device = ConnectedDevice;

        _inputService.Reset();
        _lastLargeMotor = 0;
        _lastSmallMotor = 0;

        ConnectedDevice = null;

        // Unregister the virtual controller — see DisconnectClientAsync for why.
        _ = _gamepad.DisconnectAsync();

        Log.Information("Device {Device} disconnected (client-initiated): {Reason}",
            device.DisplayName, reason);
        DeviceDisconnected?.Invoke(this, reason);
    }

    public async Task ForgetKnownDeviceAsync(string deviceName, string address)
    {
        await _knownDevices.ForgetAsync(deviceName, address);
        KnownDevicesChanged?.Invoke(this, EventArgs.Empty);
    }

    public async Task ClearKnownDevicesAsync()
    {
        await _knownDevices.ClearAsync();
        KnownDevicesChanged?.Invoke(this, EventArgs.Empty);
    }

    public string GetPairingPin() => _pairing.CurrentPin;

    public string GetQrCodeData() =>
        $"wfgp://{LocalIpAddress}:{WebSocketPort}?pin={_pairing.CurrentPin}";

    // ─── Input timeout watchdog ───────────────────────────────────────────────

    /// <summary>
    /// Polls every second while the server is running. If a paired device has not
    /// sent any input for longer than <see cref="InputTimeout"/>, the connection is
    /// considered stale and the client is forcibly disconnected.
    /// </summary>
    private async Task RunInputWatchdogAsync(CancellationToken ct)
    {
        Log.Debug("Input watchdog started");
        try
        {
            while (!ct.IsCancellationRequested)
            {
                await Task.Delay(TimeSpan.FromSeconds(1), ct).ConfigureAwait(false);

                var device = ConnectedDevice;
                if (device is null) continue;

                var idle = DateTime.UtcNow - device.LastInputAt;
                if (idle >= InputTimeout)
                {
                    Log.Warning(
                        "Input timeout: {Device} silent for {Elapsed:F1}s — disconnecting",
                        device.DisplayName, idle.TotalSeconds);

                    StatusMessage?.Invoke($"⚠ Connection timed out ({device.DeviceName} silent for {idle.TotalSeconds:F0}s)");
                    await DisconnectClientAsync().ConfigureAwait(false);
                }
            }
        }
        catch (OperationCanceledException)
        {
            // Normal shutdown
        }
        finally
        {
            Log.Debug("Input watchdog stopped");
        }
    }

    public async ValueTask DisposeAsync()
    {
        await StopAsync();
        await _wsServer.DisposeAsync();
        await _udpBeacon.DisposeAsync();
        _gamepad.Dispose();
    }
}
