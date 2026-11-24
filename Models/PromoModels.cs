using System.Windows.Media;

namespace MTR.PIDS.Models;

public sealed class PaxCarDisplay
{
    public ImageSource? Image { get; init; }
    public string Number { get; init; } = "";
    public bool IsFirstClass { get; init; }
}

public sealed class PromoOption
{
    public string Id { get; init; } = "NONE";
    public string DisplayName { get; init; } = "";
}
