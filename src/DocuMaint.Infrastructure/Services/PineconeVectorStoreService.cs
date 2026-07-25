using System.Net.Http.Json;
using System.Text.Json;
using System.Text.Json.Serialization;
using DocuMaint.Application.Interfaces;
using DocuMaint.Application.Models;
using DocuMaint.Domain.Constants;
using Microsoft.Extensions.Logging;
using Microsoft.Extensions.Options;

namespace DocuMaint.Infrastructure.Services;

public class PineconeVectorStoreService : IVectorStoreService
{
    private readonly HttpClient _http;
    private readonly ILogger<PineconeVectorStoreService> _logger;
    private readonly string _ns;

    private static readonly JsonSerializerOptions JsonOptions = new()
    {
        PropertyNamingPolicy = JsonNamingPolicy.CamelCase,
        DefaultIgnoreCondition = JsonIgnoreCondition.WhenWritingNull
    };

    public PineconeVectorStoreService(
        IHttpClientFactory httpFactory,
        IOptions<PineconeOptions> options,
        ILogger<PineconeVectorStoreService> logger)
    {
        var opts = options.Value;
        _ns = opts.DefaultNamespace;
        _logger = logger;
        _http = httpFactory.CreateClient("Pinecone");
    }

    public async Task UpsertarLoteAsync(
        VectorMetadata metadata,
        List<float[]> embeddings,
        List<TextChunk> chunks,
        CancellationToken ct = default)
    {
        var vectors = new List<object>();
        for (int i = 0; i < embeddings.Count; i++)
        {
            var chunk = chunks[i];

            var meta = new Dictionary<string, object>
            {
                ["texto"] = chunk.Texto,
                ["documentoId"] = metadata.DocumentoId.ToString(),
                ["versionId"] = metadata.VersionId.ToString(),
                ["categoriaId"] = metadata.CategoriaId.ToString(),
                ["equipoId"] = metadata.EquipoId.ToString(),
                ["componentesIds"] = metadata.ComponentesIds.Select(c => c.ToString()).ToArray(),
                ["empresaId"] = metadata.EmpresaId.ToString(),
                ["esCorporativo"] = metadata.EsCorporativo,
                ["documentoTitulo"] = metadata.DocumentoTitulo,
                ["equipoNombre"] = metadata.EquipoNombre,
                ["chunkIndice"] = chunk.Indice,
                ["vectorNamespaceId"] = metadata.VectorNamespaceId,
                ["estado"] = VectorStateConstants.Active
            };

            if (metadata.FaenaId.HasValue)
                meta["faenaId"] = metadata.FaenaId.Value.ToString();

            vectors.Add(new
            {
                id = $"{metadata.VectorNamespaceId}_chunk{chunk.Indice}",
                values = embeddings[i].Select(v => (double)v).ToArray(),
                metadata = meta
            });
        }

        var payload = new { vectors, @namespace = _ns };

        _logger.LogInformation(
            "Pinecone upsert: {Count} vectores, namespace={Ns}, doc={Titulo}, " +
            "empresa={Empresa}, equipo={Equipo}, componentes=[{Comp}]",
            embeddings.Count, metadata.VectorNamespaceId, metadata.DocumentoTitulo,
            metadata.EmpresaId, metadata.EquipoId,
            string.Join(",", metadata.ComponentesIds));

        var resp = await _http.PostAsJsonAsync("/vectors/upsert", payload, JsonOptions, ct);
        await EnsureSuccessAsync(resp, "Upsert");
    }

    public Task UpsertarAsync(
        VectorMetadata metadata, float[] embedding, string textoChunk, CancellationToken ct = default)
    {
        var chunk = new TextChunk
        {
            Indice = metadata.ChunkIndice,
            Texto = textoChunk,
            InicioCaracter = 0,
            FinCaracter = textoChunk.Length
        };
        return UpsertarLoteAsync(metadata, new List<float[]> { embedding },
            new List<TextChunk> { chunk }, ct);
    }

    public async Task EliminarPorNamespaceAsync(
        string vectorNamespaceId, CancellationToken ct = default)
    {
        _logger.LogInformation("Pinecone delete: namespace={Ns}", vectorNamespaceId);

        var payload = new
        {
            @namespace = _ns,
            filter = new Dictionary<string, object>
            {
                ["vectorNamespaceId"] = new Dictionary<string, string>
                {
                    ["$eq"] = vectorNamespaceId
                }
            }
        };

        var resp = await _http.PostAsJsonAsync("/vectors/delete", payload, JsonOptions, ct);
        await EnsureSuccessAsync(resp, "Delete");
    }

    public async Task<List<RetrievedChunk>> BuscarAsync(
        float[] queryEmbedding, RagQueryFilter filter, int topK = 5, CancellationToken ct = default)
    {
        var pineconeFilter = ConstruirFiltro(filter);

        var payload = new
        {
            vector = queryEmbedding.Select(v => (double)v).ToArray(),
            topK,
            includeMetadata = true,
            includeValues = false,
            @namespace = _ns,
            filter = pineconeFilter
        };

        _logger.LogInformation(
            "Pinecone query: empresa={Empresa}, equipo={Equipo}, componente={Componente}, topK={TopK}",
            filter.EmpresaId, filter.EquipoId, filter.ComponenteId, topK);

        var resp = await _http.PostAsJsonAsync("/query", payload, JsonOptions, ct);
        await EnsureSuccessAsync(resp, "Query");

        var rawJson = await resp.Content.ReadAsStringAsync(ct);
        var result = JsonSerializer.Deserialize<PineconeQueryResponse>(rawJson, JsonOptions);

        if (result?.Matches is null || result.Matches.Count == 0)
        {
            _logger.LogWarning("Pinecone query: 0 matches encontrados");
            return new List<RetrievedChunk>();
        }

        var chunks = result.Matches
            .OrderByDescending(m => m.Score)
            .Select(m => new RetrievedChunk
            {
                VectorId = m.Id ?? "",
                Texto = GetMetaString(m.Metadata, "texto"),
                Score = m.Score ?? 0f,
                DocumentoTitulo = GetMetaString(m.Metadata, "documentoTitulo"),
                DocumentoId = Guid.TryParse(GetMetaString(m.Metadata, "documentoId"), out var docId)
                    ? docId : Guid.Empty,
                EquipoNombre = GetMetaString(m.Metadata, "equipoNombre"),
                EsCorporativo = GetMetaBool(m.Metadata, "esCorporativo")
            })
            .ToList();

        _logger.LogInformation(
            "Pinecone query: {Count} matches (scores: {Scores})",
            chunks.Count,
            string.Join(", ", chunks.Select(c => $"{c.Score:F3}")));

        return chunks;
    }

    private static object ConstruirFiltro(RagQueryFilter filter)
    {
        var andClauses = new List<object>
        {
            new Dictionary<string, object>
            {
                ["empresaId"] = new Dictionary<string, string>
                {
                    ["$eq"] = filter.EmpresaId.ToString()
                }
            },
            new Dictionary<string, object>
            {
                ["estado"] = new Dictionary<string, string>
                {
                    ["$eq"] = VectorStateConstants.Active
                }
            }
        };

        if (filter.FaenaId.HasValue)
        {
            andClauses.Add(new Dictionary<string, object>
            {
                ["$or"] = new[]
                {
                    new Dictionary<string, object>
                    {
                        ["faenaId"] = new Dictionary<string, string>
                        {
                            ["$eq"] = filter.FaenaId.Value.ToString()
                        }
                    },
                    new Dictionary<string, object>
                    {
                        ["esCorporativo"] = true
                    }
                }
            });
        }

        if (filter.EquipoId.HasValue)
        {
            andClauses.Add(new Dictionary<string, object>
            {
                ["equipoId"] = new Dictionary<string, string>
                {
                    ["$eq"] = filter.EquipoId.Value.ToString()
                }
            });
        }

        if (filter.ComponenteId.HasValue)
        {
            andClauses.Add(new Dictionary<string, object>
            {
                ["componentesIds"] = new Dictionary<string, object>
                {
                    ["$in"] = new[] { filter.ComponenteId.Value.ToString() }
                }
            });
        }

        return new Dictionary<string, object> { ["$and"] = andClauses };
    }

    private static string GetMetaString(
        Dictionary<string, JsonElement>? meta, string key)
    {
        if (meta is null || !meta.TryGetValue(key, out var el)) return "";
        return el.ValueKind == JsonValueKind.String ? el.GetString() ?? "" : el.GetRawText();
    }

    private static bool GetMetaBool(
        Dictionary<string, JsonElement>? meta, string key)
    {
        if (meta is null || !meta.TryGetValue(key, out var el)) return false;
        return el.ValueKind is JsonValueKind.True or JsonValueKind.False && el.GetBoolean();
    }

    private async Task EnsureSuccessAsync(
        HttpResponseMessage resp, string operation)
    {
        if (resp.IsSuccessStatusCode) return;

        var body = await resp.Content.ReadAsStringAsync();
        _logger.LogError("Pinecone {Op} error {Status}: {Body}",
            operation, (int)resp.StatusCode, body);
        resp.EnsureSuccessStatusCode();
    }

    private class PineconeQueryResponse
    {
        [JsonPropertyName("matches")]
        public List<PineconeMatch>? Matches { get; set; }
    }

    private class PineconeMatch
    {
        [JsonPropertyName("id")]
        public string? Id { get; set; }

        [JsonPropertyName("score")]
        public float? Score { get; set; }

        [JsonPropertyName("values")]
        public List<double>? Values { get; set; }

        [JsonPropertyName("metadata")]
        public Dictionary<string, JsonElement>? Metadata { get; set; }
    }

    public async Task ActualizarEstadoAsync(string vectorNamespaceId, string nuevoEstado, CancellationToken ct = default)
    {
        _logger.LogInformation("Pinecone update: namespace={Ns} -> estado={Estado}",
            vectorNamespaceId, nuevoEstado);

        try
        {
            var filterObj = new Dictionary<string, object>
            {
                ["vectorNamespaceId"] = new Dictionary<string, string>
                {
                    ["$eq"] = vectorNamespaceId
                }
            };

            var dummyVector = new double[1536];
            var fetchPayload = new
            {
                vector = dummyVector,
                filter = filterObj,
                topK = 1000,
                includeValues = true,
                includeMetadata = true,
                @namespace = _ns
            };

            var resp = await _http.PostAsJsonAsync("/query", fetchPayload, JsonOptions, ct);
            await EnsureSuccessAsync(resp, "FetchMetadata");

            var rawJson = await resp.Content.ReadAsStringAsync(ct);
            var result = JsonSerializer.Deserialize<PineconeQueryResponse>(rawJson, JsonOptions);

            if (result?.Matches is null || result.Matches.Count == 0)
            {
                _logger.LogWarning("Pinecone update: 0 vectores encontrados para ns={Ns}", vectorNamespaceId);
                return;
            }

            _logger.LogInformation("Pinecone update: recuperados {Count} vectores para actualizar",
                result.Matches.Count);

            var vectors = new List<object>();
            foreach (var match in result.Matches)
            {
                if (string.IsNullOrEmpty(match.Id) || match.Values is null) continue;

                var meta = CloneMetadata(match.Metadata);
                meta["estado"] = nuevoEstado;

                vectors.Add(new
                {
                    id = match.Id,
                    values = match.Values,
                    metadata = meta
                });
            }

            if (vectors.Count == 0) return;

            var upsertPayload = new { vectors, @namespace = _ns };
            var upsertResp = await _http.PostAsJsonAsync("/vectors/upsert", upsertPayload, JsonOptions, ct);
            await EnsureSuccessAsync(upsertResp, "UpdateMetadata");

            _logger.LogInformation("Pinecone update: {Count} vectores actualizados a '{Estado}'",
                vectors.Count, nuevoEstado);
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Pinecone update: error actualizando ns={Ns} -> {Estado}",
                vectorNamespaceId, nuevoEstado);
            throw;
        }
    }

    private static Dictionary<string, object> CloneMetadata(
        Dictionary<string, JsonElement>? meta)
    {
        var result = new Dictionary<string, object>();
        if (meta is null) return result;

        foreach (var kv in meta)
        {
            result[kv.Key] = kv.Value.ValueKind switch
            {
                JsonValueKind.String => kv.Value.GetString()!,
                JsonValueKind.Number => kv.Value.TryGetInt64(out var l)
                    ? (l <= int.MaxValue && l >= int.MinValue ? (object)(int)l : l)
                    : kv.Value.GetDouble(),
                JsonValueKind.True => true,
                JsonValueKind.False => false,
                JsonValueKind.Array => kv.Value.EnumerateArray()
                    .Select(e => e.GetString()!).ToArray(),
                _ => kv.Value.GetRawText()
            };
        }
        return result;
    }
}
