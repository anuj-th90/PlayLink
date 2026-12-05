using System.Windows.Controls;
using Microsoft.Extensions.DependencyInjection;
using WifiGamepad.Host.ViewModels;

namespace WifiGamepad.Host.Views;

public partial class DashboardView : UserControl
{
    public DashboardView()
    {
        InitializeComponent();
        DataContext = App.Services.GetRequiredService<DashboardViewModel>();
    }
}
