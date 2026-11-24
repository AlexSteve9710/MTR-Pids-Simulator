using System.Windows;
using System.Windows.Input;
using MTR.PIDS.ViewModels;

namespace MTR.PIDS;

public partial class MainWindow : Window
{
    private readonly MainViewModel _viewModel;
    private bool _isFullScreen;

    public MainWindow()
    {
        InitializeComponent();
        _viewModel = new MainViewModel();
        DataContext = _viewModel;
        Loaded += async (_, _) => await _viewModel.InitializeAsync();
        Closed += (_, _) => _viewModel.Dispose();
    }

    private void Settings_Click(object sender, RoutedEventArgs e)
        => _viewModel.Settings.IsOpen = !_viewModel.Settings.IsOpen;

    private void SettingsOverlay_MouseLeftButtonDown(object sender, MouseButtonEventArgs e)
    {
        if (ReferenceEquals(e.OriginalSource, SettingsOverlay))
            _viewModel.Settings.IsOpen = false;
    }

    public void ToggleFullScreen()
    {
        if (_isFullScreen)
        {
            ExitFullScreen();
            return;
        }

        _isFullScreen = true;
        _viewModel.Settings.IsOpen = false;
        SettingsButton.Visibility = Visibility.Collapsed;
        WindowStyle = WindowStyle.None;
        WindowState = WindowState.Maximized;
        Topmost = true;
    }

    private void ExitFullScreen()
    {
        _isFullScreen = false;
        WindowStyle = WindowStyle.SingleBorderWindow;
        WindowState = WindowState.Normal;
        Topmost = false;
        SettingsButton.Visibility = Visibility.Visible;
    }

    private void Window_PreviewKeyDown(object sender, KeyEventArgs e)
    {
        switch (e.Key)
        {
            case Key.F11:
                ToggleFullScreen();
                e.Handled = true;
                break;
            case Key.F2:
                _viewModel.Settings.IsOpen = !_viewModel.Settings.IsOpen;
                e.Handled = true;
                break;
            case Key.Escape when _isFullScreen:
                ExitFullScreen();
                e.Handled = true;
                break;
            case Key.Escape when _viewModel.Settings.IsOpen:
                _viewModel.Settings.IsOpen = false;
                e.Handled = true;
                break;
        }
    }
}
