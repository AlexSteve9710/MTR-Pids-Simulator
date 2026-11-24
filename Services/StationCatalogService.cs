using System.IO;
using System.Text.Json;
using MTR.PIDS.Models;

namespace MTR.PIDS.Services;

public sealed class StationCatalogService
{
    private readonly List<LineInfo> _lines = [];
    private readonly Dictionary<string, LineInfo> _linesByCode = new(StringComparer.OrdinalIgnoreCase);
    private readonly Dictionary<string, StationInfo> _stationsByCode = new(StringComparer.OrdinalIgnoreCase);

    public IReadOnlyList<LineInfo> Lines => _lines;

    public async Task LoadAsync()
    {
        var path = Path.Combine(AppContext.BaseDirectory, "Config", "stations.json");
        if (!File.Exists(path)) path = Path.Combine(AppContext.BaseDirectory, "stations.json");

        List<LineInfo>? lines = null;
        if (File.Exists(path))
        {
            try
            {
                await using var stream = File.OpenRead(path);
                lines = await JsonSerializer.DeserializeAsync<List<LineInfo>>(stream,
                    new JsonSerializerOptions { PropertyNameCaseInsensitive = true });
            }
            catch (Exception)
            {
                // A malformed catalog must not prevent the display from starting.
                lines = null;
            }
        }

        Load(lines is { Count: > 0 } ? lines : DefaultCatalog());
    }

    public LineInfo? FindLine(string code)
        => _linesByCode.TryGetValue(code, out var line) ? line : null;

    public StationInfo? FindStation(string code)
        => _stationsByCode.TryGetValue(code, out var station) ? station : null;

    public string DestinationName(string code, string language)
        => FindStation(code)?.GetName(language) ?? code;

    private void Load(List<LineInfo> lines)
    {
        _lines.Clear();
        _linesByCode.Clear();
        _stationsByCode.Clear();

        foreach (var line in lines)
        {
            if (string.IsNullOrWhiteSpace(line.Code)) continue;
            _lines.Add(line);
            _linesByCode[line.Code] = line;

            foreach (var station in line.Stations)
            {
                if (string.IsNullOrWhiteSpace(station.Code)) continue;
                _stationsByCode.TryAdd(station.Code, station);
            }
        }

        if (_lines.Count == 0)
        {
            foreach (var line in DefaultCatalog()) _lines.Add(line);
        }
    }

    private static List<LineInfo> DefaultCatalog() =>
    [
        new()
        {
            Code = "TWL", Zh = "荃灣綫", Sc = "荃湾线", En = "Tsuen Wan Line", Color = "#E2231A",
            Stations =
            [
                new() { Code = "TSW", Zh = "荃灣", Sc = "荃湾", En = "Tsuen Wan" },
                new() { Code = "CEN", Zh = "中環", Sc = "中环", En = "Central" }
            ]
        },
        new()
        {
            Code = "ISL", Zh = "港島綫", Sc = "港岛线", En = "Island Line", Color = "#007DC5",
            Stations =
            [
                new() { Code = "CHW", Zh = "柴灣", Sc = "柴湾", En = "Chai Wan" },
                new() { Code = "CEN", Zh = "中環", Sc = "中环", En = "Central" }
            ]
        },
        new()
        {
            Code = "TKL", Zh = "將軍澳綫", Sc = "将军澳线", En = "Tseung Kwan O Line", Color = "#7D499D",
            Stations =
            [
                new() { Code = "TKO", Zh = "將軍澳", Sc = "将军澳", En = "Tseung Kwan O" },
                new() { Code = "NOP", Zh = "北角", Sc = "北角", En = "North Point" }
            ]
        }
    ];
}
