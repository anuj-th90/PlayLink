using System.Collections.ObjectModel;
using CommunityToolkit.Mvvm.ComponentModel;
using CommunityToolkit.Mvvm.Input;
using System.Windows.Media.Imaging;
using WifiGamepad.Core.Interfaces;
using WifiGamepad.Core.Models;
using WifiGamepad.Host.Services;

namespace WifiGamepad.Host.ViewModels;

public sealed partial class DashboardViewModel : ViewModelBase
{
    private readonly HostService _host;
    private readonly IVirtualGamepad _gamepad;

    // ─── Server state ─────────────────────────────────────────────────────────
    [ObservableProperty] private bool _isRunning;
    [ObservableProperty] private string _localIp = "—";
    [ObservableProperty] private int _port = HostService.WebSocketPort;
    [ObservableProperty] private string _serverStatusText = "Stopped";
    [ObservableProperty] private string _serverStatusColor = "#FF666666";

    // ─── Pairing ──────────────────────────────────────────────────────────────
    [ObservableProperty] private string _pairingPin = "----";
    [ObservableProperty] private BitmapImage? _qrCodeImage;

    // ─── Connection ───────────────────────────────────────────────────────────
    [ObservableProperty] private bool _isDeviceConnected;
    [ObservableProperty] private string _deviceName = "No device connected";
    [ObservableProperty] private string _deviceAddress = string.Empty;
    [ObservableProperty] private string _connectionStatusColor = "#FF666666";
    [ObservableProperty] private string _connectedSince = string.Empty;
    [ObservableProperty] private string _batteryText = string.Empty;
    [ObservableProperty] private string _batteryColor = "#FF8A8A93";
    [ObservableProperty] private bool _showBattery;
    [ObservableProperty] private string _latencyText = string.Empty;
    [ObservableProperty] private string _latencyColor = "#FF8A8A93";
    [ObservableProperty] private bool _showLatency;

    // ─── Virtual gamepad ──────────────────────────────────────────────────────
    [ObservableProperty] private string _gamepadAdapterName = "—";
    [ObservableProperty] private bool _isGamepadConnected;

    // ─── Status bar ───────────────────────────────────────────────────────────
    [ObservableProperty] private string _statusMessage = "Ready. Click Start Server to begin.";

    // ─── Known devices ───────────────────────────────────────────────────────
    public ObservableCollection<KnownDevice> KnownDevices { get; } = [];
    public bool HasKnownDevices => KnownDevices.Count > 0;

    // Updating LatencyText on every input message (up to 60Hz) would churn
    // the binding for no visual benefit — refresh it at most this often.
    private static readonly TimeSpan LatencyRefreshInterval = TimeSpan.FromSeconds(1);
    private DateTime _lastLatencyRefresh = DateTime.MinValue;

    public DashboardViewModel(HostService host, IVirtualGamepad gamepad)
    {
        _host = host;
        _gamepad = gamepad;

        _host.ServerStarted += (_, _) => OnUi(OnServerStarted);
        _host.ServerStopped += (_, _) => OnUi(OnServerStopped);
        _host.DeviceConnected += (_, device) => OnUi(() => OnDeviceConnected(device));
        _host.DeviceDisconnected += (_, reason) => OnUi(() => OnDeviceDisconnected(reason));
        _host.StatusMessage += msg => OnUi(() => StatusMessage = msg);
        _host.KnownDevicesChanged += (_, _) => OnUi(RefreshKnownDevices);
        _host.BatteryUpdated += (_, device) => OnUi(() => OnBatteryUpdated(device));
        _host.StateUpdated += (_, _) => OnUi(RefreshLatencyIfDue);

        RefreshKnownDevices();
    }

    private void RefreshLatencyIfDue()
    {
        if (!IsDeviceConnected) return;
        var now = DateTime.UtcNow;
        if (now - _lastLatencyRefresh < LatencyRefreshInterval) return;
        _lastLatencyRefresh = now;

        var avg = _host.AverageLatencyMs;
        if (avg <= 0)
        {
            ShowLatency = false;
            return;
        }

        ShowLatency = true;
        LatencyText = $"{avg:F0} ms";
        LatencyColor = avg switch
        {
            <= 50  => "#FF00D084",
            <= 120 => "#FFF5A623",
            _      => "#FFE5484D"
        };
    }

    private void RefreshKnownDevices()
    {
        KnownDevices.Clear();
        foreach (var d in _host.KnownDevices)
            KnownDevices.Add(d);
        OnPropertyChanged(nameof(HasKnownDevices));
        ClearKnownDevicesCommand.NotifyCanExecuteChanged();
    }

    [RelayCommand]
    private async Task ForgetKnownDeviceAsync(KnownDevice device)
    {
        if (device is null) return;
        await _host.ForgetKnownDeviceAsync(device.DeviceName, device.LastAddress);
    }

    [RelayCommand(CanExecute = nameof(HasKnownDevices))]
    private async Task ClearKnownDevicesAsync()
    {
        await _host.ClearKnownDevicesAsync();
    }

    [RelayCommand(CanExecute = nameof(CanStartServer))]
    private async Task StartServerAsync()
    {
        StatusMessage = "Starting server…";
        await _host.StartAsync();
    }

    private bool CanStartServer() => !IsRunning;

    [RelayCommand(CanExecute = nameof(CanStopServer))]
    private async Task StopServerAsync()
    {
        StatusMessage = "Stopping server…";
        await _host.StopAsync();
    }

    private bool CanStopServer() => IsRunning;

    [RelayCommand(CanExecute = nameof(CanDisconnect))]
    private async Task DisconnectDeviceAsync()
    {
        await _host.DisconnectClientAsync();
    }

    private bool CanDisconnect() => IsDeviceConnected;

    // ─── Event handlers (always on UI thread) ────────────────────────────────

    private void OnServerStarted()
    {
        IsRunning = true;
        LocalIp = _host.LocalIpAddress;
        Port = HostService.WebSocketPort;
        ServerStatusText = "Running";
        ServerStatusColor = "#FF00D084";
        PairingPin = _host.GetPairingPin();
        GamepadAdapterName = _gamepad.AdapterName;
        // The virtual controller is no longer registered at server start —
        // it's only created once a device actually pairs (see HostService),
        // so Windows/Steam don't see "Xbox 360 Controller connected" before
        // a phone is attached. IsGamepadConnected therefore starts false and
        // flips true in OnDeviceConnected/OnDeviceDisconnected below.
        IsGamepadConnected = false;
        StatusMessage = $"Server running on {LocalIp}:{Port}";

        try
        {
            QrCodeImage = QrCodeService.GenerateQrCode(_host.GetQrCodeData());
        }
        catch (Exception ex)
        {
            StatusMessage = $"QR generation failed: {ex.Message}";
        }

        StartServerCommand.NotifyCanExecuteChanged();
        StopServerCommand.NotifyCanExecuteChanged();
    }

    private void OnServerStopped()
    {
        IsRunning = false;
        IsDeviceConnected = false;
        IsGamepadConnected = false;
        ServerStatusText = "Stopped";
        ServerStatusColor = "#FF666666";
        ConnectionStatusColor = "#FF666666";
        DeviceName = "No device connected";
        StatusMessage = "Server stopped.";
        QrCodeImage = null;

        StartServerCommand.NotifyCanExecuteChanged();
        StopServerCommand.NotifyCanExecuteChanged();
        DisconnectDeviceCommand.NotifyCanExecuteChanged();
    }

    private void OnDeviceConnected(ConnectedDevice device)
    {
        IsDeviceConnected = true;
        DeviceName = device.DeviceName;
        DeviceAddress = device.RemoteAddress;
        ConnectionStatusColor = "#FF00D084";
        ConnectedSince = device.ConnectedAt.ToLocalTime().ToString("HH:mm:ss");
        StatusMessage = $"Connected: {device.DisplayName}";
        // The virtual controller is registered as part of the same pairing
        // flow that raised this event (see HostService.HandlePairAsync).
        IsGamepadConnected = _gamepad.IsConnected;
        DisconnectDeviceCommand.NotifyCanExecuteChanged();
    }

    private void OnDeviceDisconnected(string reason)
    {
        IsDeviceConnected = false;
        DeviceName = "No device connected";
        DeviceAddress = string.Empty;
        ConnectionStatusColor = "#FF666666";
        ConnectedSince = string.Empty;
        ShowBattery = false;
        BatteryText = string.Empty;
        ShowLatency = false;
        LatencyText = string.Empty;
        _lastLatencyRefresh = DateTime.MinValue;
        // Set directly rather than reading _gamepad.IsConnected — its
        // DisconnectAsync() is fired without awaiting alongside this event
        // (HostService), so it may not have completed by the time this
        // handler runs on the UI thread.
        IsGamepadConnected = false;
        StatusMessage = $"Device disconnected: {reason}";
        DisconnectDeviceCommand.NotifyCanExecuteChanged();
    }

    private void OnBatteryUpdated(ConnectedDevice device)
    {
        if (!IsDeviceConnected || device.BatteryPercent is not int pct) return;

        ShowBattery = true;
        var chargingSuffix = device.BatteryCharging ? " ⚡" : "";
        BatteryText = $"{pct}%{chargingSuffix}";
        BatteryColor = pct switch
        {
            <= 15 when !device.BatteryCharging => "#FFE5484D",
            <= 30 when !device.BatteryCharging => "#FFF5A623",
            _ => "#FF8A8A93"
        };
    }
}
