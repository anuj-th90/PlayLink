using System.Net;
using System.Net.NetworkInformation;
using System.Net.Sockets;
using WifiGamepad.Core.Interfaces;

namespace WifiGamepad.Networking;

/// <summary>
/// Detects the best local IPv4 address (prefers Wi-Fi adapters).
/// </summary>
public sealed class NetworkInfoService : INetworkInfoService
{
    public string GetLocalIpAddress()
    {
        // Try to find a Wi-Fi or Ethernet interface that is Up and has an IPv4 unicast address
        var candidates = new List<(string ip, NetworkInterfaceType type)>();

        foreach (var ni in NetworkInterface.GetAllNetworkInterfaces())
        {
            if (ni.OperationalStatus != OperationalStatus.Up) continue;
            if (ni.NetworkInterfaceType is NetworkInterfaceType.Loopback
                or NetworkInterfaceType.Tunnel) continue;

            foreach (var ua in ni.GetIPProperties().UnicastAddresses)
            {
                if (ua.Address.AddressFamily != AddressFamily.InterNetwork) continue;
                candidates.Add((ua.Address.ToString(), ni.NetworkInterfaceType));
            }
        }

        // Prefer Wi-Fi, then Ethernet, then anything else
        var wifi = candidates.FirstOrDefault(c => c.type == NetworkInterfaceType.Wireless80211);
        if (wifi.ip is not null) return wifi.ip;

        var ethernet = candidates.FirstOrDefault(c => c.type == NetworkInterfaceType.Ethernet);
        if (ethernet.ip is not null) return ethernet.ip;

        return candidates.FirstOrDefault().ip ?? "127.0.0.1";
    }

    public string GetHostName() => Dns.GetHostName();
}
