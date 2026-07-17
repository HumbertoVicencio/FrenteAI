using System.Globalization;
using DocuMaint.Maui.Models.Chat;

namespace DocuMaint.Maui.Converters;

public class MessageRoleToBackgroundConverter : IValueConverter
{
    public object? Convert(object? value, Type targetType, object? parameter, CultureInfo culture)
        => value is MessageRole role && role == MessageRole.User
            ? Color.FromArgb("#6C5CE7")
            : Color.FromArgb("#EFEEF5");

    public object? ConvertBack(object? value, Type targetType, object? parameter, CultureInfo culture)
        => throw new NotSupportedException();
}
