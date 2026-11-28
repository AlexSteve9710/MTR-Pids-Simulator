using MTR.PIDS.Models;
using MTR.PIDS.Services;

namespace MTR.PIDS.ViewModels;

public sealed class MainViewModel : ObservableObject, IDisposable
{
    private readonly StationCatalogService _catalog = new();
    private readonly SettingsService _settings = new();
    private readonly TrainDataService _trains;

    public MainViewModel()
    {
        _trains = new TrainDataService(_catalog);
        Pids = new PidsViewModel(_catalog, _trains);
        Settings = new SettingsViewModel(_catalog, ApplyAsync);

        Pids.PropertyChanged += (_, e) =>
        {
            switch (e.PropertyName)
            {
                case nameof(PidsViewModel.ErrorText):
                    Settings.ApiErrorText = Pids.ErrorText;
                    break;
                case nameof(PidsViewModel.WeatherWarningText):
                    Settings.WeatherWarningText = Pids.WeatherWarningText;
                    break;
            }
        };
    }

    public PidsViewModel Pids { get; }
    public SettingsViewModel Settings { get; }

    public async Task InitializeAsync()
    {
        await _catalog.LoadAsync();

        var config = _settings.Load();
        Settings.Initialize(config);

        var effective = Settings.BuildConfig() ?? config;
        _settings.Save(effective);
        await Pids.InitializeAsync(effective);
    }

    private async Task ApplyAsync(PidsConfig config)
    {
        _settings.Save(config);
        await Pids.ApplyConfigAsync(config);
    }

    public void Dispose()
    {
        Pids.Dispose();
        _trains.Dispose();
    }
}
