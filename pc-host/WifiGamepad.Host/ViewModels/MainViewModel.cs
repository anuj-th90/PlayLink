using CommunityToolkit.Mvvm.ComponentModel;
using CommunityToolkit.Mvvm.Input;

namespace WifiGamepad.Host.ViewModels;

public sealed partial class MainViewModel : ViewModelBase
{
    public DashboardViewModel Dashboard { get; }
    public ControllerTestViewModel ControllerTest { get; }
    public SettingsViewModel Settings { get; }

    [ObservableProperty]
    private ViewModelBase _currentPage;

    public MainViewModel(
        DashboardViewModel dashboard,
        ControllerTestViewModel controllerTest,
        SettingsViewModel settings)
    {
        Dashboard = dashboard;
        ControllerTest = controllerTest;
        Settings = settings;
        _currentPage = dashboard;
    }

    [RelayCommand]
    private void NavigateToDashboard() => CurrentPage = Dashboard;

    [RelayCommand]
    private void NavigateToControllerTest() => CurrentPage = ControllerTest;

    [RelayCommand]
    private void NavigateToSettings() => CurrentPage = Settings;
}
