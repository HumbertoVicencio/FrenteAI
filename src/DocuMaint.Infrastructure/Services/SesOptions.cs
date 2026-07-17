namespace DocuMaint.Infrastructure.Services;

public class SesOptions
{
    public const string SectionName = "Ses";
    public string Region { get; set; } = "us-east-1";
    public string SenderEmail { get; set; } = null!;
}
