using System.Windows.Controls;

namespace MTR.PIDS.Views;

public partial class PromoView : UserControl
{
    // Video advertisements are rendered by PidsView, which lets them cover the whole
    // content area; this view only handles images and the promo pages.
    public PromoView() => InitializeComponent();
}
