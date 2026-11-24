using System.IO;
using System.Text.Json;
using MTR.PIDS.Models;

namespace MTR.PIDS.Services;

public sealed class SettingsService
{
    private static readonly JsonSerializerOptions JsonOptions = new()
    {
        PropertyNameCaseInsensitive = true,
        WriteIndented = true
    };

    private readonly string _folder = ResolveFolder();

    private static string ResolveFolder()
    {
        // Optional override for portable installs and isolated test runs.
        var overridden = Environment.GetEnvironmentVariable("MTR_PIDS_SETTINGS_DIR");
        if (!string.IsNullOrWhiteSpace(overridden)) return overridden;

        return Path.Combine(
            Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "MTR.PIDS");
    }

    private string FilePath => Path.Combine(_folder, "settings.json");

    public PidsConfig Load()
    {
        try
        {
            if (!File.Exists(FilePath)) return new PidsConfig();
            var json = File.ReadAllText(FilePath);
            return JsonSerializer.Deserialize<PidsConfig>(json, JsonOptions) ?? new PidsConfig();
        }
        catch (Exception)
        {
            return new PidsConfig();
        }
    }

    public void Save(PidsConfig config)
    {
        try
        {
            Directory.CreateDirectory(_folder);
            File.WriteAllText(FilePath, JsonSerializer.Serialize(config, JsonOptions));
        }
        catch (Exception)
        {
            // Persistence problems must never take the display down.
        }
    }
}
