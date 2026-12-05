using System.Net;
using System.Net.WebSockets;
using System.Text;
using Microsoft.AspNetCore.Builder;
using Microsoft.AspNetCore.Hosting;
using Microsoft.AspNetCore.Http;
using Microsoft.Extensions.Logging;
using Serilog;
using WifiGamepad.Core.Interfaces;

namespace WifiGamepad.Networking;

/// <summary>
/// Embedded ASP.NET Core WebSocket server.
/// Accepts exactly one client at a time (the paired Android device).
/// Only accepts connections from RFC-1918 private IP ranges.
/// </summary>
public sealed class WebSocketServer : IWebSocketServer
{
    private static readonly Serilog.ILogger Log = Serilog.Log.ForContext<WebSocketServer>();

    private WebApplication? _app;
    private WebSocket? _activeSocket;
    private string _clientAddress = string.Empty;
    private readonly SemaphoreSlim _sendLock = new(1, 1);
    private CancellationTokenSource? _serverCts;

    public bool IsRunning { get; private set; }
    public int Port { get; private set; }

    public event EventHandler<ClientConnectedEventArgs>? ClientConnected;
    public event EventHandler<ClientDisconnectedEventArgs>? ClientDisconnected;
    public event EventHandler<MessageReceivedEventArgs>? MessageReceived;

    public async Task StartAsync(int port, CancellationToken ct = default)
    {
        if (IsRunning) return;

        Port = port;
        _serverCts = CancellationTokenSource.CreateLinkedTokenSource(ct);

        var builder = WebApplication.CreateBuilder();
        builder.WebHost.UseKestrel(options =>
        {
            options.Listen(IPAddress.Any, port);
        });
        // Suppress ASP.NET Core console logging - we use Serilog
        builder.Logging.ClearProviders();

        _app = builder.Build();
        _app.UseWebSockets(new WebSocketOptions { KeepAliveInterval = TimeSpan.FromSeconds(15) });

        _app.Map("/ws", HandleWebSocket);

        await _app.StartAsync(_serverCts.Token);
        IsRunning = true;
        Log.Information("WebSocket server started on port {Port}", port);
    }

    private async Task HandleWebSocket(HttpContext context)
    {
        if (!context.WebSockets.IsWebSocketRequest)
        {
            context.Response.StatusCode = StatusCodes.Status400BadRequest;
            return;
        }

        // Security: only allow private-network connections
        var remoteIp = context.Connection.RemoteIpAddress;
        if (remoteIp is null || !IsPrivateIp(remoteIp))
        {
            Log.Warning("Rejected connection from non-private IP: {IP}", remoteIp);
            context.Response.StatusCode = StatusCodes.Status403Forbidden;
            return;
        }

        // Only one client at a time
        if (_activeSocket is not null)
        {
            Log.Warning("Rejected second connection from {IP} – already paired", remoteIp);
            context.Response.StatusCode = StatusCodes.Status409Conflict;
            return;
        }

        var ws = await context.WebSockets.AcceptWebSocketAsync();
        _activeSocket = ws;
        _clientAddress = remoteIp.ToString();

        Log.Information("Client connected from {IP}", _clientAddress);
        ClientConnected?.Invoke(this, new ClientConnectedEventArgs(_clientAddress));

        await ReceiveLoopAsync(ws, _serverCts!.Token);

        var reason = ws.CloseStatus?.ToString() ?? "unknown";
        _activeSocket = null;
        Log.Information("Client disconnected: {Reason}", reason);
        ClientDisconnected?.Invoke(this, new ClientDisconnectedEventArgs(_clientAddress, reason));
        _clientAddress = string.Empty;
    }

    private async Task ReceiveLoopAsync(WebSocket ws, CancellationToken ct)
    {
        var buffer = new byte[8192];
        try
        {
            while (ws.State == WebSocketState.Open && !ct.IsCancellationRequested)
            {
                using var ms = new MemoryStream();
                WebSocketReceiveResult result;
                do
                {
                    result = await ws.ReceiveAsync(buffer, ct);
                    if (result.MessageType == WebSocketMessageType.Close) return;
                    ms.Write(buffer, 0, result.Count);
                } while (!result.EndOfMessage);

                var text = Encoding.UTF8.GetString(ms.ToArray());
                MessageReceived?.Invoke(this, new MessageReceivedEventArgs(text));
            }
        }
        catch (OperationCanceledException) { /* expected on shutdown */ }
        catch (WebSocketException ex)
        {
            Log.Warning("WebSocket error: {Message}", ex.Message);
        }
    }

    public async Task SendAsync(string message, CancellationToken ct = default)
    {
        var ws = _activeSocket;
        if (ws is null || ws.State != WebSocketState.Open) return;

        await _sendLock.WaitAsync(ct);
        try
        {
            var bytes = Encoding.UTF8.GetBytes(message);
            await ws.SendAsync(bytes, WebSocketMessageType.Text, true, ct);
        }
        catch (Exception ex)
        {
            Log.Warning("Send failed: {Message}", ex.Message);
        }
        finally
        {
            _sendLock.Release();
        }
    }

    public async Task DisconnectClientAsync(string reason, CancellationToken ct = default)
    {
        var ws = _activeSocket;
        if (ws is null) return;
        try
        {
            await ws.CloseAsync(WebSocketCloseStatus.NormalClosure, reason, ct);
        }
        catch { /* ignore */ }
    }

    public async Task StopAsync(CancellationToken ct = default)
    {
        if (!IsRunning) return;
        IsRunning = false;
        _serverCts?.Cancel();
        if (_app is not null) await _app.StopAsync(ct);
        Log.Information("WebSocket server stopped");
    }

    private static bool IsPrivateIp(IPAddress ip)
    {
        // Allow loopback
        if (IPAddress.IsLoopback(ip)) return true;
        // Map IPv4-in-IPv6 to IPv4
        if (ip.IsIPv4MappedToIPv6) ip = ip.MapToIPv4();
        if (ip.AddressFamily != System.Net.Sockets.AddressFamily.InterNetwork) return false;

        var bytes = ip.GetAddressBytes();
        return bytes[0] == 10
            || (bytes[0] == 172 && bytes[1] >= 16 && bytes[1] <= 31)
            || (bytes[0] == 192 && bytes[1] == 168);
    }

    public async ValueTask DisposeAsync()
    {
        await StopAsync();
        _sendLock.Dispose();
        _serverCts?.Dispose();
    }
}
