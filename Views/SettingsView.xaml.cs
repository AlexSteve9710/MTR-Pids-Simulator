using System.Windows;
using System.Windows.Controls;
using System.Windows.Media;

namespace MTR.PIDS.Views;

public partial class SettingsView : UserControl
{
    private const double CornerRadius = 14;

    public SettingsView()
    {
        InitializeComponent();
        SettingsScroll.SizeChanged += (_, _) => ApplyRoundedClip();
        Loaded += (_, _) => ApplyRoundedClip();
    }

    /// <summary>
    /// WPF's Border does not clip its child to CornerRadius, so the scroll bar and
    /// content would square off the panel's right-hand corners. Clip the child to
    /// the same rounded rectangle as the white panel behind it.
    /// </summary>
    private void ApplyRoundedClip()
    {
        var width = SettingsScroll.ActualWidth;
        var height = SettingsScroll.ActualHeight;
        if (width <= 0 || height <= 0) return;

        SettingsScroll.Clip = new RectangleGeometry(
            new Rect(0, 0, width, height), CornerRadius, CornerRadius);
    }

    private void FullScreen_Click(object sender, RoutedEventArgs e)
        => (Window.GetWindow(this) as MainWindow)?.ToggleFullScreen();
}
