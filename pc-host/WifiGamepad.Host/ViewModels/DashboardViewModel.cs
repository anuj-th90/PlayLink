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

    // ─── Virtual gamepad ──────────────────────────────────────────────────────
    [ObservableProperty] private string _gamepadAdapterName = "—";
    [ObservableProperty] private bool _isGamepadConnected;

    // ─── Status bar ───────────────────────────────────────────────────────────
    [ObservableProperty] private string _statusMessage = "Ready. Click Start Server to begin.";

    // ─── Known devices ───────────────────────────────────────────────────────
    public ObservableCollection<KnownDevice> KnownDevices { get; } = [];
    public bool HasKnownDevices => KnownDevices.Count > 0;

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

        RefreshKnownDevices();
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
        IsGamepadConnected = _gamepad.IsConnected;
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
        DisconnectDeviceCommand.NotifyCanExecuteChanged();
    }

    private void OnDeviceDisconnected(string reason)
    {
        IsDeviceConnected = false;
        DeviceName = "No device connected";
        DeviceAddress = string.Empty;
        ConnectionStatusColor = "#FF666666";
        ConnectedSince = string.Empty;
        StatusMessage = $"Device disconnected: {reason}";
        DisconnectDeviceCommand.NotifyCanExecuteChanged();
    }
}
