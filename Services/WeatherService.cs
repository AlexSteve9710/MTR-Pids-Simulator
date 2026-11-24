using System.IO;
using System.Windows.Media;
using System.Windows.Media.Imaging;
using MTR.PIDS.Models;

namespace MTR.PIDS.Services;

/// <summary>
/// Simulated weather: the HKO icon set is used from the Weather_icon folder.
/// Real weather integration is out of scope, so a fixed simulated reading is
/// shown (26°C) with an icon chosen in the settings page.
/// </summary>
public sealed class WeatherService
{
    public const string DefaultIconCode = "50";
    public const int SimulatedTemperatureCelsius = 26;

    public ImageSource? LoadIcon(string code)
    {
        var path = Path.Combine(AppContext.BaseDirectory, "Weather_icon", $"{code}.png");
        return LoadBitmap(path);
    }

    public IReadOnlyList<WeatherIconOption> LoadOptions()
    {
        try
        {
            var folder = Path.Combine(AppContext.BaseDirectory, "Weather_icon");
            if (!Directory.Exists(folder)) return [];

            return Directory.EnumerateFiles(folder, "*.png")
                .OrderBy(Path.GetFileName, StringComparer.OrdinalIgnoreCase)
                .Select(path => new WeatherIconOption
                {
                    Code = Path.GetFileNameWithoutExtension(path),
                    Preview = LoadBitmap(path, 48)
                })
                .ToList();
        }
        catch (Exception)
        {
            return [];
        }
    }

    private static ImageSource? LoadBitmap(string path, int decodePixelWidth = 0)
    {
        try
        {
            if (!File.Exists(path)) return null;

            var bitmap = new BitmapImage();
            bitmap.BeginInit();
            bitmap.UriSource = new Uri(path, UriKind.Absolute);
            bitmap.CacheOption = BitmapCacheOption.OnLoad;
            if (decodePixelWidth > 0) bitmap.DecodePixelWidth = decodePixelWidth;
            bitmap.EndInit();
            bitmap.Freeze();
            return bitmap;
        }
        catch (Exception)
        {
            return null;
        }
    }
}
