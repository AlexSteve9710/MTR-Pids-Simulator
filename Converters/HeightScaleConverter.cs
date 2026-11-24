using System.Globalization;
using System.Windows.Data;

namespace MTR.PIDS.Converters;

/// <summary>
/// Scales a reference dimension (designed against a 720 px-high canvas) by the
/// actual height of the display area, so the PIDS fills any screen shape.
/// </summary>
public sealed class HeightScaleConverter : IValueConverter
{
    public object Convert(object? value, Type targetType, object? parameter, CultureInfo culture)
    {
        if (value is not double height || double.IsNaN(height) || height <= 0) return 0d;

        var factor = 1d;
        if (parameter is string text &&
            double.TryParse(text, NumberStyles.Float, CultureInfo.InvariantCulture, out var parsed))
        {
            factor = parsed;
        }

        return height * factor;
    }

    public object ConvertBack(object? value, Type targetType, object? parameter, CultureInfo culture)
        => throw new NotSupportedException();
}
