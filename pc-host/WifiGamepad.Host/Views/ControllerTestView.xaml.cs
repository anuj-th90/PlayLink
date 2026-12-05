using System.Windows.Controls;
using Microsoft.Extensions.DependencyInjection;
using WifiGamepad.Host.ViewModels;

namespace WifiGamepad.Host.Views;

public partial class ControllerTestView : UserControl
{
    public ControllerTestView()
    {
        InitializeComponent();
        DataContext = App.Services.GetRequiredService<ControllerTestViewModel>();
    }
}
