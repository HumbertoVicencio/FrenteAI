namespace DocuMaint.Infrastructure.Services;

public class PineconeOptions
{
    public const string SectionName = "Pinecone";
    public string ApiKey { get; set; } = null!;
    public string IndexHost { get; set; } = null!;
    public string DefaultNamespace { get; set; } = "documaint";
}
