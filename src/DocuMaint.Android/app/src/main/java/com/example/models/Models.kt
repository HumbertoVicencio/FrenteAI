package com.example.models

import com.squareup.moshi.JsonClass
import java.io.Serializable

data class User(
    val email: String,
    val role: String,
    val name: String,
    val token: String,
    val userId: String = "",
    val empresaId: String = "",
    val sites: List<SiteInfo> = emptyList(),
    // Todos los roles reales del usuario (rol de empresa + rol en cada faena), leídos
    // directamente del JWT. `role` (arriba) es solo el rol de EMPRESA — un usuario puede
    // además tener un rol distinto/adicional en una faena (ej. ValidadorDocumentos), y ese
    // rol solo existe como claim en el token, no en el campo `rol` de la respuesta de login.
    val roles: List<String> = emptyList(),
    // Faena activa embebida en el JWT (claim "FaenaId") — null si el usuario tiene más de
    // una faena y todavía no eligió ninguna (falta llamar a /api/auth/select-tenant).
    val faenaActualId: String? = null
) : Serializable {
    fun hasRole(roleName: String): Boolean = role == roleName || roles.contains(roleName)
}

data class Message(
    val id: String,
    val content: String,
    val sender: String, // "user" or "ai"
    val timestamp: String,
    val matchedDocuments: List<Document> = emptyList()
)

data class Document(
    val id: String,
    val title: String,
    val code: String,
    val equipment: String,
    val component: String,
    val category: String,
    val uploadDate: String,
    val fileSize: String,
    val status: String, // "Validado", "Pendiente", "Rechazado"
    val fragmentText: String = "" // Fragmento del manual usado por el LLM (solo en contexto de chat)
)

data class Category(
    val id: String,
    val name: String,
    val description: String = "",
    val isActive: Boolean = true,
    val documentCount: Int = 0
)

data class Equipment(
    val id: String,
    val code: String,
    val name: String,
    val location: String = "",
    val description: String = "",
    val isActive: Boolean = true,
    val componentCount: Int = 0,
    val documentCount: Int = 0
)

data class Component(
    val id: String,
    val equipmentId: String,
    val equipmentCode: String = "",
    val equipmentName: String = "",
    val code: String,
    val name: String,
    val isActive: Boolean = true,
    val documentCount: Int = 0
)

data class PendingDocument(
    val documentId: String,
    val versionId: String,
    val title: String,
    val fileName: String,
    val sizeBytes: Long,
    val versionNumber: Int,
    val categoryName: String,
    val equipmentCode: String,
    val equipmentName: String,
    val componentNames: List<String>,
    val createdBy: String,
    val createdAt: String
)

data class AdminDocument(
    val id: String,
    val fileName: String,
    val title: String,
    val equipmentCode: String,
    val equipmentName: String,
    val categoryName: String,
    val componentNames: String,
    val uploadDate: String,
    val status: String, // "Activo" | "Obsoleto" | "Pendiente"
    val versionNumber: Int,
    val versionId: String,
    val activeVersionDate: String
)

// Historial real de versiones de un documento (v1/v2/..., quién subió, quién validó, nota de
// rechazo), consumido al expandir "Ver historial" en Gestión de Documentos.
data class DocumentVersionHistoryEntry(
    val id: String,
    val versionNumber: Int,
    val status: String, // "Pending" | "Approved" | "Rejected" | "Archived" | "Deprecated"
    val notasValidacion: String?,
    val createdAt: String,
    val createdBy: String,
    val validationDate: String?,
    val validatedBy: String?
)

data class Empresa(
    val id: String,
    val name: String,
    val rut: String,
    val isActive: Boolean = true,
    val siteCount: Int = 0,
    val userCount: Int = 0
)

data class Faena(
    val id: String,
    val empresaId: String,
    val empresaName: String,
    val name: String,
    val location: String = "",
    val isActive: Boolean = true,
    val equipmentCount: Int = 0,
    val documentCount: Int = 0
)

data class AdminUserSite(
    val faenaId: String,
    val faenaName: String,
    val role: String
)

data class AdminUser(
    val id: String,
    val email: String,
    val fullName: String,
    val companyRole: String,
    val isActive: Boolean = true,
    val createdAt: String,
    val sites: List<AdminUserSite> = emptyList()
)

data class ManualUsageStat(
    val docTitle: String,
    val docCode: String,
    val queryCount: Int,
    val percentage: Float
)

data class AiQueryStat(
    val dayOfWeek: String, // "Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom"
    val queryCount: Int
)

// Consulta real a POST /api/qna/ask (QnaQueryLog en el backend) — usada por
// DataViewModel para calcular "Manuales más consultados por la IA" y "Consultas de
// técnicos en el período" (Dashboard admin > Análisis IA y Manuales).
data class QnaQueryLog(
    val id: String,
    val timestamp: String,
    val wasAnswered: Boolean,
    val citedDocuments: List<CitedDocument>
)

data class CitedDocument(
    val documentId: String,
    val documentTitle: String
)

data class QueryVolumeStat(
    val totalQueries: Int,
    val resolutionRatePercent: Int
)

// --- Backend API Response Models ---

/** Matches: { token, usuario: { id, email, nombre, rol, empresaId, faenas } } */
@JsonClass(generateAdapter = true)
data class LoginResponse(
    val token: String,
    val usuario: UserInfo
)

@JsonClass(generateAdapter = true)
data class UserInfo(
    val id: String,
    val email: String,
    val nombre: String,
    val rol: String,
    val empresaId: String,
    val faenas: List<SiteInfo> = emptyList()
)

@JsonClass(generateAdapter = true)
data class SiteInfo(
    val faenaId: String,
    val nombre: String,
    val rol: String
)

/** Decodifica el payload del JWT sin verificar firma (solo lectura — la firma ya la
 * validó el backend). Base para decodeJwtRoles/decodeJwtFaenaId. */
private fun decodeJwtPayload(token: String): org.json.JSONObject? {
    return try {
        val parts = token.split(".")
        if (parts.size < 2) return null
        var payloadB64 = parts[1].replace('-', '+').replace('_', '/')
        while (payloadB64.length % 4 != 0) payloadB64 += "="
        val payloadJson = String(android.util.Base64.decode(payloadB64, android.util.Base64.DEFAULT))
        org.json.JSONObject(payloadJson)
    } catch (e: Exception) {
        null
    }
}

/**
 * Decodifica los claims "role" del JWT. El backend agrega un claim "role" por cada rol
 * distinto del usuario (empresa + cada faena), así que System.IdentityModel.Tokens.Jwt los
 * serializa como arreglo JSON cuando hay más de uno, o como string simple si hay solo uno.
 */
private fun decodeJwtRoles(token: String): List<String> {
    val obj = decodeJwtPayload(token) ?: return emptyList()
    return when (val roleValue = obj.opt("role")) {
        is org.json.JSONArray -> (0 until roleValue.length()).map { roleValue.getString(it) }
        is String -> listOf(roleValue)
        else -> emptyList()
    }
}

/** Decodifica el claim "FaenaId" del JWT — ausente cuando el usuario tiene más de una
 * faena y todavía no llamó a /api/auth/select-tenant para elegir una. Internal (no
 * private): SessionManager.updateToken() (ViewModels.kt) también la usa tras un
 * select-tenant exitoso, para recalcular la faena activa sin repetir el login. */
internal fun decodeJwtFaenaId(token: String): String? {
    val obj = decodeJwtPayload(token) ?: return null
    return if (obj.has("FaenaId")) obj.getString("FaenaId") else null
}

/** Extension to convert backend LoginResponse -> app User model */
fun LoginResponse.toUser(): User = User(
    email = usuario.email,
    name = usuario.nombre,
    role = usuario.rol,
    token = token,
    userId = usuario.id,
    empresaId = usuario.empresaId,
    sites = usuario.faenas,
    roles = decodeJwtRoles(token),
    faenaActualId = decodeJwtFaenaId(token)
)
