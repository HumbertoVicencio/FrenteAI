namespace DocuMaint.Domain.Entities;

// Registro real de cada pregunta hecha a POST /api/qna/ask — antes el endpoint era
// puramente stateless (sin esto no había forma honesta de mostrar "manuales más
// consultados por la IA" ni "consultas de técnicos en el período" en el dashboard admin,
// sin fabricar esos números).
public class QnaQueryLog : EntityBase
{
    public Guid EmpresaId { get; private set; }
    public Guid? FaenaId { get; private set; }
    public Guid UsuarioId { get; private set; }
    public Guid? EquipoId { get; private set; }
    public Guid? ComponenteId { get; private set; }
    // false cuando la búsqueda vectorial no encontró chunks y el LLM ni se llamó
    // (corto-circuito de "cero chunks" en QnaController.Ask).
    public bool FueRespondida { get; private set; }

    public ICollection<QnaQueryDocumentoCitado> DocumentosCitados { get; private set; } = new List<QnaQueryDocumentoCitado>();

    private QnaQueryLog() { }

    public static QnaQueryLog Crear(
        Guid empresaId,
        Guid? faenaId,
        Guid usuarioId,
        Guid? equipoId,
        Guid? componenteId,
        bool fueRespondida)
    {
        return new QnaQueryLog
        {
            EmpresaId = empresaId,
            FaenaId = faenaId,
            UsuarioId = usuarioId,
            EquipoId = equipoId,
            ComponenteId = componenteId,
            FueRespondida = fueRespondida
        };
    }

    public void AgregarDocumentoCitado(Guid documentoId, string documentoTitulo)
    {
        DocumentosCitados.Add(new QnaQueryDocumentoCitado(Id, documentoId, documentoTitulo));
    }
}
