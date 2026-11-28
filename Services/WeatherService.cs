using System.IO;
using System.Net.Http;
using System.Text.Json;
using System.Windows.Media;
using System.Windows.Media.Imaging;
using MTR.PIDS.Models;

namespace MTR.PIDS.Services;

/// <summary>
/// One reading from the Hong Kong Observatory's real-time report.
/// [IconCodes] are HKO icon codes, which match the file names in Weather_icon/.
/// </summary>
public sealed record WeatherSnapshot(
    int TemperatureCelsius,
    IReadOnlyList<int> IconCodes,
    IReadOnlyList<string> Warnings);

/// <summary>
/// Live weather from the HKO open data API, with the bundled HKO icon set used for
/// display. Falls back to the simulated reading when the API is unreachable.
/// </summary>
public sealed class WeatherService : IDisposable
{
    public const string DefaultIconCode = "50";
    public const int SimulatedTemperatureCelsius = 26;

    private const string Endpoint =
        "https://data.weather.gov.hk/weatherAPI/opendata/weather.php?dataType=rhrread";

    private const string WarningEndpoint =
        "https://data.weather.gov.hk/weatherAPI/opendata/weather.php?dataType=warnsum";

    /// <summary>
    /// Active warning codes (e.g. WFIRER, TC8NE) from the warning summary, without the
    /// ones that are being cancelled.
    /// </summary>
    public async Task<IReadOnlyList<string>> FetchWarningCodesAsync(
        string language, CancellationToken cancellationToken = default)
    {
        var lang = language switch { "EN" => "en", "SC" => "sc", _ => "tc" };

        using var response = await _http.GetAsync($"{WarningEndpoint}&lang={lang}", cancellationToken);
        response.EnsureSuccessStatusCode();
        await using var stream = await response.Content.ReadAsStreamAsync(cancellationToken);
        using var doc = await JsonDocument.ParseAsync(stream, cancellationToken: cancellationToken);
        var root = doc.RootElement;

        if (root.ValueKind != JsonValueKind.Object) return [];

        var codes = new List<string>();

        foreach (var entry in root.EnumerateObject())
        {
            if (entry.Value.ValueKind != JsonValueKind.Object) continue;

            var action = entry.Value.TryGetProperty("actionCode", out var actionValue)
                ? actionValue.GetString() ?? ""
                : "";
            if (action.Equals("CANCEL", StringComparison.OrdinalIgnoreCase)) continue;

            var code = entry.Value.TryGetProperty("code", out var codeValue)
                ? codeValue.GetString() ?? ""
                : "";
            if (string.IsNullOrWhiteSpace(code)) code = entry.Name;
            if (!string.IsNullOrWhiteSpace(code)) codes.Add(code.ToUpperInvariant());
        }

        return codes;
    }

    /// <summary>Highest-priority active warning code, or null when there is none.</summary>
    public static string? SelectPrimaryWarning(IReadOnlyList<string> codes)
    {
        foreach (var wanted in WarningPriority)
        {
            if (codes.Contains(wanted)) return wanted;
        }

        return codes.Count > 0 ? codes[0] : null;
    }

    /// <summary>Most severe first; also the order the icons are picked in.</summary>
    private static readonly string[] WarningPriority =
    [
        "TC10", "TC9", "TC8NE", "TC8NW", "TC8SE", "TC8SW",
        "WRAINR", "WRAINB", "WRAINA", "WTS",
        "WFIRER", "WFIREY", "WL", "WMSGNL",
        "WFROST", "WCOLD", "WHOT", "WFNTSA", "WTMW",
    ];

    private readonly HttpClient _http = new() { Timeout = TimeSpan.FromSeconds(10) };

    /// <summary>Real-time reading for Hong Kong; null when the API cannot be reached.</summary>
    public async Task<WeatherSnapshot?> FetchHongKongAsync(string language, CancellationToken cancellationToken = default)
    {
        var lang = language switch { "EN" => "en", "SC" => "sc", _ => "tc" };

        using var response = await _http.GetAsync($"{Endpoint}&lang={lang}", cancellationToken);
        response.EnsureSuccessStatusCode();
        await using var stream = await response.Content.ReadAsStreamAsync(cancellationToken);
        using var doc = await JsonDocument.ParseAsync(stream, cancellationToken: cancellationToken);
        var root = doc.RootElement;

        if (root.ValueKind != JsonValueKind.Object) return null;

        var icons = new List<int>();
        if (root.TryGetProperty("icon", out var iconArray) && iconArray.ValueKind == JsonValueKind.Array)
        {
            foreach (var item in iconArray.EnumerateArray())
            {
                if (item.ValueKind == JsonValueKind.Number) icons.Add(item.GetInt32());
            }
        }

        var warnings = new List<string>();
        if (root.TryGetProperty("warningMessage", out var warningArray) && warningArray.ValueKind == JsonValueKind.Array)
        {
            foreach (var item in warningArray.EnumerateArray())
            {
                if (item.ValueKind == JsonValueKind.String)
                {
                    var text = item.GetString();
                    if (!string.IsNullOrWhiteSpace(text)) warnings.Add(text);
                }
            }
        }

        var temperature = ReadTemperature(root);
        if (temperature is null) return null;

        return new WeatherSnapshot(temperature.Value, icons, warnings);
    }

    /// <summary>Prefers the Observatory's own station; falls back to the first reading.</summary>
    private static int? ReadTemperature(JsonElement root)
    {
        if (!root.TryGetProperty("temperature", out var temperature) ||
            temperature.ValueKind != JsonValueKind.Object ||
            !temperature.TryGetProperty("data", out var data) ||
            data.ValueKind != JsonValueKind.Array)
        {
            return null;
        }

        int? first = null;

        foreach (var entry in data.EnumerateArray())
        {
            if (entry.ValueKind != JsonValueKind.Object) continue;
            if (!entry.TryGetProperty("value", out var value) || value.ValueKind != JsonValueKind.Number) continue;

            var celsius = (int)Math.Round(value.GetDouble());
            var place = entry.TryGetProperty("place", out var placeValue) ? placeValue.GetString() ?? "" : "";

            first ??= celsius;

            if (place.Contains("天文台") || place.Contains("Observatory", StringComparison.OrdinalIgnoreCase))
                return celsius;
        }

        return first;
    }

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

    public void Dispose() => _http.Dispose();
}
