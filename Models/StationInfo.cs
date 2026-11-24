namespace MTR.PIDS.Models;

public sealed class StationInfo
{
    public string Code { get; set; } = "";
    public string Zh { get; set; } = "";
    public string Sc { get; set; } = "";
    public string En { get; set; } = "";
    public string DisplayName => $"{Zh} ({En})";
    public string GetName(string language) => language switch
    {
        "EN" => En,
        "SC" => string.IsNullOrWhiteSpace(Sc) ? Zh : Sc,
        _ => Zh
    };
}

public sealed class LineInfo
{
    public string Code { get; set; } = "";
    public string Zh { get; set; } = "";
    public string Sc { get; set; } = "";
    public string En { get; set; } = "";
    public string Color { get; set; } = "#E2231A";
    public List<StationInfo> Stations { get; set; } = [];
    public string DisplayName => $"{Zh} ({En})";
}
