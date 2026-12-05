using System.Windows;
using Microsoft.Extensions.DependencyInjection;
using WifiGamepad.Host.ViewModels;

namespace WifiGamepad.Host.Views;

public partial class MainWindow : Window
{
    public MainWindow()
    {
        InitializeComponent();
        DataContext = App.Services.GetRequiredService<MainViewModel>();
    }
}
