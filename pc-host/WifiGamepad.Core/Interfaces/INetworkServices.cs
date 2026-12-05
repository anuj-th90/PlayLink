using WifiGamepad.Core.Models;

namespace WifiGamepad.Core.Interfaces;

// ─── WebSocket Server ─────────────────────────────────────────────────────────

public interface IWebSocketServer : IAsyncDisposable
{
    bool IsRunning { get; }
    int Port { get; }

    event EventHandler<ClientConnectedEventArgs>? ClientConnected;
    event EventHandler<ClientDisconnectedEventArgs>? ClientDisconnected;
    event EventHandler<MessageReceivedEventArgs>? MessageReceived;

    Task StartAsync(int port, CancellationToken ct = default);
    Task StopAsync(CancellationToken ct = default);
    Task SendAsync(string message, CancellationToken ct = default);
    Task DisconnectClientAsync(string reason, CancellationToken ct = default);
}

public sealed class ClientConnectedEventArgs(string remoteAddress) : EventArgs
{
    public string RemoteAddress { get; } = remoteAddress;
}

public sealed class ClientDisconnectedEventArgs(string remoteAddress, string reason) : EventArgs
{
    public string RemoteAddress { get; } = remoteAddress;
    public string Reason { get; } = reason;
}

public sealed class MessageReceivedEventArgs(string message) : EventArgs
{
    public string Message { get; } = message;
}

// ─── UDP Beacon ───────────────────────────────────────────────────────────────

public interface IUdpBeaconService : IAsyncDisposable
{
    bool IsBroadcasting { get; }
    Task StartAsync(string ipAddress, int wsPort, CancellationToken ct = default);
    Task StopAsync(CancellationToken ct = default);
}

// ─── Network Info ─────────────────────────────────────────────────────────────

public interface INetworkInfoService
{
    string GetLocalIpAddress();
    string GetHostName();
}
