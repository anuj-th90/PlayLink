using FluentAssertions;
using System.Net;
using WifiGamepad.Networking;
using Xunit;

namespace WifiGamepad.Tests;

public class NetworkInfoServiceTests
{
    [Fact]
    public void GetLocalIpAddress_ReturnsValidIpv4()
    {
        var svc = new NetworkInfoService();
        var ip  = svc.GetLocalIpAddress();

        IPAddress.TryParse(ip, out var parsed).Should().BeTrue();
        parsed!.AddressFamily.Should().Be(System.Net.Sockets.AddressFamily.InterNetwork);
    }

    [Fact]
    public void GetLocalIpAddress_NeverReturnsEmpty()
    {
        new NetworkInfoService().GetLocalIpAddress().Should().NotBeNullOrWhiteSpace();
    }

    [Fact]
    public void GetHostName_ReturnsNonEmpty()
    {
        new NetworkInfoService().GetHostName().Should().NotBeNullOrWhiteSpace();
    }
}
