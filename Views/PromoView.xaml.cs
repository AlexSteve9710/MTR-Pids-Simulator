using System.Windows;
using System.Windows.Controls;
using MTR.PIDS.ViewModels;

namespace MTR.PIDS.Views;

public partial class PromoView : UserControl
{
    public PromoView() => InitializeComponent();

    private PidsViewModel? ViewModel => DataContext as PidsViewModel;

    private void AdVideo_MediaOpened(object sender, RoutedEventArgs e)
    {
        // Source changes do not always auto-start playback; do it explicitly.
        AdVideo.Play();
    }

    private void AdVideo_MediaEnded(object sender, RoutedEventArgs e)
    {
        if (ViewModel?.IsVideoAd == true) ViewModel.AdvanceAdvertisement();
    }

    private void AdVideo_MediaFailed(object sender, ExceptionRoutedEventArgs e)
    {
        if (ViewModel?.IsVideoAd == true) ViewModel.AdvanceAdvertisement();
    }
}
