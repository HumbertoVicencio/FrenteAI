using CommunityToolkit.Mvvm.ComponentModel;

namespace DocuMaint.Maui.Models.Chat;

public enum MessageRole
{
    User,
    Assistant
}

public enum MessageStatus
{
    Sending,
    Sent,
    Error
}

public partial class ChatMessage : ObservableObject
{
    [ObservableProperty]
    private string _texto = string.Empty;

    [ObservableProperty]
    private DateTime _timestamp;

    [ObservableProperty]
    private MessageRole _role;

    [ObservableProperty]
    private MessageStatus _status;

    public bool IsUser => Role == MessageRole.User;
    public bool IsAssistant => Role == MessageRole.Assistant;

    public static ChatMessage CreateUser(string texto)
    {
        return new ChatMessage
        {
            Texto = texto,
            Timestamp = DateTime.Now,
            Role = MessageRole.User,
            Status = MessageStatus.Sending
        };
    }

    public static ChatMessage CreateAssistant(string texto)
    {
        return new ChatMessage
        {
            Texto = texto,
            Timestamp = DateTime.Now,
            Role = MessageRole.Assistant,
            Status = MessageStatus.Sent
        };
    }

    public static ChatMessage CreateError(string mensaje)
    {
        return new ChatMessage
        {
            Texto = mensaje,
            Timestamp = DateTime.Now,
            Role = MessageRole.Assistant,
            Status = MessageStatus.Error
        };
    }
}
