namespace DocuMaint.Domain.Entities;

// Un documento citado en la respuesta de una consulta QnA — puede haber varios por
// QnaQueryLog (una respuesta suele citar más de un manual). DocumentoTitulo queda
// denormalizado a propósito: es el mismo título que ya trae el chunk de Pinecone en el
// momento de la consulta (QnaController.Ask), y para un log histórico interesa reflejar
// cómo se llamaba el documento en ese momento, no forzar un join contra su estado actual.
public class QnaQueryDocumentoCitado
{
    public Guid Id { get; private set; }
    public Guid QnaQueryLogId { get; private set; }
    public Guid DocumentoId { get; private set; }
    public string DocumentoTitulo { get; private set; } = null!;

    public QnaQueryLog QnaQueryLog { get; private set; } = null!;

    private QnaQueryDocumentoCitado() { }

    public QnaQueryDocumentoCitado(Guid qnaQueryLogId, Guid documentoId, string documentoTitulo)
    {
        Id = Guid.NewGuid();
        QnaQueryLogId = qnaQueryLogId;
        DocumentoId = documentoId;
        DocumentoTitulo = documentoTitulo;
    }
}
