using System.Windows.Media;

namespace MTR.PIDS.Models;

public sealed class WeatherIconOption
{
    public string Code { get; init; } = "";
    public ImageSource? Preview { get; init; }
    public string DisplayName => Code;
}
