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

    private CancellationTokenSource? _cts;

    // ─── Observable state ─────────────────────────────────────────────────────
    public string LocalIpAddress { get; private set; } = string.Empty;
    public bool IsRunning { get; private set; }
    public ConnectedDevice? ConnectedDevice { get; private set; }
    public ControllerState CurrentState => _inputService.CurrentState;

    // Events raised on background threads → subscribers must marshal to UI thread
    public event EventHandler? ServerStarted;
    public event EventHandler? ServerStopped;
    public event EventHandler<ConnectedDevice>? DeviceConnected;
    public event EventHandler<string>? DeviceDisconnected;
    public event EventHandler<ControllerState>? StateUpdated;
    public event Action<string>? StatusMessage;

    public const int WebSocketPort = 55556;

    public HostService(
        IWebSocketServer wsServer,
        IUdpBeaconService udpBeacon,
        IVirtualGamepad gamepad,
        INetworkInfoService networkInfo,
        PairingService pairing,
        ControllerInputService inputService)
    {
        _wsServer = wsServer;
        _udpBeacon = udpBeacon;
        _gamepad = gamepad;
        _networkInfo = networkInfo;
        _pairing = pairing;
        _inputService = inputService;

        // Wire events
        _wsServer.ClientConnected += OnClientConnected;
        _wsServer.ClientDisconnected += OnClientDisconnected;
        _wsServer.MessageReceived += OnMessageReceived;
        _inputService.StateUpdated += (_, state) => StateUpdated?.Invoke(this, state);
    }

    public async Task StartAsync(CancellationToken ct = default)
    {
        if (IsRunning) return;

        _cts = CancellationTokenSource.CreateLinkedTokenSource(ct);
        LocalIpAddress = _networkInfo.GetLocalIpAddress();

        // Start WebSocket server
        await _wsServer.StartAsync(WebSocketPort, _cts.Token);

        // Connect virtual gamepad
        var gamepadOk = await _gamepad.ConnectAsync(_cts.Token);
        if (!gamepadOk)
        {
            StatusMessage?.Invoke($"⚠ Virtual gamepad using MOCK adapter. Install ViGEmBus for real controller support.");
        }

        // Start UDP beacon
        await _udpBeacon.StartAsync(LocalIpAddress, WebSocketPort, _cts.Token);

        // Generate pairing PIN
        _pairing.RegeneratePin();

        IsRunning = true;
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

        await _udpBeacon.StopAsync(ct);
        await _wsServer.StopAsync(ct);
        await _gamepad.DisconnectAsync(ct);

        ConnectedDevice = null;
        IsRunning = false;
        _cts?.Cancel();
        _cts?.Dispose();
        _cts = null;

        Log.Information("Host service stopped");
        ServerStopped?.Invoke(this, EventArgs.Empty);
    }

    public async Task DisconnectClientAsync()
    {
        if (ConnectedDevice is null) return;
        var msg = ProtocolSerializer.Serialize(new DisconnectMessage { Reason = "host_disconnect" });
        await _wsServer.SendAsync(msg);
        await _wsServer.DisconnectClientAsync("Host disconnected");
        _gamepad.ResetAll();
        ConnectedDevice = null;
    }

    // ─── WebSocket event handlers ─────────────────────────────────────────────

    private void OnClientConnected(object? sender, ClientConnectedEventArgs e)
    {
        Log.Information("Client connected from {IP}", e.RemoteAddress);
        // Pairing state is pending — wait for pair message
        _pairing.SetPendingClient(e.RemoteAddress);
    }

    private void OnClientDisconnected(object? sender, ClientDisconnectedEventArgs e)
    {
        Log.Information("Client disconnected from {IP}: {Reason}", e.RemoteAddress, e.Reason);
        _gamepad.ResetAll(); // CRITICAL: never leave buttons pressed
        _inputService.Reset();
        ConnectedDevice = null;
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
            ConnectedDevice = new ConnectedDevice
            {
                DeviceName = msg.DeviceName,
                RemoteAddress = _pairing.PendingClientAddress ?? "unknown"
            };
            Log.Information("Device paired: {Device}", ConnectedDevice.DisplayName);
            DeviceConnected?.Invoke(this, ConnectedDevice);
            _pairing.RegeneratePin(); // Invalidate used PIN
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
        var ping = ProtocolSerializer.Deserialize<PingMessage>(json);
        if (ping is null) return;

        var pong = new PongMessage { Timestamp = ping.Timestamp };
        await _wsServer.SendAsync(ProtocolSerializer.Serialize(pong));
    }

    public string GetPairingPin() => _pairing.CurrentPin;

    public string GetQrCodeData() =>
        $"wfgp://{LocalIpAddress}:{WebSocketPort}?pin={_pairing.CurrentPin}";

    public async ValueTask DisposeAsync()
    {
        await StopAsync();
        await _wsServer.DisposeAsync();
        await _udpBeacon.DisposeAsync();
        _gamepad.Dispose();
    }
}
