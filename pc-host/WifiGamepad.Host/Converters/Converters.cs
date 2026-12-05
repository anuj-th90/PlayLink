using System;
using System.Globalization;
using System.Windows;
using System.Windows.Data;
using System.Windows.Media;

namespace WifiGamepad.Host.Converters;

/// <summary>
/// Converts bool to a SolidColorBrush.
/// TrueColor / FalseColor are hex strings set as properties.
/// </summary>
[ValueConversion(typeof(bool), typeof(SolidColorBrush))]
public sealed class BoolToBrushConverter : IValueConverter
{
    public string TrueColor { get; set; } = "#FF00D084";
    public string FalseColor { get; set; } = "#FF1E2D4A";

    public object Convert(object value, Type targetType, object parameter, CultureInfo culture)
    {
        var hex = value is bool b && b ? TrueColor : FalseColor;
        return new SolidColorBrush((Color)ColorConverter.ConvertFromString(hex));
    }

    public object ConvertBack(object value, Type targetType, object parameter, CultureInfo culture) =>
        throw new NotSupportedException();
}

/// <summary>
/// Converts bool to Visibility. Pass "Invert" as parameter to flip.
/// </summary>
[ValueConversion(typeof(bool), typeof(Visibility))]
public sealed class BoolToVisibilityConverter : IValueConverter
{
    public object Convert(object value, Type targetType, object parameter, CultureInfo culture)
    {
        bool b = value is bool bv && bv;
        bool invert = parameter?.ToString() == "Invert";
        if (invert) b = !b;
        return b ? Visibility.Visible : Visibility.Collapsed;
    }

    public object ConvertBack(object value, Type targetType, object parameter, CultureInfo culture) =>
        throw new NotSupportedException();
}

/// <summary>
/// Converts a nullable object to Visibility (Visible if not null).
/// </summary>
[ValueConversion(typeof(object), typeof(Visibility))]
public sealed class NullToVisibilityConverter : IValueConverter
{
    public object Convert(object value, Type targetType, object parameter, CultureInfo culture)
        => value is not null ? Visibility.Visible : Visibility.Collapsed;

    public object ConvertBack(object value, Type targetType, object parameter, CultureInfo culture) =>
        throw new NotSupportedException();
}

/// <summary>
/// Converts bool to a Color string using ConverterParameter "true_hex|false_hex".
/// Usage: {Binding ButtonA, Converter={x:Static conv:BoolToColorConverter.Instance}, ConverterParameter='#FF107C10|#FF1A1A2E'}
/// </summary>
[ValueConversion(typeof(bool), typeof(Color))]
public sealed class BoolToColorConverter : IValueConverter
{
    public Color TrueColor { get; set; } = Colors.Green;
    public Color FalseColor { get; set; } = Colors.Gray;

    public object Convert(object value, Type targetType, object parameter, CultureInfo culture)
    {
        return value is bool isTrue
            ? (isTrue ? TrueColor : FalseColor)
            : FalseColor;
    }

    public object ConvertBack(object value, Type targetType, object parameter, CultureInfo culture)
    {
        throw new NotImplementedException();
    }
}

/// <summary>
/// Maps stick axis value -1..+1 to canvas pixel 0..88 (100px canvas - 12px dot).
/// </summary>
[ValueConversion(typeof(float), typeof(double))]
public sealed class StickToPixelConverter : IValueConverter
{
    public bool Invert { get; set; }

    public object Convert(object value, Type targetType, object parameter, CultureInfo culture)
    {
        float v = value is float f ? f : 0f;
        if (Invert) v = -v;
        return (double)((v + 1f) / 2f * 88f);
    }

    public object ConvertBack(object value, Type targetType, object parameter, CultureInfo culture) =>
        throw new NotSupportedException();
}
