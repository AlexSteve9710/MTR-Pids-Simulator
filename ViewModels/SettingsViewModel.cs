using System.Collections.ObjectModel;
using System.Windows.Input;
using MTR.PIDS.Models;
using MTR.PIDS.Services;

namespace MTR.PIDS.ViewModels;

public sealed class SettingsViewModel : ObservableObject
{
    private readonly StationCatalogService _catalog;
    private readonly WeatherService _weather = new();
    private readonly Func<PidsConfig, Task> _applyAsync;

    private bool _isOpen;
    private bool _isSimulationMode = true;
    private bool _autoRotateLanguage = true;
    private bool _showAdvertisements = true;
    private bool _showPassengerLoad = true;
    private string _specialPromo = "NONE";
    private bool _showModeLabel = true;
    private bool _useLiveWeather = true;
    private string _selectedDirection = "UP";
    private string _selectedLanguage = "TC";
    private LineInfo? _selectedLine;
    private StationInfo? _selectedStation;
    private WeatherIconOption? _selectedWeatherIcon;
    private string _errorText = "";
    private string _apiErrorText = "";
    private string _weatherWarningText = "";

    public SettingsViewModel(StationCatalogService catalog, Func<PidsConfig, Task> applyAsync)
    {
        _catalog = catalog;
        _applyAsync = applyAsync;
        ApplyCommand = new RelayCommand(async _ => await ApplyAsync());
        CloseCommand = new RelayCommand(_ => IsOpen = false);

        PromoOptions.Add(new PromoOption { Id = "NONE", DisplayName = "正常輪播 / Normal rotation" });
        PromoOptions.Add(new PromoOption { Id = "STANDBACK_TRAIN", DisplayName = "請勿靠近車門 / Stand back from train doors" });
        PromoOptions.Add(new PromoOption { Id = "STANDBACK_PSD", DisplayName = "請勿靠近幕門 / Stand back from platform doors" });
        PromoOptions.Add(new PromoOption { Id = "STANDBACK_APG", DisplayName = "請勿靠近閘門 / Stand back from platform gates" });
        PromoOptions.Add(new PromoOption { Id = "WELCOME_MTR", DisplayName = "歡迎乘搭港鐵 / Welcome to the MTR" });
        PromoOptions.Add(new PromoOption { Id = "HUH_TML", DisplayName = "紅磡屯馬綫轉乘 / Hung Hom Tuen Ma transfer" });
        PromoOptions.Add(new PromoOption { Id = "EMERGENCY", DisplayName = "緊急信息 / Emergency message" });
    }

    public ObservableCollection<LineInfo> Lines { get; } = [];
    public ObservableCollection<StationInfo> Stations { get; } = [];
    public ObservableCollection<WeatherIconOption> WeatherIcons { get; } = [];
    public ObservableCollection<PromoOption> PromoOptions { get; } = [];
    public ICommand ApplyCommand { get; }
    public ICommand CloseCommand { get; }

    public bool IsOpen { get => _isOpen; set => Set(ref _isOpen, value); }
    public bool IsSimulationMode { get => _isSimulationMode; set => Set(ref _isSimulationMode, value); }
    public bool AutoRotateLanguage { get => _autoRotateLanguage; set => Set(ref _autoRotateLanguage, value); }
    public bool ShowAdvertisements { get => _showAdvertisements; set => Set(ref _showAdvertisements, value); }
    public bool ShowPassengerLoad { get => _showPassengerLoad; set => Set(ref _showPassengerLoad, value); }
    public string SpecialPromo { get => _specialPromo; set => Set(ref _specialPromo, value); }
    public bool ShowModeLabel { get => _showModeLabel; set => Set(ref _showModeLabel, value); }
    public bool UseLiveWeather { get => _useLiveWeather; set => Set(ref _useLiveWeather, value); }
    public string SelectedDirection { get => _selectedDirection; set => Set(ref _selectedDirection, value); }
    public string SelectedLanguage { get => _selectedLanguage; set => Set(ref _selectedLanguage, value); }
    public string ErrorText { get => _errorText; set => Set(ref _errorText, value); }
    public string ApiErrorText { get => _apiErrorText; set => Set(ref _apiErrorText, value); }
    public string WeatherWarningText { get => _weatherWarningText; set => Set(ref _weatherWarningText, value); }

    public LineInfo? SelectedLine
    {
        get => _selectedLine;
        set
        {
            if (Set(ref _selectedLine, value)) UpdateStations();
        }
    }

    public StationInfo? SelectedStation { get => _selectedStation; set => Set(ref _selectedStation, value); }
    public WeatherIconOption? SelectedWeatherIcon { get => _selectedWeatherIcon; set => Set(ref _selectedWeatherIcon, value); }

    public void Initialize(PidsConfig config)
    {
        Lines.Clear();
        foreach (var line in _catalog.Lines) Lines.Add(line);

        IsSimulationMode = config.IsSimulationMode;
        AutoRotateLanguage = config.AutoRotateLanguage;
        ShowAdvertisements = config.ShowAdvertisements;
        ShowPassengerLoad = config.ShowPassengerLoad;
        SpecialPromo = PromoOptions.Any(o => o.Id == config.SpecialPromo) ? config.SpecialPromo : "NONE";
        ShowModeLabel = config.ShowModeLabel;
        UseLiveWeather = config.UseLiveWeather;
        SelectedDirection = config.Direction is "UP" or "DOWN" ? config.Direction : "UP";
        SelectedLanguage = config.Language is "TC" or "EN" or "SC" ? config.Language : "TC";
        SelectedLine = Lines.FirstOrDefault(l => l.Code == config.LineCode) ?? Lines.FirstOrDefault();
        SelectedStation = Stations.FirstOrDefault(s => s.Code == config.StationCode) ?? Stations.FirstOrDefault();

        WeatherIcons.Clear();
        foreach (var option in _weather.LoadOptions()) WeatherIcons.Add(option);
        SelectedWeatherIcon = WeatherIcons.FirstOrDefault(o => o.Code == config.WeatherIconCode)
            ?? WeatherIcons.FirstOrDefault();
    }

    public PidsConfig? BuildConfig()
    {
        if (SelectedLine is null) return null;
        var station = SelectedStation ?? SelectedLine.Stations.FirstOrDefault();
        if (station is null) return null;

        return new PidsConfig
        {
            LineCode = SelectedLine.Code,
            StationCode = station.Code,
            Direction = SelectedDirection,
            Language = SelectedLanguage,
            IsSimulationMode = IsSimulationMode,
            AutoRotateLanguage = AutoRotateLanguage,
            ShowAdvertisements = ShowAdvertisements,
            ShowPassengerLoad = ShowPassengerLoad,
            SpecialPromo = SpecialPromo,
            ShowModeLabel = ShowModeLabel,
            UseLiveWeather = UseLiveWeather,
            WeatherIconCode = SelectedWeatherIcon?.Code ?? WeatherService.DefaultIconCode
        };
    }

    private async Task ApplyAsync()
    {
        var config = BuildConfig();
        if (config is null)
        {
            ErrorText = "Select a line and station before applying.";
            return;
        }

        ErrorText = "";
        await _applyAsync(config);
        IsOpen = false;
    }

    private void UpdateStations()
    {
        Stations.Clear();
        if (SelectedLine is not null)
            foreach (var station in SelectedLine.Stations)
                Stations.Add(station);

        SelectedStation = Stations.FirstOrDefault();
    }
}
