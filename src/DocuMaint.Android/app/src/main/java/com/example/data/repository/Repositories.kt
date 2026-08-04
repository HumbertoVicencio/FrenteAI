package com.example.data.repository

import com.example.data.network.*
import com.example.models.*
import com.example.viewmodels.SessionManager
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.*
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.RequestBody.Companion.toRequestBody

// AUTHENTICATION REPOSITORY
interface AuthRepository {
    suspend fun login(email: String, password: String): Result<User>
    suspend fun misFaenas(): Result<List<Faena>>
    suspend fun selectTenant(faenaId: String): Result<String>
}

class AuthRepositoryImpl(
    private val authApiService: AuthApiService = RetrofitFactory.authApiService()
) : AuthRepository {
    override suspend fun login(email: String, password: String): Result<User> {
        return try {
            val response = authApiService.login(LoginRequest(email.trim(), password.trim()))
            Result.success(response.toUser())
        } catch (e: retrofit2.HttpException) {
            val errorMsg = when (e.code()) {
                400 -> "Formato de datos inválido. Verifique que el correo sea válido y que la contraseña tenga al menos 8 caracteres."
                401 -> "Credenciales incorrectas. Verifique correo y contraseña."
                403 -> "Debe cambiar su contraseña. Contacte al administrador."
                else -> "Error del servidor (${e.code()}). Intente más tarde."
            }
            Result.failure(Exception(errorMsg))
        } catch (e: java.io.IOException) {
            Result.failure(Exception("Error de red: ${e.localizedMessage ?: "Verifique su conexión e intente nuevamente."}"))
        } catch (e: Exception) {
            Result.failure(Exception("Error inesperado: ${e.localizedMessage ?: "Consulte al administrador."}"))
        }
    }

    override suspend fun misFaenas(): Result<List<Faena>> {
        return try {
            val token = SessionManager.instance.currentUser.value?.token
                ?: return Result.failure(Exception("Sesión no válida. Vuelve a iniciar sesión."))
            val faenas = authApiService.misFaenas("Bearer $token").map { it.toFaena() }
            Result.success(faenas)
        } catch (e: retrofit2.HttpException) {
            Result.failure(Exception("Error del servidor (${e.code()}). Intente más tarde."))
        } catch (e: java.io.IOException) {
            Result.failure(Exception("Error de red: ${e.localizedMessage ?: "Verifique su conexión e intente nuevamente."}"))
        } catch (e: Exception) {
            Result.failure(Exception("Error inesperado: ${e.localizedMessage ?: "Consulte al administrador."}"))
        }
    }

    override suspend fun selectTenant(faenaId: String): Result<String> {
        return try {
            val token = SessionManager.instance.currentUser.value?.token
                ?: return Result.failure(Exception("Sesión no válida. Vuelve a iniciar sesión."))
            val response = authApiService.selectTenant("Bearer $token", SelectTenantRequestBody(faenaId))
            Result.success(response.token)
        } catch (e: retrofit2.HttpException) {
            val errorMsg = if (e.code() == 403)
                "No tienes acceso a esa faena."
            else
                "Error del servidor (${e.code()}). Intente más tarde."
            Result.failure(Exception(errorMsg))
        } catch (e: java.io.IOException) {
            Result.failure(Exception("Error de red: ${e.localizedMessage ?: "Verifique su conexión e intente nuevamente."}"))
        } catch (e: Exception) {
            Result.failure(Exception("Error inesperado: ${e.localizedMessage ?: "Consulte al administrador."}"))
        }
    }

    private fun FaenaApiDto.toFaena(): Faena = Faena(
        id = id, empresaId = empresaId, empresaName = companyName, name = name,
        location = location ?: "", isActive = isActive,
        equipmentCount = equipmentCount, documentCount = documentCount
    )
}


// CHAT REPOSITORY
interface ChatRepository {
    suspend fun sendQuery(prompt: String, equipment: String?, component: String?): List<Message>
    suspend fun getHistory(): List<Message>
    suspend fun clearHistory()
}

class ChatRepositoryImpl(
    private val qnaApiService: QnaApiService = RetrofitFactory.qnaApiService()
) : ChatRepository {
    private val chatHistory = mutableListOf<Message>()

    init {
        // Pre-populate with a greeting matching the design context
        chatHistory.add(
            Message(
                id = UUID.randomUUID().toString(),
                content = "Hola. Soy Pulso, tu asistente técnico para la operación minera. ¿En qué manual o procedimiento técnico te puedo asistir hoy?",
                sender = "ai",
                timestamp = getCurrentTime()
            )
        )
    }

    override suspend fun sendQuery(prompt: String, equipment: String?, component: String?): List<Message> {
        // Add user message to history
        val userMsg = Message(
            id = UUID.randomUUID().toString(),
            content = prompt,
            sender = "user",
            timestamp = getCurrentTime()
        )
        chatHistory.add(userMsg)

        try {
            val token = SessionManager.instance.currentUser.value?.token
            if (token.isNullOrBlank()) {
                throw Exception("Usuario no autenticado.")
            }

            // Map current history to API format (excluding the very last user message we just added)
            // Backend history lists messages in pairs: role ("user" / "assistant") and content.
            val historyItems = chatHistory.dropLast(1).map {
                ChatHistoryItem(
                    role = if (it.sender == "user") "user" else "assistant",
                    content = it.content
                )
            }

            // We clean equipment/component strings if they are "Todos" or empty to match Guid parsing or null
            val eqId = if (equipment.isNullOrBlank() || equipment == "Todos") null else equipment
            val compId = if (component.isNullOrBlank() || component == "Todos") null else component

            val request = ChatRequest(
                question = prompt,
                equipmentId = eqId,
                componentId = compId,
                history = historyItems
            )

            // Faena activa real (del claim FaenaId del JWT) — antes usaba sites.firstOrNull(),
            // una elección arbitraria para usuarios con más de una faena asignada.
            val faenaId = SessionManager.instance.currentUser.value?.faenaActualId

            val response = qnaApiService.ask(
                token = "Bearer $token",
                faenaId = faenaId,
                request = request
            )

            // Convert sources to Document models using real documentoId from backend
            val matchedDocs = response.sources.mapIndexed { index, src ->
                Document(
                    id           = src.documentoId ?: "SRC-$index-${UUID.randomUUID().toString().take(6)}",
                    title        = src.documentTitle,
                    code         = src.documentoId ?: "",   // UUID = key para descarga PDF
                    equipment    = src.equipmentName,
                    component    = "",
                    category     = "Manual Técnico",
                    uploadDate   = "",
                    fileSize     = "",
                    status       = "Validado",
                    fragmentText = src.fragmentText         // Fragmento real del manual
                )
            }

            val aiMsg = Message(
                id = UUID.randomUUID().toString(),
                content = response.answer,
                sender = "ai",
                timestamp = getCurrentTime(),
                matchedDocuments = matchedDocs
            )
            chatHistory.add(aiMsg)

        } catch (e: Exception) {
            val errorMsg = Message(
                id = UUID.randomUUID().toString(),
                content = "Error al conectar con Pulso: ${e.localizedMessage ?: "Consulte al administrador."}",
                sender = "ai",
                timestamp = getCurrentTime()
            )
            chatHistory.add(errorMsg)
        }

        return chatHistory
    }

    override suspend fun getHistory(): List<Message> {
        return chatHistory
    }

    override suspend fun clearHistory() {
        chatHistory.clear()
        chatHistory.add(
            Message(
                id = UUID.randomUUID().toString(),
                content = "Chat reiniciado. ¿En qué manual técnico te puedo asistir hoy?",
                sender = "ai",
                timestamp = getCurrentTime()
            )
        )
    }

    private fun getCurrentTime(): String {
        val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
        return sdf.format(Date())
    }
}

// DOCUMENTS & MAINTENANCE REPOSITORY
interface DocumentsRepository {
    suspend fun getDocuments(query: String? = null): List<Document>
    suspend fun getDocumentosSincronizar(desde: String?): List<Document>
    suspend fun getCategorias(includeInactive: Boolean = false): List<Category>
    suspend fun uploadDocument(title: String, categoryId: String, equipmentId: String, componentId: String?, fileUri: String)
    suspend fun deleteDocument(id: String): Boolean
    suspend fun downloadAndSavePdf(document: Document): java.io.File?

    suspend fun getEquipments(includeInactive: Boolean = false): List<Equipment>
    suspend fun createEquipment(code: String, name: String, location: String?): Equipment
    suspend fun updateEquipment(id: String, code: String, name: String, location: String?): Equipment
    suspend fun deleteEquipment(id: String)
    suspend fun activateEquipment(id: String): Equipment

    suspend fun getComponents(equipoId: String? = null, includeInactive: Boolean = false): List<Component>
    suspend fun createComponent(equipmentId: String, code: String, name: String): Component
    suspend fun updateComponent(id: String, code: String, name: String): Component
    suspend fun deleteComponent(id: String)
    suspend fun activateComponent(id: String): Component

    suspend fun createCategoria(name: String, description: String?): Category
    suspend fun updateCategoria(id: String, name: String, description: String?): Category
    suspend fun deleteCategoria(id: String)
    suspend fun activateCategoria(id: String): Category

    suspend fun getPendingDocuments(): List<PendingDocument>
    suspend fun approveDocument(versionId: String, notas: String?)
    suspend fun rejectDocument(versionId: String, notas: String?)
    suspend fun downloadPendingPdf(versionId: String): java.io.File?

    suspend fun getAdminDocuments(skip: Int, take: Int): List<AdminDocument>
    suspend fun getDocumentVersionHistory(documentoId: String): List<DocumentVersionHistoryEntry>
    suspend fun uploadNewVersion(documentoId: String, currentTitle: String, fileUri: String)
    suspend fun disableDocument(documentoId: String)
    suspend fun enableDocument(documentoId: String)

    suspend fun getQnaLogs(): List<QnaQueryLog>
}

class DocumentsRepositoryImpl(
    private val apiService: DocumentsApiService = RetrofitFactory.documentsApiService(),
    private val equiposApi: EquiposApiService = RetrofitFactory.equiposApiService(),
    private val componentesApi: ComponentesApiService = RetrofitFactory.componentesApiService(),
    private val categoriasApi: CategoriasApiService = RetrofitFactory.categoriasApiService(),
    private val adminDocumentosApi: AdminDocumentosApiService = RetrofitFactory.adminDocumentosApiService(),
    private val qnaApi: QnaApiService = RetrofitFactory.qnaApiService()
) : DocumentsRepository {
    
    private fun ApprovedDocumentDto.toDocument(): Document = Document(
        id = documentoId,
        title = title,
        code = equipmentCode,
        equipment = equipmentName,
        component = components.joinToString(", ") { it.name }.ifBlank { "Sin componente asignado" },
        category = categoryName,
        uploadDate = approvalDate.substringBefore("T"),
        fileSize = "${sizeBytes / 1024 / 1024} MB",
        status = "Aprobado"
    )

    override suspend fun getDocuments(query: String?): List<Document> {
        val token = SessionManager.instance.currentUser.value?.token
        if (token.isNullOrEmpty()) return emptyList()

        return try {
            apiService.getDocuments("Bearer $token", query).map { it.toDocument() }
        } catch (e: Exception) {
            android.util.Log.e("DocumentsAPI", "Error fetching documents", e)
            emptyList()
        }
    }

    // 403 para roles no admin-ish (el backend lo restringe) — se traga el error y
    // devuelve vacío, igual que getPendingDocuments() para ValidadorDocumentos.
    override suspend fun getQnaLogs(): List<QnaQueryLog> {
        val token = SessionManager.instance.currentUser.value?.token
        if (token.isNullOrEmpty()) return emptyList()

        return try {
            qnaApi.getQnaLogs("Bearer $token").map { dto ->
                QnaQueryLog(
                    id = dto.id,
                    timestamp = dto.fechaConsulta,
                    wasAnswered = dto.fueRespondida,
                    citedDocuments = dto.documentosCitados.map {
                        CitedDocument(documentId = it.documentoId, documentTitle = it.documentoTitulo)
                    }
                )
            }
        } catch (e: Exception) {
            android.util.Log.e("DocumentsAPI", "Error fetching qna logs", e)
            emptyList()
        }
    }

    override suspend fun getDocumentosSincronizar(desde: String?): List<Document> {
        val token = SessionManager.instance.currentUser.value?.token
            ?: throw Exception("Usuario no autenticado.")

        // A diferencia de getDocuments(), aquí NO se traga la excepción: el llamador
        // (LibraryViewModel) necesita distinguir "sin pendientes" de "fallo de red"
        // para no ocultar el aviso de sincronización al usuario.
        return apiService.getDocumentosSincronizar("Bearer $token", desde).map { it.toDocument() }
    }

    private fun buildPdfMultipart(fileUri: String): okhttp3.MultipartBody.Part {
        val context = com.example.data.local.DatabaseProvider.getContext()
        val uri = android.net.Uri.parse(fileUri)
        val inputStream = context.contentResolver.openInputStream(uri)
            ?: throw Exception("No se pudo leer el archivo")

        val byteArray = inputStream.readBytes()
        val requestBody = byteArray.toRequestBody("application/pdf".toMediaTypeOrNull())
        return okhttp3.MultipartBody.Part.createFormData("pdfFile", "upload.pdf", requestBody)
    }

    override suspend fun uploadDocument(
        title: String,
        categoryId: String,
        equipmentId: String,
        componentId: String?,
        fileUri: String
    ) {
        val token = SessionManager.instance.currentUser.value?.token
            ?: throw Exception("Usuario no autenticado")

        val multipart = buildPdfMultipart(fileUri)

        // Claves reales de UploadDocumentRequest.cs (title/categoryId/equipmentId/componentIds).
        // El JSON anterior usaba nombres en español que no existen en el DTO del backend
        // (titulo/categoriaId/equipoId/componenteIds), por lo que la subida siempre fallaba.
        val componentIdsJson = if (componentId.isNullOrBlank()) "[]" else """["$componentId"]"""
        val metadataJson = """
            {
                "title": "$title",
                "categoryId": "$categoryId",
                "equipmentId": "$equipmentId",
                "componentIds": $componentIdsJson
            }
        """.trimIndent()

        val metadataPart = metadataJson.toRequestBody("application/json".toMediaTypeOrNull())

        apiService.uploadDocument("Bearer $token", multipart, metadataPart)
    }

    override suspend fun uploadNewVersion(documentoId: String, currentTitle: String, fileUri: String) {
        val token = requireToken()
        val multipart = buildPdfMultipart(fileUri)

        // categoryId/equipmentId/componentIds no se usan cuando documentoId viene seteado
        // (UploadDocumentValidator solo los exige When(x.DocumentoId is null)); title sigue
        // siendo obligatorio, así que se reenvía el título real ya conocido del documento.
        val metadataJson = """
            {
                "title": "$currentTitle",
                "categoryId": "00000000-0000-0000-0000-000000000000",
                "equipmentId": "00000000-0000-0000-0000-000000000000",
                "componentIds": [],
                "documentoId": "$documentoId"
            }
        """.trimIndent()

        val metadataPart = metadataJson.toRequestBody("application/json".toMediaTypeOrNull())
        apiService.uploadDocument("Bearer $token", multipart, metadataPart)
    }

    override suspend fun deleteDocument(id: String): Boolean {
        val token = SessionManager.instance.currentUser.value?.token
            ?: return false
        try {
            apiService.deleteDocument("Bearer $token", id)
            return true
        } catch (e: Exception) {
            return false
        }
    }

    override suspend fun downloadAndSavePdf(document: Document): java.io.File? {
        val currentUser = SessionManager.instance.currentUser.value ?: return null
        val token = currentUser.token
        val context = com.example.data.local.DatabaseProvider.getContext()
        val manualsDir = java.io.File(context.filesDir, "manuals").also { it.mkdirs() }
        // Se nombra por document.id (único por documento), no por document.code (código del
        // EQUIPO, compartido entre varios manuales): usar el código causaba que dos manuales
        // del mismo equipo se sobrescribieran entre sí en el mismo archivo físico.
        val localFile = java.io.File(manualsDir, "${document.id}.pdf")
        
        try {
            val responseBody = apiService.downloadDocumentPdf("Bearer $token", document.id)
            localFile.outputStream().use { out ->
                responseBody.byteStream().copyTo(out)
            }
            
            // Register in Room
            val entity = com.example.data.local.DownloadedDocumentEntity(
                id = document.id,
                userEmail = currentUser.email,
                title = document.title,
                code = document.code,
                equipment = document.equipment,
                component = document.component,
                category = document.category,
                uploadDate = document.uploadDate,
                fileSize = document.fileSize,
                status = "Descargado / Disponible Offline",
                localFilePath = localFile.absolutePath,
                offlineContent = ""
            )
            com.example.data.local.DatabaseProvider.getDatabase().downloadedDocumentDao().insertDownloadedDocument(entity)
            
            return localFile
        } catch (e: Exception) {
            android.util.Log.e("DocumentsRepository", "Error downloading PDF", e)
            if (localFile.exists()) localFile.delete()
            return null
        }
    }

    private fun EquipmentDto.toEquipment(): Equipment = Equipment(
        id = id,
        code = code ?: "S/C",
        name = name ?: "Sin Nombre",
        location = location ?: "",
        description = description ?: "",
        isActive = isActive,
        componentCount = componentCount,
        documentCount = documentCount
    )

    private fun ComponentDto.toComponentModel(): Component = Component(
        id = id,
        equipmentId = equipmentId,
        equipmentCode = equipmentCode ?: "",
        equipmentName = equipmentName ?: "",
        code = code ?: "S/C",
        name = name ?: "Sin Nombre",
        isActive = isActive,
        documentCount = documentCount
    )

    private fun CategoryApiDto.toCategoryModel(): Category = Category(
        id = id,
        name = name,
        description = description ?: "",
        isActive = isActive,
        documentCount = documentCount
    )

    private fun AdminDocumentApiDto.toAdminDocument(): AdminDocument = AdminDocument(
        id = id,
        fileName = fileName,
        title = title,
        equipmentCode = equipmentCode,
        equipmentName = equipmentName,
        categoryName = categoryName,
        componentNames = componentNames,
        uploadDate = uploadDate,
        status = status,
        versionNumber = versionNumber,
        versionId = versionId,
        activeVersionDate = activeVersionDate
    )

    private fun DocumentVersionHistoryApiDto.toHistoryEntry(): DocumentVersionHistoryEntry = DocumentVersionHistoryEntry(
        id = id,
        versionNumber = versionNumber,
        status = status,
        notasValidacion = notasValidacion,
        createdAt = createdAt,
        createdBy = createdBy,
        validationDate = validationDate,
        validatedBy = validatedBy
    )

    private fun requireToken(): String =
        SessionManager.instance.currentUser.value?.token ?: throw Exception("Usuario no autenticado.")

    override suspend fun getEquipments(includeInactive: Boolean): List<Equipment> {
        val token = SessionManager.instance.currentUser.value?.token
        if (token.isNullOrEmpty()) return emptyList()
        return try {
            equiposApi.getEquipos("Bearer $token", includeInactive).map { it.toEquipment() }
        } catch (e: Exception) {
            android.util.Log.e("DocumentsAPI", "Error fetching equipos", e)
            emptyList()
        }
    }

    override suspend fun createEquipment(code: String, name: String, location: String?): Equipment {
        val token = requireToken()
        return equiposApi.createEquipo("Bearer $token", EquipmentRequestBody(code, name, location)).toEquipment()
    }

    override suspend fun updateEquipment(id: String, code: String, name: String, location: String?): Equipment {
        val token = requireToken()
        return equiposApi.updateEquipo("Bearer $token", id, EquipmentRequestBody(code, name, location)).toEquipment()
    }

    override suspend fun deleteEquipment(id: String) {
        val token = requireToken()
        equiposApi.deleteEquipo("Bearer $token", id)
    }

    override suspend fun activateEquipment(id: String): Equipment {
        val token = requireToken()
        return equiposApi.activarEquipo("Bearer $token", id).toEquipment()
    }

    override suspend fun getCategorias(includeInactive: Boolean): List<Category> {
        val token = SessionManager.instance.currentUser.value?.token
        if (token.isNullOrEmpty()) return emptyList()
        return try {
            categoriasApi.getCategorias("Bearer $token", includeInactive)
                .map { it.toCategoryModel() }
        } catch (e: Exception) {
            android.util.Log.e("DocumentsAPI", "Error fetching categories", e)
            emptyList()
        }
    }

    override suspend fun createCategoria(name: String, description: String?): Category {
        val token = requireToken()
        return categoriasApi.createCategoria("Bearer $token", CategoryRequestBody(name, description)).toCategoryModel()
    }

    override suspend fun updateCategoria(id: String, name: String, description: String?): Category {
        val token = requireToken()
        return categoriasApi.updateCategoria("Bearer $token", id, CategoryRequestBody(name, description)).toCategoryModel()
    }

    override suspend fun deleteCategoria(id: String) {
        val token = requireToken()
        categoriasApi.deleteCategoria("Bearer $token", id)
    }

    override suspend fun activateCategoria(id: String): Category {
        val token = requireToken()
        return categoriasApi.activarCategoria("Bearer $token", id).toCategoryModel()
    }

    override suspend fun getComponents(equipoId: String?, includeInactive: Boolean): List<Component> {
        val token = SessionManager.instance.currentUser.value?.token
        if (token.isNullOrEmpty()) return emptyList()
        return try {
            componentesApi.getComponentes("Bearer $token", equipoId, includeInactive).map { it.toComponentModel() }
        } catch (e: Exception) {
            android.util.Log.e("DocumentsAPI", "Error fetching componentes", e)
            emptyList()
        }
    }

    override suspend fun createComponent(equipmentId: String, code: String, name: String): Component {
        val token = requireToken()
        return componentesApi.createComponente("Bearer $token", CreateComponentRequestBody(equipmentId, code, name)).toComponentModel()
    }

    override suspend fun updateComponent(id: String, code: String, name: String): Component {
        val token = requireToken()
        return componentesApi.updateComponente("Bearer $token", id, UpdateComponentRequestBody(code, name)).toComponentModel()
    }

    override suspend fun deleteComponent(id: String) {
        val token = requireToken()
        componentesApi.deleteComponente("Bearer $token", id)
    }

    override suspend fun activateComponent(id: String): Component {
        val token = requireToken()
        return componentesApi.activarComponente("Bearer $token", id).toComponentModel()
    }

    override suspend fun getPendingDocuments(): List<PendingDocument> {
        val token = SessionManager.instance.currentUser.value?.token
            ?: throw Exception("Usuario no autenticado.")

        // Se propaga la excepción (no se traga) para que la pantalla de validación
        // pueda mostrar el error real (ej. 403 si el usuario no es ValidadorDocumentos).
        return apiService.getPendientes("Bearer $token").map { dto ->
            PendingDocument(
                documentId = dto.documentoId,
                versionId = dto.versionId,
                title = dto.title,
                fileName = dto.fileName,
                sizeBytes = dto.sizeBytes,
                versionNumber = dto.versionNumber,
                categoryName = dto.categoryName,
                equipmentCode = dto.equipmentCode,
                equipmentName = dto.equipmentName,
                componentNames = dto.components.map { it.name },
                createdBy = dto.createdBy,
                createdAt = dto.createdAt
            )
        }
    }

    override suspend fun approveDocument(versionId: String, notas: String?) {
        val token = SessionManager.instance.currentUser.value?.token
            ?: throw Exception("Usuario no autenticado.")
        apiService.aprobarVersion("Bearer $token", versionId, ApproveRejectRequestBody(notas))
    }

    override suspend fun rejectDocument(versionId: String, notas: String?) {
        val token = SessionManager.instance.currentUser.value?.token
            ?: throw Exception("Usuario no autenticado.")
        apiService.rechazarVersion("Bearer $token", versionId, ApproveRejectRequestBody(notas))
    }

    override suspend fun downloadPendingPdf(versionId: String): java.io.File? {
        val token = SessionManager.instance.currentUser.value?.token ?: return null
        val context = com.example.data.local.DatabaseProvider.getContext()
        val previewsDir = java.io.File(context.filesDir, "pending_previews").also { it.mkdirs() }
        val localFile = java.io.File(previewsDir, "$versionId.pdf")

        return try {
            val responseBody = apiService.descargarVersionPdf("Bearer $token", versionId)
            localFile.outputStream().use { out ->
                responseBody.byteStream().copyTo(out)
            }
            localFile
        } catch (e: Exception) {
            android.util.Log.e("DocumentsRepository", "Error downloading pending PDF", e)
            if (localFile.exists()) localFile.delete()
            null
        }
    }

    override suspend fun getAdminDocuments(skip: Int, take: Int): List<AdminDocument> {
        val token = requireToken()
        return adminDocumentosApi.listar("Bearer $token", skip, take).map { it.toAdminDocument() }
    }

    override suspend fun getDocumentVersionHistory(documentoId: String): List<DocumentVersionHistoryEntry> {
        val token = requireToken()
        return adminDocumentosApi.historial("Bearer $token", documentoId).map { it.toHistoryEntry() }
    }

    override suspend fun disableDocument(documentoId: String) {
        val token = requireToken()
        adminDocumentosApi.obsoletizar("Bearer $token", documentoId)
    }

    override suspend fun enableDocument(documentoId: String) {
        val token = requireToken()
        adminDocumentosApi.reactivar("Bearer $token", documentoId)
    }

}

// ADMIN REPOSITORY (Empresas / Faenas / Usuarios — SysAdmin / AdminEmpresa).
// Separado de DocumentsRepository: no tiene ninguna relación con documentos, mismo criterio
// por el que UserProfileRepository ya está separado.
interface AdminRepository {
    suspend fun getEmpresas(): List<Empresa>
    suspend fun createEmpresa(name: String, rut: String): Empresa
    suspend fun updateEmpresa(id: String, name: String, rut: String): Empresa
    suspend fun deactivateEmpresa(id: String)
    suspend fun activateEmpresa(id: String): Empresa

    suspend fun getFaenas(empresaId: String): List<Faena>
    suspend fun createFaena(empresaId: String, name: String, location: String?): Faena
    suspend fun updateFaena(id: String, name: String, location: String?): Faena
    suspend fun deactivateFaena(id: String)
    suspend fun activateFaena(id: String): Faena

    suspend fun getUsuarios(empresaId: String): List<AdminUser>
    // Devuelve el userId del usuario recién creado (no si se envió el email, que hoy nadie
    // consume) — lo necesita AdminViewModel.invitarUsuario para encadenar assignFaenaToUsuario
    // cuando se invita con más de un rol para la misma faena.
    suspend fun invitarUsuario(email: String, fullName: String, faenaId: String, role: Int): String
    suspend fun deactivateUsuario(id: String)
    suspend fun activateUsuario(id: String)
    suspend fun assignFaenaToUsuario(usuarioId: String, faenaId: String, role: Int): AdminUser
    suspend fun removeFaenaFromUsuario(usuarioId: String, faenaId: String, role: Int): AdminUser
    suspend fun changeCompanyRole(usuarioId: String, role: Int): AdminUser
}

class AdminRepositoryImpl(
    private val authApi: AuthApiService = RetrofitFactory.authApiService(),
    private val empresasApi: EmpresasApiService = RetrofitFactory.empresasApiService(),
    private val faenasApi: FaenasApiService = RetrofitFactory.faenasApiService(),
    private val usuariosApi: UsuariosApiService = RetrofitFactory.usuariosApiService()
) : AdminRepository {

    private fun requireToken(): String =
        SessionManager.instance.currentUser.value?.token ?: throw Exception("Usuario no autenticado.")

    // Extrae el mensaje real del contrato de error consistente en todo el backend
    // (GlobalExceptionMiddleware.cs: { "error": { "code", "message" } }) en vez de dejar
    // pasar el texto genérico de HttpException ("HTTP 422 Unprocessable Entity").
    private suspend fun <T> withServerError(block: suspend () -> T): T {
        return try {
            block()
        } catch (e: retrofit2.HttpException) {
            val body = e.response()?.errorBody()?.string()
            val parsed = body?.let {
                try {
                    RetrofitFactory.moshi.adapter(ApiErrorEnvelope::class.java).fromJson(it)
                } catch (_: Exception) {
                    null
                }
            }
            throw Exception(parsed?.error?.message ?: "Error del servidor (${e.code()}).")
        }
    }

    private fun EmpresaApiDto.toEmpresa(): Empresa = Empresa(
        id = id, name = name, rut = rut, isActive = isActive,
        siteCount = siteCount, userCount = userCount
    )

    private fun FaenaApiDto.toFaena(): Faena = Faena(
        id = id, empresaId = empresaId, empresaName = companyName, name = name,
        location = location ?: "", isActive = isActive,
        equipmentCount = equipmentCount, documentCount = documentCount
    )

    private fun UsuarioSiteApiDto.toSite(): AdminUserSite = AdminUserSite(faenaId, faenaName, role)

    private fun UsuarioAdminApiDto.toAdminUser(): AdminUser = AdminUser(
        id = id, email = email, fullName = fullName, companyRole = companyRole,
        isActive = isActive, createdAt = createdAt, sites = sites.map { it.toSite() }
    )

    override suspend fun getEmpresas(): List<Empresa> = withServerError {
        val token = requireToken()
        empresasApi.getEmpresas("Bearer $token").map { it.toEmpresa() }
    }

    override suspend fun createEmpresa(name: String, rut: String): Empresa = withServerError {
        val token = requireToken()
        empresasApi.createEmpresa("Bearer $token", EmpresaRequestBody(name, rut)).toEmpresa()
    }

    override suspend fun updateEmpresa(id: String, name: String, rut: String): Empresa = withServerError {
        val token = requireToken()
        empresasApi.updateEmpresa("Bearer $token", id, EmpresaRequestBody(name, rut)).toEmpresa()
    }

    override suspend fun deactivateEmpresa(id: String): Unit = withServerError {
        val token = requireToken()
        empresasApi.deleteEmpresa("Bearer $token", id)
    }

    override suspend fun activateEmpresa(id: String): Empresa = withServerError {
        val token = requireToken()
        empresasApi.activarEmpresa("Bearer $token", id).toEmpresa()
    }

    override suspend fun getFaenas(empresaId: String): List<Faena> = withServerError {
        val token = requireToken()
        faenasApi.getFaenas("Bearer $token", empresaId).map { it.toFaena() }
    }

    override suspend fun createFaena(empresaId: String, name: String, location: String?): Faena = withServerError {
        val token = requireToken()
        faenasApi.createFaena("Bearer $token", CreateFaenaRequestBody(empresaId, name, location)).toFaena()
    }

    override suspend fun updateFaena(id: String, name: String, location: String?): Faena = withServerError {
        val token = requireToken()
        faenasApi.updateFaena("Bearer $token", id, UpdateFaenaRequestBody(name, location)).toFaena()
    }

    override suspend fun deactivateFaena(id: String): Unit = withServerError {
        val token = requireToken()
        faenasApi.deleteFaena("Bearer $token", id)
    }

    override suspend fun activateFaena(id: String): Faena = withServerError {
        val token = requireToken()
        faenasApi.activarFaena("Bearer $token", id).toFaena()
    }

    override suspend fun getUsuarios(empresaId: String): List<AdminUser> = withServerError {
        val token = requireToken()
        usuariosApi.getUsuarios("Bearer $token", empresaId).map { it.toAdminUser() }
    }

    override suspend fun invitarUsuario(email: String, fullName: String, faenaId: String, role: Int): String = withServerError {
        val token = requireToken()
        val result = authApi.invitarUsuario(
            "Bearer $token",
            InvitarUsuarioRequestBody(email, fullName, faenaId, role)
        )
        result.userId
    }

    override suspend fun deactivateUsuario(id: String): Unit = withServerError {
        val token = requireToken()
        usuariosApi.desactivarUsuario("Bearer $token", id)
        Unit
    }

    override suspend fun activateUsuario(id: String): Unit = withServerError {
        val token = requireToken()
        usuariosApi.activarUsuario("Bearer $token", id)
        Unit
    }

    override suspend fun assignFaenaToUsuario(usuarioId: String, faenaId: String, role: Int): AdminUser = withServerError {
        val token = requireToken()
        usuariosApi.asignarFaena("Bearer $token", usuarioId, AsignarFaenaRequestBody(faenaId, role)).toAdminUser()
    }

    override suspend fun removeFaenaFromUsuario(usuarioId: String, faenaId: String, role: Int): AdminUser = withServerError {
        val token = requireToken()
        usuariosApi.quitarFaena("Bearer $token", usuarioId, faenaId, role).toAdminUser()
    }

    override suspend fun changeCompanyRole(usuarioId: String, role: Int): AdminUser = withServerError {
        val token = requireToken()
        usuariosApi.cambiarRolEmpresa("Bearer $token", usuarioId, CambiarRolRequestBody(role)).toAdminUser()
    }
}

// USER PROFILE REPOSITORY
interface UserProfileRepository {
    fun getProfile(email: String): kotlinx.coroutines.flow.Flow<com.example.data.local.UserProfileEntity?>
    suspend fun saveProfile(profile: com.example.data.local.UserProfileEntity)
}

class UserProfileRepositoryImpl(
    private val userProfileDao: com.example.data.local.UserProfileDao = com.example.data.local.DatabaseProvider.getDatabase().userProfileDao()
) : UserProfileRepository {
    override fun getProfile(email: String): kotlinx.coroutines.flow.Flow<com.example.data.local.UserProfileEntity?> {
        return userProfileDao.getProfileFlow(email)
    }

    override suspend fun saveProfile(profile: com.example.data.local.UserProfileEntity) {
        userProfileDao.insertProfile(profile)
    }
}
