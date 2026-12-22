using System.Collections.ObjectModel;
using System.IO;
using System.Net.Http;
using System.Windows;
using System.Windows.Media;
using System.Windows.Threading;
using MTR.PIDS.Models;
using MTR.PIDS.Services;

namespace MTR.PIDS.ViewModels;

public sealed class PidsViewModel : ObservableObject, IDisposable
{
    private enum PromoDisplay
    {
        None,
        PassengerLoad,
        Video,
        Image,
        Welcome,
        Message,
        HuhTml,
        Emergency
    }

    private sealed record PromoEntry(PromoDisplay Display, AdItem? Ad = null);

    private static readonly Brush AlternateRowBrush = CreateFrozenBrush(Color.FromRgb(200, 235, 250));

    /// <summary>How long each language is shown before the board switches.</summary>
    public const int LanguageRotationSeconds = 45;

    /// <summary>Settings label for the rotation toggle; keeps the number in one place.</summary>
    public static string LanguageRotationLabel =>
        $"每 {LanguageRotationSeconds} 秒輪換中文／英文";

    private static readonly TimeSpan LanguageRotationInterval = TimeSpan.FromSeconds(LanguageRotationSeconds);
    private static readonly TimeSpan ImageAdDuration = TimeSpan.FromSeconds(10);
    private static readonly TimeSpan VideoAdFallback = TimeSpan.FromMinutes(10);

    private static readonly string[] PaxLoadPatterns =
    [
        "LLMHMLLLM",
        "MLLMHLLML",
        "LLMMLLHLM",
        "LMLHHLLLM"
    ];

    private readonly StationCatalogService _catalog;
    private readonly TrainDataService _trains;
    private readonly AdvertisementService _advertisements = new();
    private readonly WeatherService _weather = new();
    private readonly Dictionary<string, ImageSource?> _paxImageCache = new();

    private readonly DispatcherTimer _clockTimer = new() { Interval = TimeSpan.FromSeconds(1) };
    private readonly DispatcherTimer _refreshTimer = new() { Interval = TimeSpan.FromSeconds(10) };
    private readonly DispatcherTimer _languageTimer = new() { Interval = LanguageRotationInterval };
    private readonly DispatcherTimer _adTimer = new();
    private readonly DispatcherTimer _weatherTimer = new() { Interval = TimeSpan.FromMinutes(10) };

    private PidsConfig _config = new();
    private string _displayLanguage = "TC";
    private string _statusCode = "INITIALIZING";
    private IReadOnlyList<AdItem> _adItems = [];
    private IReadOnlyList<PromoEntry> _promoEntries = [];
    private int _promoIndex;
    private PromoDisplay _promoDisplay = PromoDisplay.None;
    private IReadOnlyList<PaxCarDisplay> _paxCars = [];
    private ImageSource? _welcomeBackground;
    private ImageSource? _huhTrainImage;
    private ImageSource? _emergencyImage;
    private string _promoTitleZh = "";
    private string _promoTitleEn = "";
    private string _specialPromoId = "NONE";
    private string _paxHeaderZh = "";
    private string _welcomeTitleZh = "";
    private string _huhLineName = "";
    private string _huhInstruction = "";
    private string _huhRoute = "";
    private string _huhPlatform = "";
    private CancellationTokenSource? _refreshCts;
    private int _refreshGeneration;
    private string _clockText = "";
    private string _statusText = "";
    private string _errorText = "";
    private string _temperatureText = "26°C";
    private string _weatherWarningText = "";
    private Brush _lineBrush = Brushes.Red;
    private bool _hasAds;
    private ImageSource? _currentAdImage;
    private Uri? _currentAdVideo;
    private ImageSource? _weatherIcon;
    private ImageSource? _warningIcon;

    public PidsViewModel(StationCatalogService catalog, TrainDataService trains)
    {
        _catalog = catalog;
        _trains = trains;
        _clockTimer.Tick += (_, _) => Tick();
        _refreshTimer.Tick += async (_, _) => await RefreshAsync();
        _languageTimer.Tick += (_, _) => ToggleLanguage();
        _adTimer.Tick += (_, _) => AdvanceAdvertisement();
        _weatherTimer.Tick += async (_, _) => await LoadWeatherAsync();
        UpdateStatusText();
    }

    public ObservableCollection<TrainInfo> Trains { get; } = [];

    public TrainInfo? NextTrain => Trains.Count > 0 ? Trains[0] : null;

    public string ClockText { get => _clockText; private set => Set(ref _clockText, value); }
    public string StatusText { get => _statusText; private set => Set(ref _statusText, value); }
    public string ErrorText { get => _errorText; private set => Set(ref _errorText, value); }
    public string TemperatureText { get => _temperatureText; private set => Set(ref _temperatureText, value); }

    /// <summary>Active HKO warnings (empty when none, or when live weather is off).</summary>
    public string WeatherWarningText { get => _weatherWarningText; private set => Set(ref _weatherWarningText, value); }
    public Brush LineBrush { get => _lineBrush; private set => Set(ref _lineBrush, value); }

    public ImageSource? WeatherIcon
    {
        get => _weatherIcon;
        private set
        {
            if (Set(ref _weatherIcon, value)) OnPropertyChanged(nameof(HasWeatherIcon));
        }
    }

    public bool HasWeatherIcon => _weatherIcon is not null;

    /// <summary>Most severe active HKO warning icon, left of the weather icon.</summary>
    public ImageSource? WarningIcon
    {
        get => _warningIcon;
        private set
        {
            if (Set(ref _warningIcon, value)) OnPropertyChanged(nameof(HasWarningIcon));
        }
    }

    public bool HasWarningIcon => _warningIcon is not null;

    public bool IsEnglish => _displayLanguage == "EN";

    /// <summary>Font for text written in the current display language.</summary>
    public FontFamily DestinationFontFamily => LanguageFontFamily;

    public FontFamily UnitFontFamily => LanguageFontFamily;

    /// <summary>
    /// Latin text and digits use the Semibold face; the Chinese faces keep their own
    /// weight (DFLiSongHK-W5 is a single-weight face). Nothing is
    /// emboldened synthetically.
    /// </summary>
    public FontWeight DestinationFontWeight => LanguageFontWeight;

    public FontWeight UnitFontWeight => LanguageFontWeight;

    /// <summary>Promo pages are bilingual by design, so they follow the Chinese variant only.</summary>
    public FontFamily PromoChineseFontFamily =>
        ChineseVariant == "SC" ? PidsFonts.ChineseSimplified : PidsFonts.ChineseTraditional;

    private FontFamily LanguageFontFamily => _displayLanguage switch
    {
        "EN" => PidsFonts.Latin,
        "SC" => PidsFonts.ChineseSimplified,
        _ => PidsFonts.ChineseTraditional
    };

    private FontWeight LanguageFontWeight => _displayLanguage == "EN" ? FontWeights.SemiBold : FontWeights.Normal;

    public string EmptyMessage => _displayLanguage switch
    {
        "EN" => "No train schedule available",
        "SC" => "暂无列车资料",
        _ => "暫無列車資料"
    };

    private string ChineseVariant => _config.Language == "SC" ? "SC" : "TC";

    public bool HasAds { get => _hasAds; private set => Set(ref _hasAds, value); }
    public bool ShowAdPanel => _config.ShowAdvertisements &&
        (HasAds || _config.ShowPassengerLoad || !IsNormalPromotion);
    public bool ShowFourRows => !ShowAdPanel;

    public bool IsImageAd => _promoDisplay == PromoDisplay.Image;
    public bool IsVideoAd => _promoDisplay == PromoDisplay.Video;
    public bool IsPaxLoadPromo => _promoDisplay == PromoDisplay.PassengerLoad;
    public bool IsWelcomePromo => _promoDisplay == PromoDisplay.Welcome;
    public bool IsMessagePromo => _promoDisplay == PromoDisplay.Message;
    public bool IsHuhTmlPromo => _promoDisplay == PromoDisplay.HuhTml;
    public bool IsEmergencyPromo => _promoDisplay == PromoDisplay.Emergency;

    public ImageSource? CurrentAdImage { get => _currentAdImage; private set => Set(ref _currentAdImage, value); }
    public Uri? CurrentAdVideo { get => _currentAdVideo; private set => Set(ref _currentAdVideo, value); }
    public IReadOnlyList<PaxCarDisplay> PaxCars { get => _paxCars; private set => Set(ref _paxCars, value); }
    public ImageSource? WelcomeBackground => _welcomeBackground;
    public ImageSource? HuhTrainImage => _huhTrainImage;
    public ImageSource? EmergencyImage => _emergencyImage;
    public string PromoTitleZh { get => _promoTitleZh; private set => Set(ref _promoTitleZh, value); }
    public string PromoTitleEn { get => _promoTitleEn; private set => Set(ref _promoTitleEn, value); }
    public string PaxHeaderZh { get => _paxHeaderZh; private set => Set(ref _paxHeaderZh, value); }
    public string WelcomeTitleZh { get => _welcomeTitleZh; private set => Set(ref _welcomeTitleZh, value); }
    public string HuhLineName { get => _huhLineName; private set => Set(ref _huhLineName, value); }
    public string HuhInstruction { get => _huhInstruction; private set => Set(ref _huhInstruction, value); }
    public string HuhRoute { get => _huhRoute; private set => Set(ref _huhRoute, value); }
    public string HuhPlatform { get => _huhPlatform; private set => Set(ref _huhPlatform, value); }

    private bool IsNormalPromotion =>
        string.IsNullOrWhiteSpace(_config.SpecialPromo) ||
        _config.SpecialPromo.Equals("NONE", StringComparison.OrdinalIgnoreCase);

    public async Task InitializeAsync(PidsConfig config)
    {
        _config = config;
        _displayLanguage = config.Language;
        await LoadWeatherAsync();
        UpdateLineVisuals();
        ReloadPromotions();
        RestartLanguageTimer();

        _clockTimer.Start();
        _refreshTimer.Start();
        _weatherTimer.Start();
        Tick();
        await RefreshAsync();
    }

    public async Task ApplyConfigAsync(PidsConfig config)
    {
        _config = config;
        _displayLanguage = config.Language;
        await LoadWeatherAsync();
        _trains.ResetSimulation();
        UpdateLineVisuals();
        RestartLanguageTimer();
        ReloadPromotions();
        await RefreshAsync();
    }

    /// <summary>Moves the promotion rotation forward (used by the video player).</summary>
    public void AdvanceAdvertisement()
    {
        if (!IsNormalPromotion || !ShowAdPanel || _promoEntries.Count <= 1) return;
        _promoIndex = (_promoIndex + 1) % _promoEntries.Count;
        ShowCurrentPromotion();
    }

    private void ReloadPromotions()
    {
        _adItems = _advertisements.Load();
        HasAds = _adItems.Count > 0;
        LoadPromoAssets();
        BuildPromoEntries();

        OnPropertyChanged(nameof(ShowAdPanel));
        OnPropertyChanged(nameof(ShowFourRows));
        ApplyRowStriping();

        if (ShowAdPanel) ShowCurrentPromotion();
        else ClearPromotion();
    }

    private void BuildPromoEntries()
    {
        var entries = new List<PromoEntry>();
        PromoTitleEn = "";
        _specialPromoId = _config.SpecialPromo.ToUpperInvariant();

        if (!IsNormalPromotion)
        {
            switch (_specialPromoId)
            {
                case "STANDBACK_TRAIN":
                    entries.Add(new PromoEntry(PromoDisplay.Message));
                    PromoTitleEn = "Please stand back from the train doors";
                    break;
                case "STANDBACK_PSD":
                    entries.Add(new PromoEntry(PromoDisplay.Message));
                    PromoTitleEn = "Please stand back from the platform doors";
                    break;
                case "STANDBACK_APG":
                    entries.Add(new PromoEntry(PromoDisplay.Message));
                    PromoTitleEn = "Please stand back from the platform gates";
                    break;
                case "WELCOME_MTR":
                    entries.Add(new PromoEntry(PromoDisplay.Welcome));
                    break;
                case "HUH_TML":
                    entries.Add(new PromoEntry(PromoDisplay.HuhTml));
                    break;
                case "EMERGENCY":
                    entries.Add(new PromoEntry(PromoDisplay.Emergency));
                    break;
            }
        }
        else
        {
            if (_config.ShowPassengerLoad)
                entries.Add(new PromoEntry(PromoDisplay.PassengerLoad));

            foreach (var ad in _adItems)
                entries.Add(new PromoEntry(ad.IsVideo ? PromoDisplay.Video : PromoDisplay.Image, ad));
        }

        _promoEntries = entries;
        _promoIndex = 0;
        RefreshPromoLanguage();
    }

    /// <summary>
    /// The bilingual promo screens use the configured Chinese variant (SC or TC)
    /// regardless of whether the rolling display is currently in English.
    /// </summary>
    private void RefreshPromoLanguage()
    {
        var sc = ChineseVariant == "SC";

        PaxHeaderZh = sc ? "您可前往有较多空间的车厢" : "您可前往有較多空間的車廂";
        WelcomeTitleZh = sc ? "欢迎乘搭港铁" : "歡迎乘搭港鐵";
        HuhLineName = sc ? "屯马线" : "屯馬綫";
        HuhInstruction = sc ? "请听从指示" : "請跟從指示";
        HuhRoute = sc ? "经C出口大堂前往" : "經C出口大堂前往";
        HuhPlatform = sc ? "新月台转车" : "新月台轉車";

        PromoTitleZh = _specialPromoId switch
        {
            "STANDBACK_TRAIN" => sc ? "请勿靠近车门" : "請勿靠近車門",
            "STANDBACK_PSD" => sc ? "请勿靠近幕门" : "請勿靠近幕門",
            "STANDBACK_APG" => sc ? "请勿靠近闸门" : "請勿靠近閘門",
            _ => ""
        };
    }

    private void ShowCurrentPromotion()
    {
        _adTimer.Stop();
        CurrentAdImage = null;
        CurrentAdVideo = null;

        if (!ShowAdPanel || _promoEntries.Count == 0)
        {
            ClearPromotion();
            return;
        }

        if (_promoIndex >= _promoEntries.Count) _promoIndex = 0;
        var entry = _promoEntries[_promoIndex];
        _promoDisplay = entry.Display;

        switch (entry.Display)
        {
            case PromoDisplay.Image:
                CurrentAdImage = AdvertisementService.LoadImage(entry.Ad!.Path);
                _adTimer.Interval = ImageAdDuration;
                _adTimer.Start();
                break;

            case PromoDisplay.Video:
                CurrentAdVideo = new Uri(entry.Ad!.Path);
                _adTimer.Interval = VideoAdFallback;
                _adTimer.Start();
                break;

            case PromoDisplay.PassengerLoad:
                RefreshPaxCars();
                _adTimer.Interval = ImageAdDuration;
                _adTimer.Start();
                break;

            // Welcome / message / HUH / emergency stay on screen until the
            // settings are changed again.
        }

        NotifyPromoProperties();
    }

    private void ClearPromotion()
    {
        _adTimer.Stop();
        CurrentAdImage = null;
        CurrentAdVideo = null;
        _promoDisplay = PromoDisplay.None;
        NotifyPromoProperties();
    }

    private void NotifyPromoProperties()
    {
        OnPropertyChanged(nameof(IsImageAd));
        OnPropertyChanged(nameof(IsVideoAd));
        OnPropertyChanged(nameof(IsPaxLoadPromo));
        OnPropertyChanged(nameof(IsWelcomePromo));
        OnPropertyChanged(nameof(IsMessagePromo));
        OnPropertyChanged(nameof(IsHuhTmlPromo));
        OnPropertyChanged(nameof(IsEmergencyPromo));
        OnPropertyChanged(nameof(PromoTitleZh));
        OnPropertyChanged(nameof(PromoTitleEn));
        OnPropertyChanged(nameof(PaxHeaderZh));
        OnPropertyChanged(nameof(WelcomeTitleZh));
        OnPropertyChanged(nameof(HuhLineName));
        OnPropertyChanged(nameof(HuhInstruction));
        OnPropertyChanged(nameof(HuhRoute));
        OnPropertyChanged(nameof(HuhPlatform));
    }

    private void LoadPromoAssets()
    {
        var folder = Path.Combine(AppContext.BaseDirectory, "Promo");
        _welcomeBackground ??= AdvertisementService.LoadImage(Path.Combine(folder, "city.jpg"));
        _huhTrainImage ??= AdvertisementService.LoadImage(Path.Combine(folder, "train.png"));
        _emergencyImage ??= AdvertisementService.LoadImage(Path.Combine(folder, "emergency.png"));
        OnPropertyChanged(nameof(WelcomeBackground));
        OnPropertyChanged(nameof(HuhTrainImage));
        OnPropertyChanged(nameof(EmergencyImage));
    }

    /// <summary>
    /// Simulated passenger load (the MTR Next Train API does not expose car
    /// occupancy). The pattern is stable for a line/station/direction.
    /// </summary>
    private void RefreshPaxCars()
    {
        var carCount = _config.LineCode.ToUpperInvariant() switch
        {
            "AEL" => 7,
            "SIL" => 3,
            "DRL" => 3,
            "EAL" => 9,
            _ => 8
        };

        var firstClassCar = _config.LineCode.Equals("EAL", StringComparison.OrdinalIgnoreCase)
            ? (_config.Direction == "UP" ? 4 : 6)
            : -1;

        var seed = 0;
        foreach (var ch in $"{_config.LineCode}{_config.StationCode}{_config.Direction}")
            seed = (seed * 31 + ch) & 0x7fffffff;
        var pattern = PaxLoadPatterns[seed % PaxLoadPatterns.Length];

        var cars = new List<PaxCarDisplay>(carCount);
        for (var i = 0; i < carCount; i++)
        {
            var number = i + 1;
            var level = pattern[i % pattern.Length].ToString();
            var head = number == 1;
            cars.Add(new PaxCarDisplay
            {
                Image = LoadPaxImage(level, head),
                Number = number.ToString(),
                IsFirstClass = number == firstClassCar
            });
        }

        PaxCars = cars;
    }

    private ImageSource? LoadPaxImage(string level, bool head)
    {
        var key = level + (head ? "H" : "");
        if (_paxImageCache.TryGetValue(key, out var cached)) return cached;

        var path = Path.Combine(AppContext.BaseDirectory, "Promo", $"Pax{key}.png");
        var image = AdvertisementService.LoadImage(path);
        _paxImageCache[key] = image;
        return image;
    }

    private void ToggleLanguage()
    {
        if (!_config.AutoRotateLanguage) return;
        _displayLanguage = IsEnglish ? ChineseVariant : "EN";
        ApplyLanguageToTrains();
        NotifyLanguageProperties();
    }

    private void RestartLanguageTimer()
    {
        _languageTimer.Stop();
        if (_config.AutoRotateLanguage) _languageTimer.Start();
    }

    private async Task RefreshAsync()
    {
        var generation = ++_refreshGeneration;
        _refreshCts?.Cancel();
        _refreshCts?.Dispose();
        var cts = _refreshCts = new CancellationTokenSource();
        ErrorText = "";

        try
        {
            var result = await _trains.GetTrainsAsync(_config, cts.Token);
            if (generation != _refreshGeneration) return;
            ApplySchedule(result);
        }
        catch (OperationCanceledException) when (cts.IsCancellationRequested)
        {
            // A newer refresh superseded this one.
        }
        catch (TaskCanceledException)
        {
            if (generation == _refreshGeneration) ShowDataUnavailable("Request timed out. Showing last available data.");
        }
        catch (HttpRequestException ex)
        {
            if (generation == _refreshGeneration) ShowDataUnavailable($"Network error: {ex.Message}");
        }
        catch (MtrApiException ex)
        {
            if (generation == _refreshGeneration) ShowDataUnavailable(ex.Message);
        }
        catch (Exception ex)
        {
            if (generation == _refreshGeneration) ShowDataUnavailable($"Unable to retrieve MTR data: {ex.Message}");
        }
    }

    private void ApplySchedule(ScheduleResult result)
    {
        // Simulation returns the same train instances on each refresh; only
        // rebuild the collection when the board actually changed, to avoid
        // flicker every 10 seconds.
        if (!result.Trains.SequenceEqual(Trains))
        {
            Trains.Clear();
            foreach (var train in result.Trains)
                Trains.Add(train);
        }

        ApplyLanguageToTrains();
        ApplyRowStriping();

        SetStatus(_config.IsSimulationMode
            ? "SIMULATION"
            : result.IsDelay ? "SERVICE DELAY" : "LIVE");

        OnPropertyChanged(nameof(NextTrain));

        if (!_config.IsSimulationMode && Trains.Count == 0)
            ErrorText = "No train schedule is currently available for this station/direction.";
    }

    private void ApplyLanguageToTrains()
    {
        foreach (var train in Trains)
        {
            train.Language = _displayLanguage;
            train.DestinationDisplay = FormatDestinationName(
                _catalog.DestinationName(train.DestinationCode, _displayLanguage), _displayLanguage);
        }
    }

    /// <summary>
    /// On the PIDS board a two-character Chinese station name has a visible gap
    /// between its characters (about two spaces wide); longer names are shown as-is.
    /// </summary>
    private static string FormatDestinationName(string name, string language)
        => language != "EN" && name.Length == 2 ? $"{name[0]}  {name[1]}" : name;

    private void NotifyLanguageProperties()
    {
        OnPropertyChanged(nameof(IsEnglish));
        OnPropertyChanged(nameof(DestinationFontFamily));
        OnPropertyChanged(nameof(UnitFontFamily));
        OnPropertyChanged(nameof(DestinationFontWeight));
        OnPropertyChanged(nameof(UnitFontWeight));
        OnPropertyChanged(nameof(PromoChineseFontFamily));
        OnPropertyChanged(nameof(EmptyMessage));
        UpdateStatusText();
        RefreshPromoLanguage();
        NotifyPromoProperties();
    }

    private void ShowDataUnavailable(string message)
    {
        SetStatus("DATA UNAVAILABLE");
        ErrorText = message;
    }

    private void SetStatus(string code)
    {
        _statusCode = code;
        UpdateStatusText();
    }

    private void UpdateStatusText()
    {
        // The mode wording (SIMULATION / LIVE) is optional; delays and errors
        // are always shown so the display never hides a service problem.
        if (!_config.ShowModeLabel && _statusCode is "SIMULATION" or "LIVE")
        {
            StatusText = "";
            return;
        }

        var traditional = _displayLanguage == "TC";
        var simplified = _displayLanguage == "SC";
        StatusText = _statusCode switch
        {
            "SIMULATION" => traditional ? "模擬" : simplified ? "模拟" : "SIMULATION",
            "LIVE" => traditional ? "實時" : simplified ? "实时" : "LIVE",
            "SERVICE DELAY" => traditional ? "服務延誤" : simplified ? "服务延误" : "SERVICE DELAY",
            "DATA UNAVAILABLE" => traditional ? "資料不可用" : simplified ? "资料不可用" : "DATA UNAVAILABLE",
            _ => "INITIALIZING"
        };
    }

    private void Tick()
    {
        var now = DateTime.Now;
        ClockText = now.ToString("HH:mm");
        foreach (var train in Trains)
            train.Minutes = Math.Max(0, (int)Math.Ceiling((train.ArrivalTime - now).TotalMinutes));
    }

    private void ApplyRowStriping()
    {
        for (var i = 0; i < Trains.Count; i++)
        {
            // Promotion mode keeps a single light-blue row under the ad.
            Trains[i].RowBrush = ShowAdPanel || i % 2 == 1 ? AlternateRowBrush : Brushes.White;
        }
    }

    /// <summary>
    /// Picks the most severe active warning from warnsum and shows its icon to the left
    /// of the weather icon. A failed fetch leaves the current icon alone.
    /// </summary>
    private async Task LoadWarningIconAsync()
    {
        try
        {
            var codes = await _weather.FetchWarningCodesAsync(_config.Language);
            var primary = WeatherService.SelectPrimaryWarning(codes);
            WarningIcon = primary is null ? null : _weather.LoadIcon(primary);
        }
        catch (Exception)
        {
            // Keep whatever warning icon is already on screen.
        }
    }

    /// <summary>
    /// Live reading from the Hong Kong Observatory (temperature + icon code), falling
    /// back to the simulated 26 °C and the chosen icon when offline or switched off.
    /// </summary>
    private async Task LoadWeatherAsync()
    {
        if (_config.UseLiveWeather)
        {
            WeatherSnapshot? snapshot = null;
            try
            {
                snapshot = await _weather.FetchHongKongAsync(_config.Language);
            }
            catch (Exception)
            {
                // Offline or the API changed shape: keep what is on screen.
            }

            if (snapshot is not null)
            {
                TemperatureText = $"{snapshot.TemperatureCelsius}°C";
                WeatherWarningText = string.Join(" · ", snapshot.Warnings);

                var iconCode = snapshot.IconCodes.FirstOrDefault();
                WeatherIcon = (iconCode > 0 ? _weather.LoadIcon(iconCode.ToString()) : null)
                    ?? _weather.LoadIcon(_config.WeatherIconCode);

                await LoadWarningIconAsync();
                return;
            }

            // A failed refresh keeps the last live reading; only a cold start falls
            // through to the simulated one below.
            if (_weatherIcon is not null) return;
        }

        WarningIcon = null;
        TemperatureText = $"{WeatherService.SimulatedTemperatureCelsius}°C";
        WeatherWarningText = "";

        var code = string.IsNullOrWhiteSpace(_config.WeatherIconCode)
            ? WeatherService.DefaultIconCode
            : _config.WeatherIconCode;
        WeatherIcon = _weather.LoadIcon(code);
    }

    private void UpdateLineVisuals()
    {
        LineBrush = CreateBrush(_catalog.FindLine(_config.LineCode)?.Color);
        NotifyLanguageProperties();
    }

    private static Brush CreateBrush(string? hex)
    {
        try
        {
            var color = (Color)ColorConverter.ConvertFromString(hex ?? "");
            return CreateFrozenBrush(color);
        }
        catch (Exception)
        {
            return Brushes.Red;
        }
    }

    private static SolidColorBrush CreateFrozenBrush(Color color)
    {
        var brush = new SolidColorBrush(color);
        brush.Freeze();
        return brush;
    }

    public void Dispose()
    {
        _clockTimer.Stop();
        _refreshTimer.Stop();
        _languageTimer.Stop();
        _adTimer.Stop();
        _weatherTimer.Stop();
        _weather.Dispose();
        _refreshCts?.Cancel();
        _refreshCts?.Dispose();
        _refreshCts = null;
    }
}
