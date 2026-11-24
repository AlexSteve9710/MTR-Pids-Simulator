using System.ComponentModel;
using System.Runtime.CompilerServices;
using System.Windows.Media;

namespace MTR.PIDS.Models;

public sealed class TrainInfo : INotifyPropertyChanged
{
    private int _minutes;
    private string _sequence = "1";
    private string _destinationDisplay = "";
    private Brush _rowBrush = Brushes.White;
    private string _language = "TC";

    public string Sequence
    {
        get => _sequence;
        set
        {
            if (_sequence == value) return;
            _sequence = value;
            OnPropertyChanged();
            OnPropertyChanged(nameof(BadgeText));
        }
    }

    public string DestinationCode { get; init; } = "";

    public string DestinationDisplay
    {
        get => _destinationDisplay;
        set
        {
            if (_destinationDisplay == value) return;
            _destinationDisplay = value;
            OnPropertyChanged();
        }
    }

    /// <summary>Platform number; the badge in the MTR display shows the platform.</summary>
    public string Platform { get; init; } = "";

    public string Language
    {
        get => _language;
        set
        {
            if (_language == value) return;
            _language = value;
            OnPropertyChanged();
            OnPropertyChanged(nameof(IsEnglish));
            OnPropertyChanged(nameof(UnitText));
        }
    }

    public bool IsEnglish => _language == "EN";

    public DateTime ArrivalTime { get; init; }

    public int Minutes
    {
        get => _minutes;
        set
        {
            if (_minutes == value) return;
            _minutes = value;
            OnPropertyChanged();
            OnPropertyChanged(nameof(MinutesText));
            OnPropertyChanged(nameof(UnitText));
            OnPropertyChanged(nameof(IsArriving));
            OnPropertyChanged(nameof(ArrivalForeground));
        }
    }

    public bool IsArriving => Minutes <= 1;

    /// <summary>Number shown before the unit; omitted while arriving.</summary>
    public string MinutesText => Minutes <= 1 ? "" : $"{Math.Min(Minutes, 99)} ";

    public string UnitText => Minutes <= 1
        ? (_language switch
        {
            "EN" => "Arriving",
            "SC" => "即将抵达",
            _ => "即將抵達"
        })
        : (_language switch
        {
            "EN" => "min",
            "SC" => "分钟",
            _ => "分鐘"
        });

    public Brush ArrivalForeground => IsArriving ? Brushes.Gray : Brushes.Black;

    public string BadgeText => string.IsNullOrWhiteSpace(Platform) || Platform == "-" ? Sequence : Platform;

    public Brush RowBrush
    {
        get => _rowBrush;
        set
        {
            if (ReferenceEquals(_rowBrush, value)) return;
            _rowBrush = value;
            OnPropertyChanged();
        }
    }

    public event PropertyChangedEventHandler? PropertyChanged;

    private void OnPropertyChanged([CallerMemberName] string? name = null)
        => PropertyChanged?.Invoke(this, new PropertyChangedEventArgs(name));
}
