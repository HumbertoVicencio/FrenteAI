namespace DocuMaint.Application.Options;

public class IngestionChannelOptions
{
    public const string SectionName = "IngestionChannel";
    public int Capacity { get; set; } = 256;
}
