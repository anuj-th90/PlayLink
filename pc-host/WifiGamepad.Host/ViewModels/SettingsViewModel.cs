using CommunityToolkit.Mvvm.ComponentModel;
using WifiGamepad.Host.Services;

namespace WifiGamepad.Host.ViewModels;

public sealed partial class SettingsViewModel : ViewModelBase
{
    private readonly HostService _host;

    [ObservableProperty] private string _gamepadAdapter = "—";
    // [ObservableProperty] private bool _vigEmInstalled;
    // [ObservableProperty] private string _vigEmInstallNote = string.Empty;

    private bool _viGEmInstalled;

    public bool ViGEmInstalled
    {
        get => _viGEmInstalled;
        set => SetProperty(ref _viGEmInstalled, value);
    }

    private string _viGEmInstallNote = string.Empty;

    public string ViGEmInstallNote
    {
        get => _viGEmInstallNote;
        set => SetProperty(ref _viGEmInstallNote, value);
    }


    public SettingsViewModel(HostService host)
    {
        _host = host;
        host.ServerStarted += (_, _) => OnUi(LoadSettings);
    }

    private void LoadSettings()
    {
        // The adapter name is set by GamepadFactory
        // We can probe for ViGEm presence by checking if the adapter is the real one
        GamepadAdapter = Microsoft.Extensions.DependencyInjection
            .ServiceProviderServiceExtensions
            .GetRequiredService<WifiGamepad.Core.Interfaces.IVirtualGamepad>(App.Services)
            .AdapterName;

        ViGEmInstalled = !GamepadAdapter.Contains("MOCK");
        ViGEmInstallNote = ViGEmInstalled
            ? "ViGEmBus driver detected ✓ — Games will recognize this as an Xbox controller."
            : "ViGEmBus not detected. Install from:\nhttps://github.com/nefarius/ViGEmBus/releases\nThen restart the application.";
    }
}
