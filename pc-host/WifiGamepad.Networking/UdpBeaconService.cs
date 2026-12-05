using System.Net;
using System.Net.Sockets;
using System.Text;
using Serilog;
using WifiGamepad.Core.Interfaces;
using WifiGamepad.Core.Protocol;

namespace WifiGamepad.Networking;

/// <summary>
/// Broadcasts a JSON discovery beacon on the LAN every 2 seconds via UDP.
/// Android devices listen on the same port to discover this host.
/// </summary>
public sealed class UdpBeaconService : IUdpBeaconService
{
    public const int DiscoveryPort = 55557;

    private static readonly Serilog.ILogger Log = Serilog.Log.ForContext<UdpBeaconService>();
    private CancellationTokenSource? _cts;
    private Task? _broadcastTask;

    public bool IsBroadcasting { get; private set; }

    public async Task StartAsync(string ipAddress, int wsPort, CancellationToken ct = default)
    {
        if (IsBroadcasting) return;

        _cts = CancellationTokenSource.CreateLinkedTokenSource(ct);
        var hostName = Dns.GetHostName();

        var beacon = new DiscoveryBeacon
        {
            Name = hostName,
            Ip = ipAddress,
            Port = wsPort
        };
        var beaconJson = ProtocolSerializer.Serialize(beacon);
        var beaconBytes = Encoding.UTF8.GetBytes(beaconJson);

        IsBroadcasting = true;
        _broadcastTask = BroadcastLoopAsync(beaconBytes, _cts.Token);

        Log.Information("UDP beacon started on port {Port}, broadcasting as {Host}", DiscoveryPort, hostName);
        await Task.CompletedTask;
    }

    private static async Task BroadcastLoopAsync(byte[] payload, CancellationToken ct)
    {
        using var udp = new UdpClient();
        udp.EnableBroadcast = true;
        var endpoint = new IPEndPoint(IPAddress.Broadcast, DiscoveryPort);

        while (!ct.IsCancellationRequested)
        {
            try
            {
                await udp.SendAsync(payload, payload.Length, endpoint);
                await Task.Delay(2000, ct);
            }
            catch (OperationCanceledException) { break; }
            catch (Exception ex)
            {
                Log.Warning("UDP beacon error: {Message}", ex.Message);
                await Task.Delay(5000, ct).ConfigureAwait(false);
            }
        }
    }

    public async Task StopAsync(CancellationToken ct = default)
    {
        if (!IsBroadcasting) return;
        IsBroadcasting = false;
        _cts?.Cancel();
        if (_broadcastTask is not null)
        {
            try { await _broadcastTask.WaitAsync(TimeSpan.FromSeconds(3), ct); }
            catch { /* ignore */ }
        }
        Log.Information("UDP beacon stopped");
    }

    public async ValueTask DisposeAsync()
    {
        await StopAsync();
        _cts?.Dispose();
    }
}
