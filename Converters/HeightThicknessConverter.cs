using System.Globalization;
using System.Windows;
using System.Windows.Data;

namespace MTR.PIDS.Converters;

/// <summary>
/// Converts the display height into a Thickness using four height-relative
/// factors (left, top, right, bottom), e.g. "0.083,0,0.033,0".
/// Keeps spacing proportional on every resolution and in full screen.
/// </summary>
public sealed class HeightThicknessConverter : IValueConverter
{
    public object Convert(object? value, Type targetType, object? parameter, CultureInfo culture)
    {
        if (value is not double height || double.IsNaN(height) || height <= 0)
            return new Thickness(0);

        var factors = new[] { 0d, 0d, 0d, 0d };
        if (parameter is string text)
        {
            var parts = text.Split(',');
            for (var i = 0; i < parts.Length && i < factors.Length; i++)
            {
                if (double.TryParse(parts[i], NumberStyles.Float, CultureInfo.InvariantCulture, out var factor))
                    factors[i] = factor;
            }
        }

        return new Thickness(height * factors[0], height * factors[1], height * factors[2], height * factors[3]);
    }

    public object ConvertBack(object? value, Type targetType, object? parameter, CultureInfo culture)
        => throw new NotSupportedException();
}
