namespace DocuMaint.Infrastructure.Services;

public class SmtpOptions
{
    public const string SectionName = "Smtp";
    public string Host { get; set; } = null!;
    public int Port { get; set; } = 587;
    public bool UseSsl { get; set; }
    public string Username { get; set; } = null!;
    public string Password { get; set; } = null!;
    public string SenderEmail { get; set; } = null!;
    public string SenderName { get; set; } = "DocuMaint";
}
