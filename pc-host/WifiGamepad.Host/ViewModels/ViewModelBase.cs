using CommunityToolkit.Mvvm.ComponentModel;

namespace WifiGamepad.Host.ViewModels;

/// <summary>Base class for all ViewModels.</summary>
public abstract class ViewModelBase : ObservableObject
{
    /// <summary>Marshal an action to the WPF UI thread.</summary>
    protected static void OnUi(Action action) =>
        System.Windows.Application.Current?.Dispatcher.Invoke(action);
}
