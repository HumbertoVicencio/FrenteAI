using System.Globalization;
using DocuMaint.Maui.Models.Chat;

namespace DocuMaint.Maui.Converters;

public class MessageStatusToVisibilityConverter : IValueConverter
{
    public object? Convert(object? value, Type targetType, object? parameter, CultureInfo culture)
        => value is MessageStatus status && status != MessageStatus.Error;

    public object? ConvertBack(object? value, Type targetType, object? parameter, CultureInfo culture)
        => throw new NotSupportedException();
}
