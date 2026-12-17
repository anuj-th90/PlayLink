using System.IO;
using System.Text.Json;
using Serilog;
using WifiGamepad.Core.Interfaces;
using WifiGamepad.Core.Models;

namespace WifiGamepad.Host.Services;

/// <summary>
/// File-backed implementation of <see cref="IKnownDeviceStore"/>. Stores a small
/// JSON file under %AppData%\PlayLink so the host remembers previously connected
/// Android devices across restarts. No PIN or secret is ever stored.
/// </summary>
public sealed class KnownDeviceStore : IKnownDeviceStore
{
    private static readonly ILogger Log = Serilog.Log.ForContext<KnownDeviceStore>();
    private const int MaxDevices = 10;

    private readonly string _filePath;
    private readonly SemaphoreSlim _lock = new(1, 1);
    private List<KnownDevice> _devices = [];

    public IReadOnlyList<KnownDevice> Devices => _devices;

    public KnownDeviceStore()
    {
        var dir = Path.Combine(
            Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData),
            "PlayLink");
        Directory.CreateDirectory(dir);
        _filePath = Path.Combine(dir, "known-devices.json");
    }

    public async Task LoadAsync(CancellationToken ct = default)
    {
        await _lock.WaitAsync(ct);
        try
        {
            if (!File.Exists(_filePath))
            {
                _devices = [];
                return;
            }

            var json = await File.ReadAllTextAsync(_filePath, ct);
            _devices = JsonSerializer.Deserialize<List<KnownDevice>>(json) ?? [];
            Log.Information("Loaded {Count} known device(s)", _devices.Count);
        }
        catch (Exception ex)
        {
            Log.Warning("Failed to load known devices: {Message}", ex.Message);
            _devices = [];
        }
        finally
        {
            _lock.Release();
        }
    }

    public async Task RememberAsync(string deviceName, string address, CancellationToken ct = default)
    {
        await _lock.WaitAsync(ct);
        try
        {
            var existing = _devices.FirstOrDefault(d =>
                d.DeviceName.Equals(deviceName, StringComparison.OrdinalIgnoreCase));

            var now = DateTime.UtcNow;
            if (existing is not null)
            {
                existing.LastAddress = address;
                existing.LastConnectedAt = now;
                existing.ConnectionCount++;
                _devices.Remove(existing);
                _devices.Insert(0, existing);
            }
            else
            {
                _devices.Insert(0, new KnownDevice
                {
                    DeviceName = deviceName,
                    LastAddress = address,
                    FirstConnectedAt = now,
                    LastConnectedAt = now,
                    ConnectionCount = 1
                });
            }

            if (_devices.Count > MaxDevices)
                _devices = _devices.Take(MaxDevices).ToList();

            await PersistAsync(ct);
        }
        finally
        {
            _lock.Release();
        }
    }

    public async Task ForgetAsync(string deviceName, string address, CancellationToken ct = default)
    {
        await _lock.WaitAsync(ct);
        try
        {
            _devices.RemoveAll(d =>
                d.DeviceName.Equals(deviceName, StringComparison.OrdinalIgnoreCase) &&
                d.LastAddress == address);
            await PersistAsync(ct);
        }
        finally
        {
            _lock.Release();
        }
    }

    public async Task ClearAsync(CancellationToken ct = default)
    {
        await _lock.WaitAsync(ct);
        try
        {
            _devices.Clear();
            await PersistAsync(ct);
        }
        finally
        {
            _lock.Release();
        }
    }

    /// <summary>Caller must hold <see cref="_lock"/>.</summary>
    private async Task PersistAsync(CancellationToken ct)
    {
        try
        {
            var json = JsonSerializer.Serialize(_devices, new JsonSerializerOptions { WriteIndented = true });
            await File.WriteAllTextAsync(_filePath, json, ct);
        }
        catch (Exception ex)
        {
            Log.Warning("Failed to persist known devices: {Message}", ex.Message);
        }
    }
}
