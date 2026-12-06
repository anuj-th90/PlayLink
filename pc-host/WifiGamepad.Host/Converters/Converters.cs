using System;
using System.Globalization;
using System.Windows;
using System.Windows.Data;
using System.Windows.Media;

namespace WifiGamepad.Host.Converters;

/// <summary>Converts bool → SolidColorBrush. TrueColor/FalseColor are hex strings.</summary>
[ValueConversion(typeof(bool), typeof(SolidColorBrush))]
public sealed class BoolToBrushConverter : IValueConverter
{
    public string TrueColor  { get; set; } = "#FF00D084";
    public string FalseColor { get; set; } = "#FF1E2D4A";

    public object Convert(object value, Type t, object p, CultureInfo c)
    {
        var hex = value is bool b && b ? TrueColor : FalseColor;
        return new SolidColorBrush((Color)ColorConverter.ConvertFromString(hex));
    }
    public object ConvertBack(object v, Type t, object p, CultureInfo c) => throw new NotSupportedException();
}

/// <summary>Converts bool → Visibility. Pass "Invert" as parameter to flip.</summary>
[ValueConversion(typeof(bool), typeof(Visibility))]
public sealed class BoolToVisibilityConverter : IValueConverter
{
    public object Convert(object value, Type t, object p, CultureInfo c)
    {
        bool b = value is bool bv && bv;
        if (p?.ToString() == "Invert") b = !b;
        return b ? Visibility.Visible : Visibility.Collapsed;
    }
    public object ConvertBack(object v, Type t, object p, CultureInfo c) => throw new NotSupportedException();
}

/// <summary>Converts nullable object → Visibility (Visible if not null).</summary>
[ValueConversion(typeof(object), typeof(Visibility))]
public sealed class NullToVisibilityConverter : IValueConverter
{
    public object Convert(object value, Type t, object p, CultureInfo c)
        => value is not null ? Visibility.Visible : Visibility.Collapsed;
    public object ConvertBack(object v, Type t, object p, CultureInfo c) => throw new NotSupportedException();
}

/// <summary>
/// Converts bool → Color using ConverterParameter "true_hex|false_hex".
/// TrueColor/FalseColor properties act as fallback when no parameter is passed.
/// </summary>
[ValueConversion(typeof(bool), typeof(Color))]
public sealed class BoolToColorConverter : IValueConverter
{
    public Color TrueColor  { get; set; } = Colors.Green;
    public Color FalseColor { get; set; } = Colors.Gray;

    public object Convert(object value, Type t, object parameter, CultureInfo c)
    {
        bool isTrue = value is bool b && b;

        if (parameter is string param && param.Contains('|'))
        {
            var parts = param.Split('|');
            var hex   = isTrue ? parts[0] : parts[1];
            return (Color)ColorConverter.ConvertFromString(hex);
        }
        return isTrue ? TrueColor : FalseColor;
    }
    public object ConvertBack(object v, Type t, object p, CultureInfo c) => throw new NotImplementedException();
}

/// <summary>
/// Maps stick axis -1..+1 → canvas pixel so the dot centre sits within the well.
/// Formula: (v + 1) / 2 * (CanvasSize - DotSize)
/// Default matches original: 100px canvas, 12px dot → 0..88.
/// New Android-matched size: 160px canvas, 16px dot → 0..144.
/// </summary>
[ValueConversion(typeof(float), typeof(double))]
public sealed class StickToPixelConverter : IValueConverter
{
    public double CanvasSize { get; set; } = 160;
    public double DotSize    { get; set; } = 16;
    public bool   Invert     { get; set; }

    public object Convert(object value, Type t, object p, CultureInfo c)
    {
        float v = value is float f ? f : 0f;
        if (Invert) v = -v;
        return (v + 1f) / 2f * (CanvasSize - DotSize);
    }
    public object ConvertBack(object v, Type t, object p, CultureInfo c) => throw new NotSupportedException();
}

/// <summary>
/// Converts a 0..1 float → GridLength star for the FILLED bottom portion
/// of the vertical trigger bar.  value=0.75 → 0.75*
/// </summary>
[ValueConversion(typeof(float), typeof(GridLength))]
public sealed class FractionToStarConverter : IValueConverter
{
    public static readonly FractionToStarConverter Instance = new();

    public object Convert(object value, Type t, object p, CultureInfo c)
    {
        double v = value is float f ? Math.Clamp(f, 0f, 1f) : 0.0;
        // Ensure at least a hairline so the row always exists
        return new GridLength(Math.Max(v, 0.01), GridUnitType.Star);
    }
    public object ConvertBack(object v, Type t, object p, CultureInfo c) => throw new NotSupportedException();
}

/// <summary>
/// Converts a 0..1 float → GridLength star for the EMPTY top portion
/// of the vertical trigger bar.  value=0.75 → (1-0.75)=0.25*
/// </summary>
[ValueConversion(typeof(float), typeof(GridLength))]
public sealed class InvertedFractionConverter : IValueConverter
{
    public static readonly InvertedFractionConverter Instance = new();

    public object Convert(object value, Type t, object p, CultureInfo c)
    {
        double v = value is float f ? Math.Clamp(f, 0f, 1f) : 0.0;
        return new GridLength(Math.Max(1.0 - v, 0.01), GridUnitType.Star);
    }
    public object ConvertBack(object v, Type t, object p, CultureInfo c) => throw new NotSupportedException();
}
