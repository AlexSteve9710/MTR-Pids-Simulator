namespace MTR.PIDS.Models;

public sealed class PidsConfig
{
    public string LineCode { get; set; } = "TWL";
    public string StationCode { get; set; } = "TSW";
    public string Direction { get; set; } = "UP";
    public string Language { get; set; } = "TC";
    public bool IsSimulationMode { get; set; } = true;
    public bool AutoRotateLanguage { get; set; } = true;
    public bool ShowAdvertisements { get; set; } = true;
    public bool ShowModeLabel { get; set; } = true;
    public string WeatherIconCode { get; set; } = "50";
    public bool UseLiveWeather { get; set; } = true;
    public bool ShowPassengerLoad { get; set; } = true;
    public string SpecialPromo { get; set; } = "NONE";
}
