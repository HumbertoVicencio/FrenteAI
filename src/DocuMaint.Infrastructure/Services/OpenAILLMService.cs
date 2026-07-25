using DocuMaint.Application.Interfaces;
using DocuMaint.Application.Models;
using Microsoft.Extensions.Logging;
using Microsoft.Extensions.Options;
using OpenAI;
using OpenAI.Chat;

namespace DocuMaint.Infrastructure.Services;

public class OpenAILLMService : ILLMService
{
    private readonly OpenAIClient _client;
    private readonly string _model;
    private readonly ILogger<OpenAILLMService> _logger;

    public OpenAILLMService(
        OpenAIClient client,
        IOptions<EmbeddingOptions> options,
        ILogger<OpenAILLMService> logger)
    {
        _client = client;
        _model = options.Value.ChatModel;
        _logger = logger;
    }

    private static readonly string FrenteAISystemPrompt = LoadSystemPrompt();

    private static string LoadSystemPrompt()
    {
        using var stream = typeof(OpenAILLMService).Assembly
            .GetManifestResourceStream("DocuMaint.Infrastructure.Prompts.FrenteAISystemPrompt.txt");
        if (stream is null) return "Eres FrenteAI, un asistente técnico experto para mantenimiento minero.";
        using var reader = new StreamReader(stream);
        return reader.ReadToEnd();
    }

    public async Task<ChatResponse> GenerateAnswerAsync(
        string systemPrompt, string userQuestion, List<RetrievedChunk> contextChunks,
        List<MessageHistory>? historial = null, CancellationToken ct = default)
    {
        var contextBlock = contextChunks is { Count: > 0 }
            ? "FRAGMENTOS DE CONTEXTO DEL MANUAL TÉCNICO:\n" +
              string.Join("\n---\n", contextChunks.Select((c, i) =>
                  $"[Fragmento {i + 1} | Documento: {c.DocumentoTitulo ?? "Sin título"} | Equipo: {c.EquipoNombre ?? "N/A"}]\n{c.Texto ?? ""}"))
            : string.Empty;

        var userMessage = contextBlock.Length > 0
            ? $"{contextBlock}\n\nPREGUNTA DEL USUARIO: {userQuestion}\n\nResponde ÚNICAMENTE con base en los fragmentos anteriores."
            : userQuestion;

        var messages = new List<ChatMessage>
        {
            new SystemChatMessage(FrenteAISystemPrompt)
        };

        if (historial is { Count: > 0 })
        {
            var ventana = historial.TakeLast(4);
            _logger.LogInformation("LLM: agregando {Count} mensajes de historial (ventana: últimos 4)",
                ventana.Count());

            foreach (var msg in ventana)
            {
                if (string.IsNullOrWhiteSpace(msg.Content)) continue;

                if (string.Equals(msg.Role, "assistant", StringComparison.OrdinalIgnoreCase))
                    messages.Add(new AssistantChatMessage(msg.Content));
                else
                    messages.Add(new UserChatMessage(msg.Content));
            }
        }

        messages.Add(new UserChatMessage(userMessage));

        _logger.LogInformation("LLM: enviando prompt a {Model} con {Chunks} fragmentos",
            _model, contextChunks?.Count ?? 0);

        try
        {
            var response = await _client.GetChatClient(_model)
                .CompleteChatAsync(messages, cancellationToken: ct);

            var completion = response?.Value;
            if (completion is null)
            {
                _logger.LogError("LLM: respuesta nula de OpenAI");
                return new ChatResponse { AnswerText = "[Error: no se recibió respuesta del modelo]" };
            }

            var answer = completion.Content?.Count > 0
                ? completion.Content[0].Text
                : null;

            if (string.IsNullOrWhiteSpace(answer))
            {
                _logger.LogWarning("LLM: respuesta vacía o no textual. Content count: {Count}",
                    completion.Content?.Count ?? 0);
                answer = "[El modelo no generó una respuesta textual]";
            }

            _logger.LogInformation("LLM: respuesta generada ({Tokens} tokens aprox.)",
                completion.Usage?.TotalTokenCount ?? 0);

            return new ChatResponse { AnswerText = answer };
        }
        catch (OperationCanceledException)
        {
            throw;
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "LLM: error llamando a OpenAI ({Model})", _model);
            return new ChatResponse
            {
                AnswerText = $"[Error al comunicarse con el modelo: {ex.Message}]"
            };
        }
    }
}
