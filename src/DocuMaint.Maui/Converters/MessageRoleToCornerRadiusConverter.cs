using System.Globalization;
using DocuMaint.Maui.Models.Chat;

namespace DocuMaint.Maui.Converters;

public class MessageRoleToCornerRadiusConverter : IValueConverter
{
    public object? Convert(object? value, Type targetType, object? parameter, CultureInfo culture)
        => value is MessageRole role && role == MessageRole.User
            ? new CornerRadius(16, 4, 16, 16) : new CornerRadius(4, 16, 16, 16);

    public object? ConvertBack(object? value, Type targetType, object? parameter, CultureInfo culture)
        => throw new NotSupportedException();
}
