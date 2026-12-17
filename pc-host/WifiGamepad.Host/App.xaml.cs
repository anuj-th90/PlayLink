using System.IO;
using System.Windows;
using Microsoft.Extensions.DependencyInjection;
using Serilog;
using WifiGamepad.Core.Interfaces;
using WifiGamepad.Gamepad;
using WifiGamepad.Host.Services;
using WifiGamepad.Host.ViewModels;
using WifiGamepad.Host.Views;
using WifiGamepad.Networking;

namespace WifiGamepad.Host;

public partial class App : Application
{
    public static IServiceProvider Services { get; private set; } = null!;

    protected override void OnStartup(StartupEventArgs e)
    {
        base.OnStartup(e);
        ConfigureLogging();
        Services = ConfigureServices();
        Log.Information("WiFi Gamepad Host starting");
    }

    private static void ConfigureLogging()
    {
        Log.Logger = new LoggerConfiguration()
            .MinimumLevel.Debug()
            .WriteTo.Debug()
            .WriteTo.File(
                Path.Combine(AppDomain.CurrentDomain.BaseDirectory, "logs", "wifigamepad-.log"),
                rollingInterval: RollingInterval.Day,
                retainedFileCountLimit: 7)
            .CreateLogger();
    }

    private static IServiceProvider ConfigureServices()
    {
        var services = new ServiceCollection();

        // Core services
        services.AddSingleton<INetworkInfoService, NetworkInfoService>();
        services.AddSingleton<IWebSocketServer, WebSocketServer>();
        services.AddSingleton<IUdpBeaconService, UdpBeaconService>();
        services.AddSingleton<IVirtualGamepad>(_ => GamepadFactory.Create());
        services.AddSingleton<IKnownDeviceStore, KnownDeviceStore>();

        // Application services
        services.AddSingleton<HostService>();
        services.AddSingleton<PairingService>();
        services.AddSingleton<ControllerInputService>();

        // ViewModels
        services.AddSingleton<MainViewModel>();
        services.AddSingleton<DashboardViewModel>();
        services.AddSingleton<ControllerTestViewModel>();
        services.AddSingleton<SettingsViewModel>();

        // Windows
        services.AddTransient<MainWindow>();

        return services.BuildServiceProvider();
    }

    protected override async void OnExit(ExitEventArgs e)
    {
        Log.Information("WiFi Gamepad Host shutting down");
        // Graceful shutdown
        var host = Services.GetService<HostService>();
        if (host is not null) await host.StopAsync();
        await Log.CloseAndFlushAsync();
        base.OnExit(e);
    }
}
