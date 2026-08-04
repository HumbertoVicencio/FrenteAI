package com.example.data.network

import com.example.models.*
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.RequestBody
import okhttp3.ResponseBody
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.*

// ---- Request Models ----

@JsonClass(generateAdapter = true)
data class LoginRequest(
    val email: String,
    val password: String       // matches backend LoginRequestDto.Password
)

@JsonClass(generateAdapter = true)
data class ChatRequest(
    val question: String,      // matches backend QaRequestDto.Question
    val equipmentId: String? = null,
    val componentId: String? = null,
    val history: List<ChatHistoryItem>? = null
)

@JsonClass(generateAdapter = true)
data class ChatHistoryItem(
    val role: String,          // "user" or "assistant"
    val content: String
)

@JsonClass(generateAdapter = true)
data class ChatApiResponse(
    val answer: String,
    val sources: List<ChatSource> = emptyList()
)

@JsonClass(generateAdapter = true)
data class ChatSource(
    val documentTitle: String,
    val documentoId: String? = null,   // UUID del documento real en el backend
    val equipmentName: String,
    val fragmentText: String
)

// Contrato de error consistente en todo el backend (GlobalExceptionMiddleware.cs):
// { "error": { "code": "...", "message": "..." } }. Se usa para mostrar el mensaje real
// del servidor en vez del texto genérico de HttpException ("HTTP 422 Unprocessable Entity").
@JsonClass(generateAdapter = true)
data class ApiErrorEnvelope(
    val error: ApiErrorDetail? = null
)

@JsonClass(generateAdapter = true)
data class ApiErrorDetail(
    val code: String? = null,
    val message: String? = null
)

@JsonClass(generateAdapter = true)
data class ComponentSummaryDto(
    val id: String,
    val code: String,
    val name: String
)

@JsonClass(generateAdapter = true)
data class ApprovedDocumentDto(
    val documentoId: String,
    val versionId: String,
    val title: String,
    val fileName: String,
    val sizeBytes: Long,
    val versionNumber: Int,
    val approvalDate: String,
    val categoryName: String,
    val categoryId: String,
    val equipmentCode: String,
    val equipmentName: String,
    val equipmentId: String,
    val components: List<ComponentSummaryDto> = emptyList()
)

// Respuesta real de POST /api/documentos/upload (ver DocumentDto.cs del backend).
// Solo se declaran los campos que realmente usamos; Moshi ignora el resto del JSON.
@JsonClass(generateAdapter = true)
data class DocumentDto(
    val id: String,
    val title: String
)

// ---- Retrofit Interfaces ----

interface AuthApiService {
    @POST("api/auth/login")
    suspend fun login(
        @Body request: LoginRequest
    ): LoginResponse

    @POST("api/auth/invitar")
    suspend fun invitarUsuario(
        @Header("Authorization") token: String,
        @Body request: InvitarUsuarioRequestBody
    ): InvitarUsuarioResultApiDto

    // Faenas asignadas al usuario autenticado (no admin-gated, a diferencia de
    // FaenasApiService.getFaenas) — usado por la pantalla "Selecciona tu faena".
    @GET("api/auth/mis-faenas")
    suspend fun misFaenas(
        @Header("Authorization") token: String
    ): List<FaenaApiDto>

    @POST("api/auth/select-tenant")
    suspend fun selectTenant(
        @Header("Authorization") token: String,
        @Body request: SelectTenantRequestBody
    ): SelectTenantResponse
}

@JsonClass(generateAdapter = true)
data class SelectTenantRequestBody(val siteId: String)

@JsonClass(generateAdapter = true)
data class SelectTenantResponse(val token: String)

@JsonClass(generateAdapter = true)
data class InvitarUsuarioRequestBody(
    val email: String,
    val fullName: String,
    val siteId: String,
    // UserRole enum del backend serializado como entero (no hay JsonStringEnumConverter
    // configurado): SysAdmin=1, AdminEmpresa=2, AdminDocumentos=3, ValidadorDocumentos=4,
    // Tecnico=5, VisualizadorDocumento=6.
    val role: Int
)

@JsonClass(generateAdapter = true)
data class InvitarUsuarioResultApiDto(
    val userId: String,
    val email: String,
    val emailEnviado: Boolean
)

interface QnaApiService {
    @POST("api/qna/ask")
    suspend fun ask(
        @Header("Authorization") token: String,
        @Header("X-Faena-Id") faenaId: String? = null,
        @Body request: ChatRequest
    ): ChatApiResponse

    // Log real de consultas (Perfil admin > Análisis IA y Manuales > "Manuales más
    // consultados" / "Consultas de técnicos en el período") — solo AdminDocumentos/
    // ValidadorDocumentos/AdminEmpresa/SysAdmin, el backend responde 403 al resto.
    @GET("api/qna/logs")
    suspend fun getQnaLogs(
        @Header("Authorization") token: String
    ): List<QnaQueryLogApiDto>
}

@JsonClass(generateAdapter = true)
data class QnaQueryLogApiDto(
    val id: String,
    val fechaConsulta: String,
    val fueRespondida: Boolean,
    val documentosCitados: List<DocumentoCitadoApiDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class DocumentoCitadoApiDto(
    val documentoId: String,
    val documentoTitulo: String
)

@JsonClass(generateAdapter = true)
data class EquipmentDto(
    val id: String,
    val code: String?,
    val name: String?,
    val location: String? = null,
    val description: String? = null,
    val isActive: Boolean = true,
    val componentCount: Int = 0,
    val documentCount: Int = 0
)

@JsonClass(generateAdapter = true)
data class ComponentDto(
    val id: String,
    val equipmentId: String,
    val equipmentCode: String? = null,
    val equipmentName: String? = null,
    val code: String?,
    val name: String?,
    val isActive: Boolean = true,
    val documentCount: Int = 0
)

interface DocumentsApiService {
    @GET("api/documentos")
    suspend fun getDocuments(
        @Header("Authorization") token: String,
        @Query("query") query: String? = null
    ): List<ApprovedDocumentDto>

    /** Trae solo documentos aprobados nuevos/modificados desde [desde] (o todos si es null). */
    @GET("api/documentos/sincronizar")
    suspend fun getDocumentosSincronizar(
        @Header("Authorization") token: String,
        @Query("desde") desde: String? = null
    ): List<ApprovedDocumentDto>

    @Multipart
    @POST("api/documentos/upload")
    suspend fun uploadDocument(
        @Header("Authorization") token: String,
        @Part pdfFile: MultipartBody.Part,
        @Part("metadata") metadata: RequestBody
    ): DocumentDto

    @DELETE("api/documentos/{id}")
    suspend fun deleteDocument(
        @Header("Authorization") token: String,
        @Path("id") id: String
    )

    /** Descarga el PDF original del documento por su documentoId (UUID del backend). */
    @Streaming
    @GET("api/documentos/{documentoId}/pdf")
    suspend fun downloadDocumentPdf(
        @Header("Authorization") token: String,
        @Path("documentoId") documentoId: String
    ): ResponseBody

    // ---- Validación de documentos (rol ValidadorDocumentos) ----

    @GET("api/documentos/pendientes")
    suspend fun getPendientes(
        @Header("Authorization") token: String
    ): List<PendingDocumentApiDto>

    @POST("api/documentos/versiones/{versionId}/aprobar")
    suspend fun aprobarVersion(
        @Header("Authorization") token: String,
        @Path("versionId") versionId: String,
        @Body request: ApproveRejectRequestBody
    ): DocumentVersionApiDto

    @POST("api/documentos/versiones/{versionId}/rechazar")
    suspend fun rechazarVersion(
        @Header("Authorization") token: String,
        @Path("versionId") versionId: String,
        @Body request: ApproveRejectRequestBody
    ): DocumentVersionApiDto

    /** Descarga el PDF de una versión específica (para previsualizar antes de aprobar/rechazar). */
    @Streaming
    @GET("api/documentos/{versionId}/descargar")
    suspend fun descargarVersionPdf(
        @Header("Authorization") token: String,
        @Path("versionId") versionId: String
    ): ResponseBody
}

@JsonClass(generateAdapter = true)
data class PendingDocumentApiDto(
    val documentoId: String,
    val versionId: String,
    val title: String,
    val fileName: String,
    val sizeBytes: Long,
    val versionNumber: Int,
    val categoryName: String,
    val equipmentCode: String,
    val equipmentName: String,
    val components: List<ComponentSummaryDto> = emptyList(),
    val createdBy: String,
    val createdAt: String
)

@JsonClass(generateAdapter = true)
data class ApproveRejectRequestBody(
    val notas: String? = null
)

// Respuesta real de aprobar/rechazar (DocumentVersionDto del backend). Solo se declaran
// los campos que usamos para confirmar éxito; Moshi ignora el resto del JSON.
@JsonClass(generateAdapter = true)
data class DocumentVersionApiDto(
    val id: String,
    val status: String
)

@JsonClass(generateAdapter = true)
data class EquipmentRequestBody(
    val code: String,
    val name: String,
    val location: String? = null
)

interface EquiposApiService {
    @GET("api/equipos")
    suspend fun getEquipos(
        @Header("Authorization") token: String,
        @Query("incluirInactivos") incluirInactivos: Boolean = false
    ): List<EquipmentDto>

    @POST("api/equipos")
    suspend fun createEquipo(
        @Header("Authorization") token: String,
        @Body request: EquipmentRequestBody
    ): EquipmentDto

    @PUT("api/equipos/{id}")
    suspend fun updateEquipo(
        @Header("Authorization") token: String,
        @Path("id") id: String,
        @Body request: EquipmentRequestBody
    ): EquipmentDto

    @DELETE("api/equipos/{id}")
    suspend fun deleteEquipo(
        @Header("Authorization") token: String,
        @Path("id") id: String
    )

    @POST("api/equipos/{id}/activar")
    suspend fun activarEquipo(
        @Header("Authorization") token: String,
        @Path("id") id: String
    ): EquipmentDto
}

@JsonClass(generateAdapter = true)
data class CreateComponentRequestBody(
    val equipmentId: String,
    val code: String,
    val name: String
)

@JsonClass(generateAdapter = true)
data class UpdateComponentRequestBody(
    val code: String,
    val name: String
)

interface ComponentesApiService {
    @GET("api/componentes")
    suspend fun getComponentes(
        @Header("Authorization") token: String,
        @Query("equipoId") equipoId: String? = null,
        @Query("incluirInactivos") incluirInactivos: Boolean = false
    ): List<ComponentDto>

    @POST("api/componentes")
    suspend fun createComponente(
        @Header("Authorization") token: String,
        @Body request: CreateComponentRequestBody
    ): ComponentDto

    @PUT("api/componentes/{id}")
    suspend fun updateComponente(
        @Header("Authorization") token: String,
        @Path("id") id: String,
        @Body request: UpdateComponentRequestBody
    ): ComponentDto

    @DELETE("api/componentes/{id}")
    suspend fun deleteComponente(
        @Header("Authorization") token: String,
        @Path("id") id: String
    )

    @POST("api/componentes/{id}/activar")
    suspend fun activarComponente(
        @Header("Authorization") token: String,
        @Path("id") id: String
    ): ComponentDto
}

@JsonClass(generateAdapter = true)
data class CategoryApiDto(
    val id: String,
    val name: String,
    val description: String? = null,
    val isActive: Boolean = true,
    val documentCount: Int = 0
)

@JsonClass(generateAdapter = true)
data class CategoryRequestBody(
    val name: String,
    val description: String? = null
)

interface CategoriasApiService {
    @GET("api/categorias")
    suspend fun getCategorias(
        @Header("Authorization") token: String,
        @Query("incluirInactivos") incluirInactivos: Boolean = false
    ): List<CategoryApiDto>

    @POST("api/categorias")
    suspend fun createCategoria(
        @Header("Authorization") token: String,
        @Body request: CategoryRequestBody
    ): CategoryApiDto

    @PUT("api/categorias/{id}")
    suspend fun updateCategoria(
        @Header("Authorization") token: String,
        @Path("id") id: String,
        @Body request: CategoryRequestBody
    ): CategoryApiDto

    @DELETE("api/categorias/{id}")
    suspend fun deleteCategoria(
        @Header("Authorization") token: String,
        @Path("id") id: String
    )

    @POST("api/categorias/{id}/activar")
    suspend fun activarCategoria(
        @Header("Authorization") token: String,
        @Path("id") id: String
    ): CategoryApiDto
}

@JsonClass(generateAdapter = true)
data class AdminDocumentApiDto(
    val id: String,
    val fileName: String,
    val title: String,
    val equipmentCode: String,
    val equipmentName: String,
    val categoryName: String,
    val componentNames: String,
    val uploadDate: String,
    val status: String,
    val versionNumber: Int,
    val versionId: String,
    val activeVersionDate: String
)

@JsonClass(generateAdapter = true)
data class DocumentVersionHistoryApiDto(
    val id: String,
    val versionNumber: Int,
    val status: String,
    val notasValidacion: String?,
    val createdAt: String,
    val createdBy: String,
    val validationDate: String?,
    val validatedBy: String?
)

interface AdminDocumentosApiService {
    @GET("api/admin/documentos")
    suspend fun listar(
        @Header("Authorization") token: String,
        @Query("skip") skip: Int = 0,
        @Query("take") take: Int = 50
    ): List<AdminDocumentApiDto>

    @GET("api/admin/documentos/{id}/historial")
    suspend fun historial(
        @Header("Authorization") token: String,
        @Path("id") id: String
    ): List<DocumentVersionHistoryApiDto>

    @POST("api/admin/documentos/{id}/obsoletizar")
    suspend fun obsoletizar(
        @Header("Authorization") token: String,
        @Path("id") id: String
    )

    @POST("api/admin/documentos/{id}/reactivar")
    suspend fun reactivar(
        @Header("Authorization") token: String,
        @Path("id") id: String
    )
}

@JsonClass(generateAdapter = true)
data class EmpresaApiDto(
    val id: String,
    val name: String,
    val rut: String,
    val isActive: Boolean = true,
    val createdAt: String,
    val siteCount: Int = 0,
    val userCount: Int = 0
)

@JsonClass(generateAdapter = true)
data class EmpresaRequestBody(
    val name: String,
    val rut: String
)

interface EmpresasApiService {
    @GET("api/empresas")
    suspend fun getEmpresas(@Header("Authorization") token: String): List<EmpresaApiDto>

    @POST("api/empresas")
    suspend fun createEmpresa(
        @Header("Authorization") token: String,
        @Body request: EmpresaRequestBody
    ): EmpresaApiDto

    @PUT("api/empresas/{id}")
    suspend fun updateEmpresa(
        @Header("Authorization") token: String,
        @Path("id") id: String,
        @Body request: EmpresaRequestBody
    ): EmpresaApiDto

    @DELETE("api/empresas/{id}")
    suspend fun deleteEmpresa(
        @Header("Authorization") token: String,
        @Path("id") id: String
    )

    @POST("api/empresas/{id}/activar")
    suspend fun activarEmpresa(
        @Header("Authorization") token: String,
        @Path("id") id: String
    ): EmpresaApiDto
}

@JsonClass(generateAdapter = true)
data class FaenaApiDto(
    val id: String,
    val empresaId: String,
    val companyName: String,
    val name: String,
    val location: String? = null,
    val isActive: Boolean = true,
    val createdAt: String,
    val equipmentCount: Int = 0,
    val documentCount: Int = 0
)

@JsonClass(generateAdapter = true)
data class CreateFaenaRequestBody(
    val empresaId: String,
    val name: String,
    val location: String? = null
)

@JsonClass(generateAdapter = true)
data class UpdateFaenaRequestBody(
    val name: String,
    val location: String? = null
)

interface FaenasApiService {
    @GET("api/faenas")
    suspend fun getFaenas(
        @Header("Authorization") token: String,
        @Query("empresaId") empresaId: String
    ): List<FaenaApiDto>

    @POST("api/faenas")
    suspend fun createFaena(
        @Header("Authorization") token: String,
        @Body request: CreateFaenaRequestBody
    ): FaenaApiDto

    @PUT("api/faenas/{id}")
    suspend fun updateFaena(
        @Header("Authorization") token: String,
        @Path("id") id: String,
        @Body request: UpdateFaenaRequestBody
    ): FaenaApiDto

    @DELETE("api/faenas/{id}")
    suspend fun deleteFaena(
        @Header("Authorization") token: String,
        @Path("id") id: String
    )

    @POST("api/faenas/{id}/activar")
    suspend fun activarFaena(
        @Header("Authorization") token: String,
        @Path("id") id: String
    ): FaenaApiDto
}

@JsonClass(generateAdapter = true)
data class UsuarioSiteApiDto(
    val faenaId: String,
    val faenaName: String,
    val role: String
)

@JsonClass(generateAdapter = true)
data class UsuarioAdminApiDto(
    val id: String,
    val email: String,
    val fullName: String,
    val companyRole: String,
    val isActive: Boolean = true,
    val createdAt: String,
    val sites: List<UsuarioSiteApiDto> = emptyList()
)

interface UsuariosApiService {
    @GET("api/usuarios")
    suspend fun getUsuarios(
        @Header("Authorization") token: String,
        @Query("empresaId") empresaId: String
    ): List<UsuarioAdminApiDto>

    @POST("api/usuarios/{id}/activar")
    suspend fun activarUsuario(
        @Header("Authorization") token: String,
        @Path("id") id: String
    ): UsuarioAdminApiDto

    @DELETE("api/usuarios/{id}")
    suspend fun desactivarUsuario(
        @Header("Authorization") token: String,
        @Path("id") id: String
    ): UsuarioAdminApiDto

    @POST("api/usuarios/{id}/faenas")
    suspend fun asignarFaena(
        @Header("Authorization") token: String,
        @Path("id") id: String,
        @Body request: AsignarFaenaRequestBody
    ): UsuarioAdminApiDto

    @DELETE("api/usuarios/{id}/faenas/{faenaId}")
    suspend fun quitarFaena(
        @Header("Authorization") token: String,
        @Path("id") id: String,
        @Path("faenaId") faenaId: String,
        @Query("rol") rol: Int
    ): UsuarioAdminApiDto

    @PUT("api/usuarios/{id}/rol")
    suspend fun cambiarRolEmpresa(
        @Header("Authorization") token: String,
        @Path("id") id: String,
        @Body request: CambiarRolRequestBody
    ): UsuarioAdminApiDto
}

@JsonClass(generateAdapter = true)
data class AsignarFaenaRequestBody(
    val faenaId: String,
    val role: Int
)

@JsonClass(generateAdapter = true)
data class CambiarRolRequestBody(
    val role: Int
)

// ---- Retrofit Factory ----

object RetrofitFactory {

    // ⚠️ Change to your real backend URL (ngrok, local IP, or production)
    const val BASE_URL = "http://10.0.2.2:5023/"   // localhost from Android emulator

    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BODY
    }

    private val okHttpClient = OkHttpClient.Builder()
        .addInterceptor(loggingInterceptor)
        // Sin esto, una conexión lenta/inestable (ej. Wi-Fi débil) puede ir refrescando
        // el timeout de lectura por goteo indefinidamente sin lanzar nunca una excepción —
        // eso dejaba el modal "Descargando Manual" del chat pegado para siempre, bloqueando
        // toda la navegación (ver ChatScreen.kt, AlertDialog de PdfDownloadState.Downloading).
        .connectTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
        .writeTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
        .callTimeout(45, java.util.concurrent.TimeUnit.SECONDS)
        .build()

    val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val retrofit = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()

    fun authApiService(): AuthApiService = retrofit.create(AuthApiService::class.java)
    fun qnaApiService(): QnaApiService = retrofit.create(QnaApiService::class.java)
    fun documentsApiService(): DocumentsApiService = retrofit.create(DocumentsApiService::class.java)
    fun equiposApiService(): EquiposApiService = retrofit.create(EquiposApiService::class.java)
    fun componentesApiService(): ComponentesApiService = retrofit.create(ComponentesApiService::class.java)
    fun categoriasApiService(): CategoriasApiService = retrofit.create(CategoriasApiService::class.java)
    fun adminDocumentosApiService(): AdminDocumentosApiService = retrofit.create(AdminDocumentosApiService::class.java)
    fun empresasApiService(): EmpresasApiService = retrofit.create(EmpresasApiService::class.java)
    fun faenasApiService(): FaenasApiService = retrofit.create(FaenasApiService::class.java)
    fun usuariosApiService(): UsuariosApiService = retrofit.create(UsuariosApiService::class.java)
}

