package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import com.example.models.Document
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

@Entity(tableName = "chat_sessions")
data class ChatSessionEntity(
    @PrimaryKey val id: String,
    val userEmail: String,
    val title: String,
    val timestamp: Long,
    // Filtro de Equipo/Componente activo cuando se conversó en esta sesión — antes no se
    // guardaba nada acá, así que al reabrir una conversación (o volver a loguearse) los
    // filtros quedaban en blanco y las preguntas siguientes podían buscar en documentos de
    // otro equipo/componente distinto al que se venía consultando.
    val equipmentId: String? = null,
    val componentId: String? = null,
    // Faena activa al momento de crear la sesión — antes solo se guardaba userEmail, así que
    // un usuario con más de una faena veía sus conversaciones mezcladas al cambiar de faena
    // (una pregunta hecha en Faena Norte seguía apareciendo como "reciente" en Faena Sur).
    val faenaId: String? = null
)

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val content: String,
    val sender: String, // "user" or "ai"
    // Epoch millis, no un string "HH:mm" — antes se guardaba solo la hora formateada, así que
    // ORDER BY timestamp ordenaba alfabéticamente y una respuesta llegada justo después de
    // medianoche ("00:0x") quedaba ANTES que la pregunta que la originó ("23:5x") en vez de
    // después. El formato "HH:mm" para mostrar en pantalla se sigue calculando, pero recién al
    // convertir esta entidad al modelo Message de la UI (ver formatChatTimestamp en ViewModels.kt).
    val timestamp: Long,
    val matchedDocumentsJson: String?
)

class DocumentConverter {
    private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    private val type = Types.newParameterizedType(List::class.java, Document::class.java)
    private val adapter = moshi.adapter<List<Document>>(type)

    @TypeConverter
    fun fromString(value: String?): List<Document> {
        if (value.isNullOrEmpty()) return emptyList()
        return try {
            adapter.fromJson(value) ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }

    @TypeConverter
    fun toString(list: List<Document>?): String {
        if (list == null) return "[]"
        return adapter.toJson(list)
    }
}

@Entity(tableName = "user_profiles")
data class UserProfileEntity(
    @PrimaryKey val email: String,
    val name: String,
    val role: String,
    val receivePushNotifications: Boolean = true,
    val receiveEmailAlerts: Boolean = false,
    val receiveWeeklyReports: Boolean = true,
    val appTheme: String = "Oscuro"
)

@Entity(tableName = "downloaded_documents", primaryKeys = ["id", "userEmail"])
data class DownloadedDocumentEntity(
    val id: String,
    val userEmail: String,
    val title: String,
    val code: String,
    val equipment: String,
    val component: String,
    val category: String,
    val uploadDate: String,
    val fileSize: String,
    val status: String,
    val downloadedAt: Long = System.currentTimeMillis(),
    val localFilePath: String = "",
    val offlineContent: String = ""
)

// Registro de "visto recientemente" para el Dashboard operativo del Técnico — antes no
// existía ningún rastro de qué documento abrió el usuario y cuándo, solo si lo había
// descargado. Se actualiza (REPLACE) cada vez que PdfViewerDialog abre un documento, para
// que reabrirlo lo suba al tope de la lista. Espeja los mismos campos que Document/
// DownloadedDocumentEntity para poder reconstruir un Document completo al reabrir.
// faenaId entra en la clave compuesta (a diferencia de DownloadedDocumentEntity, que no lo
// necesita: el id de Document ya es único globalmente) porque "Últimos manuales abiertos"
// del Dashboard sí debe distinguir en qué faena se vio cada documento.
@Entity(tableName = "recently_viewed_documents", primaryKeys = ["id", "userEmail", "faenaId"])
data class RecentlyViewedDocumentEntity(
    val id: String,
    val userEmail: String,
    val faenaId: String,
    val title: String,
    val code: String,
    val equipment: String,
    val component: String,
    val category: String,
    val uploadDate: String,
    val fileSize: String,
    val status: String,
    val viewedAt: Long = System.currentTimeMillis()
)
