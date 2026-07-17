using System.Globalization;
using DocuMaint.Maui.Models.Chat;

namespace DocuMaint.Maui.Converters;

public class MessageRoleToAlignmentConverter : IValueConverter
{
    public object? Convert(object? value, Type targetType, object? parameter, CultureInfo culture)
        => value is MessageRole role ? (role == MessageRole.User ? LayoutOptions.End : LayoutOptions.Start) : LayoutOptions.Start;

    public object? ConvertBack(object? value, Type targetType, object? parameter, CultureInfo culture)
        => throw new NotSupportedException();
}
