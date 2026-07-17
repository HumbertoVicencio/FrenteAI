namespace DocuMaint.Infrastructure.Services;

public class EmbeddingOptions
{
    public const string SectionName = "Embedding";
    public string Model { get; set; } = "text-embedding-3-small";
    public string ChatModel { get; set; } = "gpt-4o-mini";
}
