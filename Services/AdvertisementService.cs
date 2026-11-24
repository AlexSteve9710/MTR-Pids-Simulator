using System.IO;
using System.Windows.Media;
using System.Windows.Media.Imaging;

namespace MTR.PIDS.Services;

public sealed record AdItem(string Path, bool IsVideo);

/// <summary>
/// Loads advertisement media from the Ads folder. Videos are played first,
/// each until it ends; images then rotate on a fixed timer.
/// </summary>
public sealed class AdvertisementService
{
    private static readonly HashSet<string> ImageExtensions =
        new(StringComparer.OrdinalIgnoreCase) { ".jpg", ".jpeg", ".png", ".bmp" };

    private static readonly HashSet<string> VideoExtensions =
        new(StringComparer.OrdinalIgnoreCase) { ".mp4", ".wmv", ".avi" };

    private static string FolderPath => Path.Combine(AppContext.BaseDirectory, "Ads");

    public IReadOnlyList<AdItem> Load()
    {
        try
        {
            if (!Directory.Exists(FolderPath)) return [];

            var files = Directory.EnumerateFiles(FolderPath)
                .OrderBy(Path.GetFileName, StringComparer.OrdinalIgnoreCase)
                .ToList();

            var videos = files
                .Where(path => VideoExtensions.Contains(Path.GetExtension(path)))
                .Select(path => new AdItem(path, true));

            var images = files
                .Where(path => ImageExtensions.Contains(Path.GetExtension(path)))
                .Select(path => new AdItem(path, false));

            return videos.Concat(images).ToList();
        }
        catch (Exception)
        {
            return [];
        }
    }

    public static ImageSource? LoadImage(string path)
    {
        try
        {
            var bitmap = new BitmapImage();
            bitmap.BeginInit();
            bitmap.UriSource = new Uri(path, UriKind.Absolute);
            bitmap.CacheOption = BitmapCacheOption.OnLoad;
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
