package com.example.viewmodels

import androidx.lifecycle.ViewModel
import com.example.utils.PdfHelper
import androidx.lifecycle.viewModelScope
import com.example.data.local.*
import com.example.data.network.RetrofitFactory
import com.example.data.repository.*
import com.example.models.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import kotlinx.coroutines.flow.first

// GLOBAL APPLICATION SESSION / STATE MANAGER
class SessionManager private constructor() {
    companion object {
        val instance = SessionManager()
    }

    private val connectivityScope = kotlinx.coroutines.CoroutineScope(
        kotlinx.coroutines.SupervisorJob() + Dispatchers.Default
    )

    val currentUser = MutableStateFlow<User?>(null)

    // Conectividad REAL del dispositivo (ConnectivityObserver), ya no es un toggle manual.
    val isOnline: StateFlow<Boolean> = com.example.data.network.ConnectivityObserver.connectionType
        .map { it != com.example.data.network.ConnectionType.NONE }
        .stateIn(connectivityScope, SharingStarted.Eagerly, false)

    val isWifi: StateFlow<Boolean> = com.example.data.network.ConnectivityObserver.connectionType
        .map { it == com.example.data.network.ConnectionType.WIFI }
        .stateIn(connectivityScope, SharingStarted.Eagerly, false)

    // Cantidad de manuales nuevos detectados mientras se está en datos móviles (no se descargan solos)
    val pendingManualsToDownload = MutableStateFlow(0)

    // Cola cosmética de cambios administrativos pendientes (Maintainers) — feature no relacionada a manuales
    val pendingChangesCount = MutableStateFlow(0)
    val isSyncing = MutableStateFlow(false)
    val appTheme = MutableStateFlow("Mine-Dark")

    // Contador que se incrementa cada vez que un documento cambia de estado (aprobar/rechazar/
    // deshabilitar/habilitar/nueva versión) desde CUALQUIER pantalla. DashboardViewModel y
    // DocumentManagementViewModel lo observan para refrescar sus propias listas/contadores —
    // sin esto, cada ViewModel solo se entera de los cambios que él mismo dispara (ej. aprobar
    // desde Validaciones no le avisaba al Dashboard ni a Gestión de Documentos).
    val documentsVersion = MutableStateFlow(0)
    fun notifyDocumentsChanged() {
        documentsVersion.value += 1
    }

    fun setSession(user: User) {
        currentUser.value = user
    }

    // Actualiza el token tras un select-tenant exitoso (login inicial o "cambiar de faena"
    // desde el drawer) sin necesitar un nuevo login — recalcula faenaActualId desde el
    // nuevo JWT, ya que el backend reemite el token con el FaenaId elegido embebido.
    fun updateToken(newToken: String) {
        val current = currentUser.value ?: return
        currentUser.value = current.copy(token = newToken, faenaActualId = decodeJwtFaenaId(newToken))
    }

    fun logout() {
        currentUser.value = null
    }

    suspend fun syncPendingChanges() {
        if (pendingChangesCount.value > 0) {
            isSyncing.value = true
            kotlinx.coroutines.delay(1800) // Simulate synchronization with remote server
            pendingChangesCount.value = 0
            isSyncing.value = false
        }
    }
}

// 1. LOGIN VIEW MODEL
class LoginViewModel(
    private val authRepository: AuthRepository = AuthRepositoryImpl()
) : ViewModel() {
    
    private val _email = MutableStateFlow("")
    val email: StateFlow<String> = _email.asStateFlow()
    
    // Precargada con la contraseña de las cuentas de prueba sembradas por DbSeeder.cs
    // (Mineria2026!) para agilizar el login manual durante pruebas — solo hace falta
    // tipear el email. IMPORTANTE: sacar esto antes de un build de release real.
    private val _contrasena = MutableStateFlow("Mineria2026!")
    val contrasena: StateFlow<String> = _contrasena.asStateFlow()
    
    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()
    
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()
    
    private val _loginSuccess = MutableStateFlow(false)
    val loginSuccess: StateFlow<Boolean> = _loginSuccess.asStateFlow()

    fun onEmailChanged(value: String) {
        _email.value = value
        _error.value = null
    }

    fun onContrasenaChanged(value: String) {
        _contrasena.value = value
        _error.value = null
    }

    fun login() {
        if (_email.value.isEmpty() || _contrasena.value.isEmpty()) {
            _error.value = "Por favor, complete todos los campos."
            return
        }
        
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            
            authRepository.login(_email.value, _contrasena.value)
                .onSuccess { user ->
                    _isLoading.value = false
                    SessionManager.instance.setSession(user)
                    _loginSuccess.value = true
                }
                .onFailure { exception ->
                    _isLoading.value = false
                    _error.value = exception.message ?: "Error al autenticar."
                }
        }
    }
    
    fun resetState() {
        _loginSuccess.value = false
        _isLoading.value = false
        _error.value = null
    }
}

// 1.5. FAENA SELECTION VIEW MODEL — pantalla "Selecciona tu faena", usada tanto justo
// después del login (usuario con más de una faena) como desde "CAMBIAR" en el drawer.
class FaenaSelectionViewModel(
    private val authRepository: AuthRepository = AuthRepositoryImpl()
) : ViewModel() {

    private val _faenas = MutableStateFlow<List<Faena>>(emptyList())
    val faenas: StateFlow<List<Faena>> = _faenas.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    // Faena que el usuario acaba de tocar — permite mostrar el loading solo en esa
    // tarjeta en vez de bloquear toda la pantalla mientras se reemite el token.
    private val _selectingFaenaId = MutableStateFlow<String?>(null)
    val selectingFaenaId: StateFlow<String?> = _selectingFaenaId.asStateFlow()

    fun loadFaenas() {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            authRepository.misFaenas()
                .onSuccess { _faenas.value = it }
                .onFailure { _error.value = it.message ?: "No se pudieron cargar las faenas." }
            _isLoading.value = false
        }
    }

    fun selectFaena(faenaId: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            _selectingFaenaId.value = faenaId
            _error.value = null
            authRepository.selectTenant(faenaId)
                .onSuccess { token ->
                    SessionManager.instance.updateToken(token)
                    _selectingFaenaId.value = null
                    onResult(true)
                }
                .onFailure {
                    _error.value = it.message ?: "No se pudo cambiar de faena."
                    _selectingFaenaId.value = null
                    onResult(false)
                }
        }
    }
}

// 2. DASHBOARD VIEW MODEL
sealed interface DashboardUiState {
    object Loading : DashboardUiState
    data class Success(
        val equipmentsCount: Int,
        val documentsCount: Int,
        val pendingValidationsCount: Int,
        val recentDocuments: List<Document>,
        val equipments: List<Equipment>,
        val equipmentsWithoutManual: List<Equipment>
    ) : DashboardUiState {
        // % de equipos de la faena que cuentan con al menos un manual cargado (documentCount
        // viene de EquipmentDto.DocumentCount, ya expuesto por el backend) — le dice al admin
        // de un vistazo cuánta cobertura documental tiene su flota, no solo cuántos manuales hay.
        val coveragePercent: Int
            get() = if (equipments.isEmpty()) 0
                else ((equipments.size - equipmentsWithoutManual.size) * 100) / equipments.size
    }
    data class Error(val message: String) : DashboardUiState
}

class DashboardViewModel(
    private val repository: DocumentsRepository = DocumentsRepositoryImpl()
) : ViewModel() {
    
    private val _uiState = MutableStateFlow<DashboardUiState>(DashboardUiState.Loading)
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    // El ViewModel es un singleton de toda la Activity (ver MainActivity.kt), así que si
    // solo cargábamos los datos una vez en init{} quedaban pegados al primer estado de sesión
    // (a veces token aún null en el cold start, o los de un usuario anterior tras cerrar
    // sesión): el panel mostraba 0 aunque sí hubiera documentos/equipos. Recargamos cada vez
    // que cambia el usuario logueado, mismo patrón que ChatViewModel/MaintainersViewModel.
    init {
        viewModelScope.launch {
            SessionManager.instance.currentUser.collect { user ->
                if (user != null) {
                    loadDashboardData()
                }
            }
        }
        // Refresca cuando OTRA pantalla aprueba/rechaza/habilita/deshabilita un documento —
        // sin esto el badge de "Validaciones pendientes" y los contadores del panel quedaban
        // pegados al valor de la última vez que se abrió el Dashboard.
        viewModelScope.launch {
            SessionManager.instance.documentsVersion.collect {
                if (SessionManager.instance.currentUser.value != null) {
                    loadDashboardData()
                }
            }
        }
    }

    fun loadDashboardData() {
        viewModelScope.launch {
            _uiState.value = DashboardUiState.Loading
            try {
                // Antes las 3 llamadas se esperaban una tras otra (secuencial) — el tiempo total
                // era la SUMA de las 3, no la del más lento. Corriéndolas en paralelo, el panel
                // solo espera lo que tarde la más lenta de las tres.
                val docsAsync = async { repository.getDocuments() }
                val eqsAsync = async { repository.getEquipments() }
                // getPendingDocuments() exige rol ValidadorDocumentos y puede fallar (403)
                // para el resto de los usuarios; se aísla para no tumbar todo el Dashboard.
                val pendingAsync = async {
                    try {
                        repository.getPendingDocuments().size
                    } catch (e: Exception) {
                        0
                    }
                }

                val docs = docsAsync.await()
                val eqs = eqsAsync.await()
                val pendingValCount = pendingAsync.await()
                val recentDocs = docs.take(3)
                
                _uiState.value = DashboardUiState.Success(
                    equipmentsCount = eqs.size,
                    documentsCount = docs.size,
                    pendingValidationsCount = pendingValCount,
                    recentDocuments = recentDocs,
                    equipments = eqs,
                    equipmentsWithoutManual = eqs.filter { it.documentCount == 0 }
                )
            } catch (e: Exception) {
                _uiState.value = DashboardUiState.Error(e.message ?: "Error al cargar datos del panel.")
            }
        }
    }
}

sealed class PdfDownloadState {
    object Idle : PdfDownloadState()
    data class Downloading(val documentTitle: String) : PdfDownloadState()
    data class Ready(val file: File, val doc: Document) : PdfDownloadState()
    data class Error(val message: String) : PdfDownloadState()
}

// 3. CHAT VIEW MODEL
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class ChatViewModel(
    private val chatRepository: ChatRepository = ChatRepositoryImpl(),
    private val docRepository: DocumentsRepository = DocumentsRepositoryImpl()
) : ViewModel() {
    
    private val _messages = MutableStateFlow<List<Message>>(emptyList())
    val messages: StateFlow<List<Message>> = _messages.asStateFlow()
    
    private val _inputText = MutableStateFlow("")
    val inputText: StateFlow<String> = _inputText.asStateFlow()
    
    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()
    
    private val _selectedEquipment = MutableStateFlow<Equipment?>(null)
    val selectedEquipment: StateFlow<Equipment?> = _selectedEquipment.asStateFlow()
    
    private val _selectedComponent = MutableStateFlow<Component?>(null)
    val selectedComponent: StateFlow<Component?> = _selectedComponent.asStateFlow()
    
    private val _equipmentsList = MutableStateFlow<List<Equipment>>(emptyList())
    val equipmentsList: StateFlow<List<Equipment>> = _equipmentsList.asStateFlow()
    
    private val _componentsList = MutableStateFlow<List<Component>>(emptyList())
    val componentsList: StateFlow<List<Component>> = _componentsList.asStateFlow()

    // Para el subtítulo del header del chat ("N MANUALES INDEXADOS") — cantidad real de
    // documentos aprobados disponibles para la faena actual, no un dato inventado.
    private val _documentCount = MutableStateFlow(0)
    val documentCount: StateFlow<Int> = _documentCount.asStateFlow()

    // Room-backed Session History States
    private val _activeSessionId = MutableStateFlow<String?>(null)
    val activeSessionId: StateFlow<String?> = _activeSessionId.asStateFlow()

    // Sesiones del historial de chat, acotadas a usuario + faena activa — antes solo
    // filtraba por usuario, así que cambiar de faena seguía mostrando conversaciones
    // hechas bajo la faena anterior.
    val sessionsList: StateFlow<List<ChatSessionEntity>> = SessionManager.instance.currentUser
        .flatMapLatest { user ->
            if (user == null || user.faenaActualId == null) flowOf(emptyList())
            else DatabaseProvider.getDatabase().chatSessionDao().getAllSessions(user.email, user.faenaActualId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var messagesCollectJob: Job? = null

    init {
        viewModelScope.launch {
            SessionManager.instance.currentUser.collect { user ->
                if (user != null) {
                    loadInitialData()
                }
            }
        }
    }

    // Antes era un saludo fijo hardcodeado ("Hola Luis...", resto del mock original de
    // AI Studio) — ahora toma el primer nombre del usuario realmente logueado.
    private fun greetingMessage(): String {
        val fullName = SessionManager.instance.currentUser.value?.name.orEmpty()
        val firstName = fullName.trim().substringBefore(" ").ifBlank { null }
        val saludo = if (firstName != null) "Hola $firstName" else "Hola"
        return "$saludo. Soy Pulso, tu asistente técnico para la operación minera. ¿En qué manual o procedimiento técnico te puedo asistir hoy?"
    }

    private fun loadInitialData() {
        viewModelScope.launch {
            try {
                _equipmentsList.value = docRepository.getEquipments()
                _componentsList.value = docRepository.getComponents()
                _documentCount.value = docRepository.getDocuments().size

                val user = SessionManager.instance.currentUser.value ?: return@launch
                val faenaId = user.faenaActualId ?: return@launch
                val db = DatabaseProvider.getDatabase()
                val initialSessions = db.chatSessionDao().getAllSessions(user.email, faenaId).first()
                if (initialSessions.isNotEmpty()) {
                    selectSession(initialSessions.first().id)
                } else {
                    startNewSession()
                }
            } catch (e: Exception) {
                _error.value = "Error al cargar datos iniciales del chat."
            }
        }
    }

    fun selectSession(sessionId: String?) {
        _activeSessionId.value = sessionId
        messagesCollectJob?.cancel()
        if (sessionId != null) {
            // Restaura el filtro de Equipo/Componente que estaba activo en esta conversación
            // — sin esto, al reabrir una sesión (o volver a loguearse) los filtros quedaban
            // en blanco y la siguiente pregunta podía buscar en documentos de otro equipo.
            viewModelScope.launch {
                val session = DatabaseProvider.getDatabase().chatSessionDao().getSessionById(sessionId)
                _selectedEquipment.value = _equipmentsList.value.firstOrNull { it.id == session?.equipmentId }
                _selectedComponent.value = _componentsList.value.firstOrNull { it.id == session?.componentId }
            }
            messagesCollectJob = viewModelScope.launch {
                val db = DatabaseProvider.getDatabase()
                db.chatMessageDao().getMessagesForSession(sessionId).collect { entityList ->
                    _messages.value = entityList.map { entity ->
                        Message(
                            id = entity.id,
                            content = entity.content,
                            sender = entity.sender,
                            timestamp = formatChatTimestamp(entity.timestamp),
                            matchedDocuments = DocumentConverter().fromString(entity.matchedDocumentsJson)
                        )
                    }
                }
            }
        } else {
            _messages.value = emptyList()
            _selectedEquipment.value = null
            _selectedComponent.value = null
        }
    }

    fun startNewSession() {
        viewModelScope.launch {
            val user = SessionManager.instance.currentUser.value ?: return@launch
            val faenaId = user.faenaActualId ?: return@launch
            val newId = java.util.UUID.randomUUID().toString()
            val newSession = ChatSessionEntity(
                id = newId,
                userEmail = user.email,
                title = "Nueva Consulta Técnica",
                timestamp = System.currentTimeMillis(),
                faenaId = faenaId
            )
            val db = DatabaseProvider.getDatabase()
            db.chatSessionDao().insertSession(newSession)
            
            // Add welcome message
            val greetingEntity = ChatMessageEntity(
                id = java.util.UUID.randomUUID().toString(),
                sessionId = newId,
                content = greetingMessage(),
                sender = "ai",
                timestamp = System.currentTimeMillis(),
                matchedDocumentsJson = "[]"
            )
            db.chatMessageDao().insertMessage(greetingEntity)

            selectSession(newId)
        }
    }

    fun deleteSession(sessionId: String) {
        viewModelScope.launch {
            val db = DatabaseProvider.getDatabase()
            db.chatSessionDao().deleteSessionById(sessionId)
            db.chatMessageDao().deleteMessagesForSession(sessionId)
            
            if (_activeSessionId.value == sessionId) {
                val user = SessionManager.instance.currentUser.value
                val remaining = if (user != null && user.faenaActualId != null)
                    db.chatSessionDao().getAllSessions(user.email, user.faenaActualId).first()
                else emptyList()
                if (remaining.isNotEmpty()) {
                    selectSession(remaining.first().id)
                } else {
                    startNewSession()
                }
            }
        }
    }

    fun onInputTextChanged(text: String) {
        _inputText.value = text
        _error.value = null
    }

    fun clearError() {
        _error.value = null
    }

    // ── PDF Download State ─────────────────────────────────────────────────────


    private val _pdfDownloadState = MutableStateFlow<PdfDownloadState>(PdfDownloadState.Idle)
    val pdfDownloadState: StateFlow<PdfDownloadState> = _pdfDownloadState.asStateFlow()
    private var pdfDownloadJob: Job? = null

    /**
     * Descarga el PDF original del documento desde el backend si no existe localmente.
     * Una vez listo, actualiza [pdfDownloadState] a [PdfDownloadState.Ready] para que
     * la UI pueda abrir el [PdfViewerDialog] con el archivo real.
     */
    fun downloadPdfForDocument(doc: Document) {
        val documentoId = doc.code.ifBlank { null } ?: run {
            _pdfDownloadState.value = PdfDownloadState.Error(
                "Este documento no tiene un ID válido para descargar el manual."
            )
            return
        }

        pdfDownloadJob = viewModelScope.launch {
            try {
                val context = DatabaseProvider.getContext()
                val userEmail = SessionManager.instance.currentUser.value?.email

                // 1. Check if the document was already downloaded in the Library (Offline support)
                val downloadedDoc = if (userEmail != null) withContext(Dispatchers.IO) {
                    DatabaseProvider.getDatabase().downloadedDocumentDao().getDownloadedDocumentById(doc.id, userEmail)
                } else null
                if (downloadedDoc != null) {
                    val offlineFile = File(downloadedDoc.localFilePath)
                    if (offlineFile.exists() && offlineFile.length() > 0) {
                        _pdfDownloadState.value = PdfDownloadState.Ready(offlineFile, doc)
                        return@launch
                    }
                }

                // 2. Not in library, check if we already downloaded it in the chat
                val chatManualsDir = File(context.filesDir, "chat_manuals").also { it.mkdirs() }
                val localFile = File(chatManualsDir, "${documentoId}.pdf")

                // Si ya existe localmente, abrir directamente sin re-descargar
                if (localFile.exists() && localFile.length() > 0) {
                    _pdfDownloadState.value = PdfDownloadState.Ready(localFile, doc)
                    return@launch
                }

                _pdfDownloadState.value = PdfDownloadState.Downloading(doc.title)

                val token = SessionManager.instance.currentUser.value?.token
                    ?: throw Exception("Usuario no autenticado.")

                withContext(Dispatchers.IO) {
                    val responseBody = RetrofitFactory.documentsApiService()
                        .downloadDocumentPdf(
                            token = "Bearer $token",
                            documentoId = documentoId
                        )

                    localFile.outputStream().use { out ->
                        responseBody.byteStream().copyTo(out)
                    }
                }

                _pdfDownloadState.value = PdfDownloadState.Ready(localFile, doc)

            } catch (e: kotlinx.coroutines.CancellationException) {
                // Cancelado a propósito por el usuario (botón "Cancelar") — cancelPdfDownload()
                // ya deja el estado en Idle, no lo pisamos con un error.
                throw e
            } catch (e: Exception) {
                _pdfDownloadState.value = PdfDownloadState.Error(
                    e.message ?: "Error al descargar el manual."
                )
            }
        }
    }

    fun resetPdfDownloadState() {
        _pdfDownloadState.value = PdfDownloadState.Idle
    }

    // Permite al usuario salir del modal "Descargando Manual" en cualquier momento en vez de
    // quedar atrapado ahí si la descarga se cuelga (ver ApiService.kt: timeouts de OkHttp) —
    // antes el AlertDialog no era cancelable y bloqueaba toda la navegación de la app.
    fun cancelPdfDownload() {
        pdfDownloadJob?.cancel()
        pdfDownloadJob = null
        _pdfDownloadState.value = PdfDownloadState.Idle
    }

    fun selectEquipment(equipment: Equipment?) {
        _selectedEquipment.value = equipment
        persistCurrentFilters()
    }

    fun selectComponent(component: Component?) {
        _selectedComponent.value = component
        persistCurrentFilters()
    }

    // Guarda el filtro de Equipo/Componente activo en la sesión actual, para poder
    // restaurarlo cuando se reabra esta conversación (ver selectSession).
    private fun persistCurrentFilters() {
        val sessionId = _activeSessionId.value ?: return
        viewModelScope.launch {
            DatabaseProvider.getDatabase().chatSessionDao().updateSessionFilters(
                sessionId = sessionId,
                equipmentId = _selectedEquipment.value?.id,
                componentId = _selectedComponent.value?.id
            )
        }
    }

    // Se llama desde los botones "Preguntar"/"Chat IA" que cuelgan de un documento
    // puntual (Biblioteca, Dashboard) — antes solo escribían una pregunta en texto libre
    // sin tocar los filtros, dejando al usuario con el equipo/componente equivocado
    // seleccionado (o ninguno). doc.code es en realidad el código del EQUIPO (ver
    // Repositories.kt: ApprovedDocumentDto.toDocument() mapea code = equipmentCode), así
    // que matchea de forma confiable contra _equipmentsList. doc.component es un string
    // con TODOS los nombres de componente unidos por ", " — solo se preselecciona el
    // componente si el documento tiene exactamente uno, para no adivinar mal.
    fun prefillFromDocument(doc: Document) {
        val equipment = _equipmentsList.value.firstOrNull { it.code == doc.code }
        selectEquipment(equipment)

        selectComponent(
            if (equipment != null) {
                _componentsList.value.firstOrNull {
                    it.equipmentId == equipment.id && it.name == doc.component
                }
            } else null
        )

        _inputText.value = "Dame información sobre el manual ${doc.title} con código ${doc.code}"
    }

    fun sendMessage() {
        val prompt = _inputText.value.trim()
        if (prompt.isEmpty()) return
        
        _inputText.value = ""
        _isLoading.value = true
        _error.value = null
        
        viewModelScope.launch {
            try {
                val db = DatabaseProvider.getDatabase()
                var sessionId = _activeSessionId.value
                
                if (sessionId == null) {
                    val user = SessionManager.instance.currentUser.value
                        ?: throw Exception("Usuario no autenticado.")
                    val newId = java.util.UUID.randomUUID().toString()
                    // El título completo se guarda para que el Dashboard (RecentChatRow, hasta
                    // 3 líneas) pueda mostrar más contexto de la consulta que el historial de
                    // Chat IA (1 línea, trunca visualmente con ellipsis).
                    val sessionTitle = if (prompt.length > 140) prompt.take(138) + "..." else prompt
                    val newSession = ChatSessionEntity(
                        id = newId,
                        userEmail = user.email,
                        title = sessionTitle,
                        timestamp = System.currentTimeMillis(),
                        faenaId = user.faenaActualId
                    )
                    db.chatSessionDao().insertSession(newSession)
                    selectSession(newId)
                    sessionId = newId
                } else {
                    val currentSession = db.chatSessionDao().getSessionById(sessionId)
                    if (currentSession != null && currentSession.title == "Nueva Consulta Técnica") {
                        val sessionTitle = if (prompt.length > 140) prompt.take(138) + "..." else prompt
                        db.chatSessionDao().insertSession(currentSession.copy(title = sessionTitle))
                    }
                }

                // 1. Save user message to database
                val userMsgId = java.util.UUID.randomUUID().toString()
                val userMsgEntity = ChatMessageEntity(
                    id = userMsgId,
                    sessionId = sessionId,
                    content = prompt,
                    sender = "user",
                    timestamp = System.currentTimeMillis(),
                    matchedDocumentsJson = "[]"
                )
                db.chatMessageDao().insertMessage(userMsgEntity)

                // 2. Query technical assistant backend
                val responseList = chatRepository.sendQuery(
                    prompt = prompt,
                    equipment = _selectedEquipment.value?.id,
                    component = _selectedComponent.value?.id
                )
                
                // Get the AI's generated response
                val aiResponse = responseList.lastOrNull { it.sender == "ai" }
                if (aiResponse != null) {
                    val containsNoInfo = aiResponse.content.contains("no contiene información específica", ignoreCase = true) ||
                                         aiResponse.content.contains("no encontré información", ignoreCase = true)
                    
                    val filteredDocs = if (containsNoInfo) emptyList() else aiResponse.matchedDocuments
                    
                    val aiMsgEntity = ChatMessageEntity(
                        id = java.util.UUID.randomUUID().toString(),
                        sessionId = sessionId,
                        content = aiResponse.content,
                        sender = "ai",
                        // Hora de recepción en el dispositivo, no aiResponse.timestamp (un string
                        // "HH:mm" ya formateado por el backend/repositorio, sin fecha — no sirve
                        // como valor ordenable en la entidad, ver ChatEntities.kt).
                        timestamp = System.currentTimeMillis(),
                        matchedDocumentsJson = DocumentConverter().toString(filteredDocs)
                    )
                    db.chatMessageDao().insertMessage(aiMsgEntity)
                }
            } catch (e: Exception) {
                _error.value = e.message ?: "Error al procesar la consulta técnica."
                val db = DatabaseProvider.getDatabase()
                val sessionId = _activeSessionId.value
                if (sessionId != null) {
                    val errorMsgEntity = ChatMessageEntity(
                        id = java.util.UUID.randomUUID().toString(),
                        sessionId = sessionId,
                        content = "⚠️ **Error técnico:** ${e.message ?: "Ocurrió un error inesperado al procesar la consulta"}. Por favor, intente de nuevo en unos momentos.",
                        sender = "ai",
                        timestamp = System.currentTimeMillis(),
                        matchedDocumentsJson = "[]"
                    )
                    db.chatMessageDao().insertMessage(errorMsgEntity)
                }
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun clearChat() {
        viewModelScope.launch {
            _error.value = null
            val sessionId = _activeSessionId.value
            if (sessionId != null) {
                val db = DatabaseProvider.getDatabase()
                db.chatMessageDao().deleteMessagesForSession(sessionId)
                
                // Re-add welcome message
                val greetingEntity = ChatMessageEntity(
                    id = java.util.UUID.randomUUID().toString(),
                    sessionId = sessionId,
                    content = greetingMessage(),
                    sender = "ai",
                    timestamp = System.currentTimeMillis(),
                    matchedDocumentsJson = "[]"
                )
                db.chatMessageDao().insertMessage(greetingEntity)
            }
        }
    }

    private fun formatChatTimestamp(millis: Long): String {
        val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
        return sdf.format(Date(millis))
    }
}

// 4. LIBRARY (BIBLIOTECA) VIEW MODEL
sealed interface LibraryUiState {
    object Loading : LibraryUiState
    data class Success(val documents: List<Document>) : LibraryUiState
    data class Error(val message: String) : LibraryUiState
}

sealed interface SyncBannerState {
    data class Info(val message: String) : SyncBannerState
    data class Wifi(val message: String) : SyncBannerState
    data class Error(val message: String) : SyncBannerState
}

@OptIn(kotlinx.coroutines.FlowPreview::class, kotlinx.coroutines.ExperimentalCoroutinesApi::class)
// El documento visto más su fecha/hora de última visualización (Document en sí es un DTO
// compartido con Biblioteca/Chat/Admin y no debe cargar un campo que solo aplica acá).
data class RecentlyViewedItem(val document: Document, val viewedAt: Long)

// Almacenamiento offline real (Perfil > "Almacenamiento offline") — ver
// LibraryViewModel.computeStorageStats. "Unused" = descargado pero nunca abierto.
data class StorageStats(
    val usedBytes: Long,
    val deviceTotalBytes: Long,
    val manualsCount: Int,
    val unusedBytes: Long,
    val unusedCount: Int
)

class LibraryViewModel(
    private val repository: DocumentsRepository = DocumentsRepositoryImpl()
) : ViewModel() {

    private val downloadedDao = DatabaseProvider.getDatabase().downloadedDocumentDao()
    private val recentlyViewedDao = DatabaseProvider.getDatabase().recentlyViewedDocumentDao()

    // Acotado al usuario logueado — mismo criterio que ChatViewModel.sessionsList: sin esto,
    // un dispositivo compartido entre cuentas mostraba los documentos descargados de
    // cualquier cuenta anterior como si fueran del usuario actual.
    val downloadedDocuments: StateFlow<List<DownloadedDocumentEntity>> = SessionManager.instance.currentUser
        .flatMapLatest { user ->
            if (user == null) flowOf(emptyList()) else downloadedDao.getAllDownloadedDocuments(user.email)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Para la sección "Últimos documentos visualizados" del Dashboard operativo del Técnico.
    // Acotado también a la faena activa (no solo al usuario) — antes un documento abierto en
    // una faena seguía apareciendo como "reciente" después de cambiar a otra.
    val recentlyViewedDocuments: StateFlow<List<RecentlyViewedItem>> = SessionManager.instance.currentUser
        .flatMapLatest { user ->
            if (user == null || user.faenaActualId == null) flowOf(emptyList())
            else recentlyViewedDao.getRecentlyViewed(user.email, user.faenaActualId, limit = 2)
        }
        .map { entities ->
            entities.map { e ->
                RecentlyViewedItem(
                    document = Document(
                        id = e.id,
                        title = e.title,
                        code = e.code,
                        equipment = e.equipment,
                        component = e.component,
                        category = e.category,
                        uploadDate = e.uploadDate,
                        fileSize = e.fileSize,
                        status = e.status
                    ),
                    viewedAt = e.viewedAt
                )
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _uiState = MutableStateFlow<LibraryUiState>(LibraryUiState.Loading)
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()
    
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private var searchJob: kotlinx.coroutines.Job? = null

    // Map of document ID to download progress (0f to 1f)
    private val _downloadProgress = MutableStateFlow<Map<String, Float>>(emptyMap())
    val downloadProgress: StateFlow<Map<String, Float>> = _downloadProgress.asStateFlow()

    private val _offlineOnly = MutableStateFlow(false)
    val offlineOnly: StateFlow<Boolean> = _offlineOnly.asStateFlow()

    private val _categories = MutableStateFlow<List<Category>>(emptyList())
    val categories: StateFlow<List<Category>> = _categories.asStateFlow()

    // null = "Todos" (sin filtro de categoría)
    private val _selectedCategory = MutableStateFlow<Category?>(null)
    val selectedCategory: StateFlow<Category?> = _selectedCategory.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    // Momento (epoch millis) de la última sincronización exitosa de manuales, para mostrar
    // "actualizado hace X" en el Dashboard del Técnico. Se siembra al iniciar sesión desde
    // el cursor persistido (SyncPreferences) y se refresca cada vez que una sincronización
    // completa sin fallas. null = todavía no se ha sincronizado en este dispositivo/usuario.
    private val _lastSyncAt = MutableStateFlow<Long?>(null)
    val lastSyncAt: StateFlow<Long?> = _lastSyncAt.asStateFlow()

    private val _pdfDownloadState = MutableStateFlow<PdfDownloadState>(PdfDownloadState.Idle)
    val pdfDownloadState: StateFlow<PdfDownloadState> = _pdfDownloadState.asStateFlow()

    // Estadísticas reales de almacenamiento offline, para Perfil > "Almacenamiento offline".
    // Se recalcula (bytes reales de disco, no el string "fileSize" del backend) cada vez que
    // cambia la lista de descargados — ver recolección en init más abajo.
    private val _storageStats = MutableStateFlow<StorageStats?>(null)
    val storageStats: StateFlow<StorageStats?> = _storageStats.asStateFlow()

    private val _syncBanner = MutableStateFlow<SyncBannerState?>(null)
    val syncBanner: StateFlow<SyncBannerState?> = _syncBanner.asStateFlow()

    // Listas de opciones para el formulario de "Subir Documento" (Equipo/Componente).
    // Son solo de lectura/carga: la SELECCIÓN vive como estado local en la pantalla, no
    // aquí — este ViewModel es compartido con la Biblioteca, y reutilizar un StateFlow de
    // "seleccionado" acoplaría el formulario de subida con el filtro activo de la Biblioteca.
    private val _equipments = MutableStateFlow<List<Equipment>>(emptyList())
    val equipments: StateFlow<List<Equipment>> = _equipments.asStateFlow()

    private val _components = MutableStateFlow<List<Component>>(emptyList())
    val components: StateFlow<List<Component>> = _components.asStateFlow()

    fun loadEquipmentsForUpload() {
        viewModelScope.launch {
            try {
                _equipments.value = repository.getEquipments()
            } catch (e: Exception) {
                android.util.Log.e("LibraryViewModel", "Error cargando equipos", e)
            }
        }
    }

    fun loadComponentsForEquipment(equipmentId: String?) {
        viewModelScope.launch {
            try {
                _components.value = repository.getComponents(equipmentId)
            } catch (e: Exception) {
                android.util.Log.e("LibraryViewModel", "Error cargando componentes", e)
            }
        }
    }

    init {
        // Link offlineOnly state to SessionManager isOnline (conectividad real, no manual)
        viewModelScope.launch {
            SessionManager.instance.isOnline.collect { online ->
                _offlineOnly.value = !online
                loadDocuments(_searchQuery.value)
            }
        }
        // Collect downloadedDocuments so if we are in offlineMode we can update the lists dynamically
        viewModelScope.launch {
            downloadedDocuments.collect {
                if (_offlineOnly.value) {
                    loadDocuments(_searchQuery.value)
                }
            }
        }
        // Recalcula el almacenamiento offline real cada vez que cambia la lista de
        // descargados (nueva descarga, liberación, o cambio de usuario).
        viewModelScope.launch {
            downloadedDocuments.collect { docs ->
                _storageStats.value = computeStorageStats(docs)
            }
        }
        // Reacciona a transiciones de conectividad real: Wi-Fi dispara auto-descarga,
        // datos móviles solo avisa la cantidad de manuales pendientes. Se ignora mientras
        // no haya sesión iniciada (LibraryViewModel se crea antes del login) para no lanzar
        // sincronizaciones sin token de autenticación.
        viewModelScope.launch {
            combine(
                SessionManager.instance.isOnline,
                SessionManager.instance.isWifi,
                SessionManager.instance.currentUser
            ) { online, wifi, user -> Triple(online, wifi, user != null) }
                .debounce(1500)
                .distinctUntilChanged()
                .collect { (online, wifi, loggedIn) ->
                    if (!loggedIn) return@collect
                    when {
                        wifi -> syncDocumentsBackground()
                        online -> checkPendingManualsOnCellular()
                        else -> SessionManager.instance.pendingManualsToDownload.value = 0
                    }
                }
        }
        // Categorías reales (BD) para los chips de filtro rápido. Se recarga cuando hay
        // sesión iniciada — LibraryViewModel se crea antes del login, así que un fetch
        // único en init() se ejecutaría sin token y quedaría vacío para siempre.
        viewModelScope.launch {
            SessionManager.instance.currentUser.collect { user ->
                if (user != null) {
                    try {
                        _categories.value = repository.getCategorias()
                    } catch (e: Exception) {
                        android.util.Log.e("LibraryViewModel", "Error cargando categorías", e)
                    }
                }
            }
        }
        // Siembra "última sincronización" desde el cursor persistido al cambiar de usuario, para
        // que el Dashboard muestre el estado real ya en el primer render (antes de que se dispare
        // la primera auto-sincronización de la sesión).
        viewModelScope.launch {
            SessionManager.instance.currentUser.collect { user ->
                _lastSyncAt.value = user?.let { parseUtcIsoToMillis(SyncPreferences.getLastSyncDate(it.email)) }
            }
        }
        // Antes la lista de documentos solo se recargaba al terminar syncDocumentsBackground
        // (más abajo), que hace descargas de red antes de refrescar — al cambiar de faena se
        // veían por un momento los documentos de la faena anterior hasta que esa sincronización
        // terminaba. Este collector limpia la lista (loadDocuments ya pone LibraryUiState.Loading
        // de entrada) apenas cambia la faena activa, sin esperar la sincronización.
        viewModelScope.launch {
            SessionManager.instance.currentUser.collect { user ->
                if (user != null) loadDocuments(_searchQuery.value)
            }
        }
        loadDocuments()
    }

    fun selectCategory(category: Category?) {
        _selectedCategory.value = category
        loadDocuments(_searchQuery.value)
    }

    fun dismissSyncBanner() {
        _syncBanner.value = null
    }

    private fun nowUtcIso(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date())
    }

    // Inversa de nowUtcIso(): convierte el cursor persistido (ISO UTC sin zona) a epoch millis
    // para poder mostrar el tiempo relativo. Devuelve null si no hay valor o no se puede parsear.
    private fun parseUtcIsoToMillis(iso: String?): Long? {
        if (iso.isNullOrBlank()) return null
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
            sdf.timeZone = TimeZone.getTimeZone("UTC")
            sdf.parse(iso)?.time
        } catch (e: Exception) {
            null
        }
    }

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            kotlinx.coroutines.delay(200) // Debounce typing for real-time responsiveness
            loadDocuments(query)
        }
    }

    fun loadDocuments(query: String? = null) {
        viewModelScope.launch {
            _uiState.value = LibraryUiState.Loading
            try {
                val docs = if (_offlineOnly.value) {
                    downloadedDocuments.value.filter {
                        query.isNullOrEmpty() ||
                        it.title.contains(query, ignoreCase = true) ||
                        it.code.contains(query, ignoreCase = true) ||
                        it.equipment.contains(query, ignoreCase = true) ||
                        it.component.contains(query, ignoreCase = true) ||
                        it.category.contains(query, ignoreCase = true)
                    }.map {
                        Document(
                            id = it.id,
                            title = it.title,
                            code = it.code,
                            equipment = it.equipment,
                            component = it.component,
                            category = it.category,
                            uploadDate = it.uploadDate,
                            fileSize = it.fileSize,
                            status = it.status
                        )
                    }
                } else {
                    repository.getDocuments(query)
                }

                val selectedCat = _selectedCategory.value
                val filtered = if (selectedCat == null) docs
                    else docs.filter { it.category.equals(selectedCat.name, ignoreCase = true) }

                _uiState.value = LibraryUiState.Success(filtered)
            } catch (e: Exception) {
                _uiState.value = LibraryUiState.Error(e.message ?: "Error al cargar biblioteca.")
            }
        }
    }

    fun downloadDocument(doc: Document) {
        viewModelScope.launch {
            val docId = doc.id
            _downloadProgress.value = _downloadProgress.value + (docId to 0.1f)

            try {
                _downloadProgress.value = _downloadProgress.value + (docId to 0.5f)
                val file = repository.downloadAndSavePdf(doc)
                _downloadProgress.value = _downloadProgress.value + (docId to 1.0f)
                if (file == null) {
                    _syncBanner.value = SyncBannerState.Error("No se pudo descargar '${doc.title}'.")
                }
            } catch (e: Exception) {
                _syncBanner.value = SyncBannerState.Error("Error al descargar '${doc.title}': ${e.message ?: "desconocido"}")
            }

            kotlinx.coroutines.delay(500)
            _downloadProgress.value = _downloadProgress.value - docId

            // Re-trigger document load if currently in offline mode
            loadDocuments(_searchQuery.value)
        }
    }

    /** Auto-descarga de manuales pendientes. Solo debe dispararse con Wi-Fi real. */
    fun syncDocumentsBackground() {
        if (_offlineOnly.value || _isSyncing.value) return
        val userEmail = SessionManager.instance.currentUser.value?.email ?: return
        viewModelScope.launch {
            _isSyncing.value = true
            try {
                val localIds = downloadedDocuments.first().map { it.id }.toSet()
                // Si no hay nada descargado localmente, se ignora el cursor y se trae todo —
                // sin esto, un caché local vacío (reinstalación, "Borrar datos" de la app, o
                // una migración destructiva de Room como la de la v6) combinado con un cursor
                // de sincronización que sigue apuntando a la última vez que este usuario
                // sincronizó, hacía que el backend devolviera 0 documentos "nuevos" (nada
                // cambió desde ese cursor) aunque localmente no hubiera ni un solo manual
                // descargado — la sincronización automática se quedaba sin hacer nada.
                val desde = if (localIds.isEmpty()) null else SyncPreferences.getLastSyncDate(userEmail)
                val remoteDocs = repository.getDocumentosSincronizar(desde)
                val toDownload = remoteDocs.filter { it.id !in localIds }

                var failedCount = 0
                for (doc in toDownload) {
                    val file = repository.downloadAndSavePdf(doc)
                    if (file == null) failedCount++
                }

                // Solo se avanza el cursor si TODO se descargó bien. Antes se avanzaba
                // siempre — si un solo documento fallaba (hiccup de red, etc.), el cursor
                // igual quedaba apuntando a "ahora", y como la sincronización es incremental
                // ("qué cambió desde X"), ese documento quedaba excluido para siempre de
                // las sincronizaciones automáticas futuras (solo la descarga manual lo salvaba,
                // porque no consulta este cursor). Si hubo fallas, se deja el cursor como estaba
                // para que el próximo intento vuelva a pedir el mismo rango y reintente.
                if (failedCount == 0) {
                    SyncPreferences.setLastSyncDate(userEmail, nowUtcIso())
                    _lastSyncAt.value = System.currentTimeMillis()
                }
                SessionManager.instance.pendingManualsToDownload.value = 0
                loadDocuments(_searchQuery.value)

                _syncBanner.value = when {
                    toDownload.isEmpty() -> null
                    failedCount == 0 -> SyncBannerState.Info("${toDownload.size} manual(es) descargado(s) automáticamente (Wi-Fi).")
                    else -> SyncBannerState.Error("No se pudieron descargar $failedCount de ${toDownload.size} manuales.")
                }
            } catch (e: Exception) {
                // Falla silenciosa aceptable (mismo criterio que checkPendingManualsOnCellular):
                // esto es una sincronización automática en segundo plano, no una acción que el
                // usuario disparó — si justo se cortó la conexión (p.ej. entrando a socavón),
                // no tiene sentido mostrarle un mensaje de excepción técnica cruda. Se reintenta
                // solo en la próxima transición de red o la próxima vez que se abra Biblioteca.
                android.util.Log.e("LibraryViewModel", "Error en sincronización automática en Wi-Fi", e)
            } finally {
                _isSyncing.value = false
            }
        }
    }

    /** En datos móviles no se descarga automáticamente: solo se informa cuántos manuales hay pendientes. */
    private fun checkPendingManualsOnCellular() {
        val userEmail = SessionManager.instance.currentUser.value?.email ?: return
        viewModelScope.launch {
            try {
                val localIds = downloadedDocuments.first().map { it.id }.toSet()
                val desde = if (localIds.isEmpty()) null else SyncPreferences.getLastSyncDate(userEmail)
                val remoteDocs = repository.getDocumentosSincronizar(desde)
                val pending = remoteDocs.count { it.id !in localIds }

                SessionManager.instance.pendingManualsToDownload.value = pending
                _syncBanner.value = if (pending > 0) {
                    SyncBannerState.Wifi("Hay $pending manual(es) nuevo(s) disponible(s) — conéctate a Wi-Fi o descarga manualmente.")
                } else null
            } catch (e: Exception) {
                // Falla silenciosa aceptable: se reintentará en la próxima transición de red.
                android.util.Log.e("LibraryViewModel", "Error comprobando pendientes en datos móviles", e)
            }
        }
    }

    /**
     * Chequeo de pendientes al ENTRAR a la Biblioteca (complementa, no reemplaza, el
     * disparador por transición de conectividad de init{}). Ese disparador solo reacciona
     * a CAMBIOS de estado (offline→Wi-Fi, login) — si el usuario ya estaba conectado al
     * mismo Wi-Fi cuando un documento se aprobó, nunca hay una transición que lo dispare,
     * y el manual queda "Pendiente de descargar" para siempre. Esta función cubre ese caso
     * revisando cada vez que se abre la pantalla, sin depender de que la conexión cambie.
     */
    fun checkForPendingDocuments() {
        when {
            SessionManager.instance.isWifi.value -> syncDocumentsBackground()
            SessionManager.instance.isOnline.value -> checkPendingManualsOnCellular()
        }
    }

    fun openPdfPreview(doc: Document) {
        viewModelScope.launch {
            val userEmail = SessionManager.instance.currentUser.value?.email
            val downloadedDoc = if (userEmail == null) null else kotlinx.coroutines.Dispatchers.IO.let {
                kotlinx.coroutines.withContext(it) {
                    downloadedDao.getDownloadedDocumentById(doc.id, userEmail)
                }
            }
            if (downloadedDoc != null) {
                val offlineFile = java.io.File(downloadedDoc.localFilePath)
                if (offlineFile.exists()) {
                    _pdfDownloadState.value = PdfDownloadState.Ready(offlineFile, doc)
                    return@launch
                }
            }
            // Not local, download it on the fly
            _pdfDownloadState.value = PdfDownloadState.Downloading(doc.title)
            val file = repository.downloadAndSavePdf(doc)
            if (file != null) {
                _pdfDownloadState.value = PdfDownloadState.Ready(file, doc)
            } else {
                _pdfDownloadState.value = PdfDownloadState.Error("No se pudo cargar el PDF.")
            }
        }
    }

    fun closePdfPreview() {
        _pdfDownloadState.value = PdfDownloadState.Idle
    }

    fun removeDownloadedDocument(id: String) {
        viewModelScope.launch {
            val userEmail = SessionManager.instance.currentUser.value?.email ?: return@launch
            downloadedDao.deleteDownloadedDocument(id, userEmail)
            loadDocuments(_searchQuery.value)
        }
    }

    // Bytes reales de disco (no el string "fileSize" del backend) + capacidad real de la
    // partición donde vive filesDir — usado por Perfil > "Almacenamiento offline". "No usados"
    // = descargados que nunca aparecen en recently_viewed_documents (nunca se han abierto).
    private suspend fun computeStorageStats(docs: List<DownloadedDocumentEntity>): StorageStats {
        val userEmail = SessionManager.instance.currentUser.value?.email
        return withContext(Dispatchers.IO) {
            val viewedIds = userEmail?.let { recentlyViewedDao.getAllViewedIds(it) }?.toSet() ?: emptySet()
            var usedBytes = 0L
            var unusedBytes = 0L
            var unusedCount = 0
            for (doc in docs) {
                val bytes = doc.localFilePath.takeIf { it.isNotBlank() }
                    ?.let { File(it) }
                    ?.takeIf { it.exists() }
                    ?.length() ?: 0L
                usedBytes += bytes
                if (doc.id !in viewedIds) {
                    unusedBytes += bytes
                    unusedCount++
                }
            }
            val deviceTotalBytes = try {
                val statFs = android.os.StatFs(DatabaseProvider.getContext().filesDir.path)
                statFs.blockCountLong * statFs.blockSizeLong
            } catch (e: Exception) {
                0L
            }
            StorageStats(
                usedBytes = usedBytes,
                deviceTotalBytes = deviceTotalBytes,
                manualsCount = docs.size,
                unusedBytes = unusedBytes,
                unusedCount = unusedCount
            )
        }
    }

    /** Borra de verdad (archivo + fila de Room) los manuales descargados que nunca se han
     * abierto — acción real detrás del botón "Liberar no usados" de Perfil. */
    fun deleteUnusedDownloads() {
        viewModelScope.launch {
            val userEmail = SessionManager.instance.currentUser.value?.email ?: return@launch
            withContext(Dispatchers.IO) {
                val viewedIds = recentlyViewedDao.getAllViewedIds(userEmail).toSet()
                downloadedDocuments.value
                    .filter { it.id !in viewedIds }
                    .forEach { doc ->
                        doc.localFilePath.takeIf { it.isNotBlank() }?.let { File(it).delete() }
                        downloadedDao.deleteDownloadedDocument(doc.id, userEmail)
                    }
            }
            loadDocuments(_searchQuery.value)
        }
    }

    fun getOfflineContentForDocument(doc: Document): String {
        return when (doc.id) {
            "DOC-001" -> """
                ### SISTEMA DE ENFRIAMIENTO CAT 797F
                
                **1. ESPECIFICACIONES:**
                - Temperatura de operación normal: 85°C - 98°C
                - Capacidad del sistema: 1100 L (refrigerante CAT ELC)
                - Presión máxima del circuito: 15 PSI
                
                **2. PROTOCOLO DE ALTA TEMPERATURA (>102°C):**
                - Reducir marcha e incrementar RPM a 1800-2000 (ralentí alto) para activar bombas hidráulicas del ventilador.
                - Si la temperatura sigue subiendo a 105°C, detener de inmediato en Safe Zone.
                - **PELIGRO:** Nunca retirar la tapa de presión con el motor caliente.
                
                **3. PUNTOS DE REVISIÓN CLAVE:**
                - Radiador (obstrucción por barro/polvo).
                - Tensión de correas de bomba de agua.
                - Sensores de temperatura de refrigerante de culata.
            """.trimIndent()
            
            "DOC-002" -> """
                ### SISTEMA HIDRÁULICO KOMATSU 930E-5
                
                **1. ESPECIFICACIONES DE PRESIÓN:**
                - Dirección (Standby): 350 ± 20 PSI
                - Dirección (Alivio Máximo): 3000 PSI
                - Cilindros de Levante (Alivio): 2500 ± 50 PSI
                - Acumuladores de Dirección: Precarga de Nitrógeno de 1000 PSI a 21°C
                
                **2. DIAGNÓSTICO DE PRESIÓN BAJA:**
                - Verificar nivel en visor de estanque hidráulico principal.
                - Comprobar interruptor de límite del selector de levante.
                - Purga manual de acumuladores: abrir válvulas de drena de forma lenta hasta despresurizar totalmente.
                
                **3. PROCEDIMIENTO DE EMERGENCIA DE DIRECCIÓN:**
                - El sistema cuenta con acumuladores capaces de proveer hasta 3 ciclos completos de giro en parada de motor diésel.
            """.trimIndent()
            
            "DOC-003" -> """
                ### PROCEDIMIENTO CAMBIO NEUMÁTICOS OTR
                
                **1. EQUIPO REQUERIDO:**
                - Manipulador de neumáticos OTR (Wheel Handler).
                - Llave de impacto hidráulica (1.5" drive).
                - Gatas hidráulicas de botella de 150 toneladas con bloqueos mecánicos.
                
                **2. SECUENCIA DE TRABAJO SEGURO (AST):**
                - Estacionar en taller de neumáticos (Tyre Bay) en superficie nivelada y firme.
                - Instalar bloqueos de aislamiento físico (Lockout / Tagout) en interruptores de batería y parqueo.
                - Desinflar completamente el neumático antes de remover pernos de la pestaña.
                - **NUNCA** situarse en la trayectoria directa de la pestaña metálica del neumático.
            """.trimIndent()
            
            "DOC-004" -> """
                ### ESQUEMA ALTERNADOR DE TRACCIÓN GE
                
                **1. ESPECIFICACIONES ELÉCTRICAS:**
                - Alternador principal: GE GTA39
                - Voltaje máximo rectificado: 2600 VDC
                - Corriente continua máxima: 1800 A
                - Sistema de control de excitación: Inversor de excitación de alternador (AFI)
                
                **2. PROTOCOLO DE AISLAMIENTO ELÉCTRICO:**
                - Esperar 5 minutos tras apagado del motor diésel para permitir la descarga completa de los condensadores del link DC.
                - Verificar voltaje cero (< 50V) en barras principales usando multímetro calibrado de categoría IV.
                - Aplicar tierras portátiles de seguridad antes de intervenir barras.
            """.trimIndent()
            
            "DOC-005" -> """
                ### AJUSTE DE VÁLVULAS MOTOR MTU 4000
                
                **1. HOJA DE DATOS TÉCNICOS:**
                - Motor: MTU 20V 4000 C22 / C23
                - Luz de válvula de admisión (Frío): 0.40 mm
                - Luz de válvula de escape (Frío): 0.60 mm
                - Secuencia de encendido: Ver tabla oficial en manual físico.
                
                **2. PROCEDIMIENTO DE AJUSTE:**
                - Rotar el cigüeñal usando el dispositivo manual de giro hasta alinear marca de TDC del cilindro 1.
                - Utilizar galgas de espesores calibradas.
                - Apretar contratuerca del tornillo de ajuste a un torque de 45 Nm.
                - Volver a medir la luz después de apretar la contratuerca.
            """.trimIndent()

            else -> """
                ### ESPECIFICACIONES GENERALES DEL MANUAL: ${doc.title}
                
                Código de Control: ${doc.code}
                Categoría Técnica: ${doc.category}
                Equipo Compatible: ${doc.equipment}
                Componente: ${doc.component}
                
                ---
                **PROTOCOLO OFF-LINE PARA MINA SUBTERRÁNEA:**
                - Mantenga este documento guardado en el almacenamiento local de su dispositivo móvil.
                - Antes de descender a faena, asegúrese de que el estado figure como "Descargado / Disponible Offline".
                - Ante cualquier duda crítica sobre límites de torque o presiones del fabricante, consulte con la jefatura de turno antes de realizar intervenciones complejas.
            """.trimIndent()
        }
    }

    fun uploadDocument(
        title: String,
        categoryId: String,
        equipmentId: String,
        componentId: String?,
        fileUri: String,
        onComplete: () -> Unit,
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            try {
                repository.uploadDocument(title, categoryId, equipmentId, componentId, fileUri)
                if (!SessionManager.instance.isOnline.value) {
                    SessionManager.instance.pendingChangesCount.value += 1
                }
                loadDocuments(_searchQuery.value)
                SessionManager.instance.notifyDocumentsChanged()
                onComplete()
            } catch (e: Exception) {
                onError(e.message ?: "Error al subir el documento.")
            }
        }
    }

    fun deleteDocument(id: String) {
        viewModelScope.launch {
            try {
                val success = repository.deleteDocument(id)
                if (success) {
                    loadDocuments(_searchQuery.value)
                }
            } catch (e: Exception) {
                // handle error
            }
        }
    }
}

// 5. MAINTAINERS & ADMINISTRATIVE VIEW MODEL
// Adaptador liviano solo para reutilizar PdfViewerDialog (espera un Document) al
// previsualizar un PendingDocument antes de aprobar/rechazar.
private fun PendingDocument.toDocument(): Document = Document(
    id = versionId,
    title = title,
    code = equipmentCode,
    equipment = equipmentName,
    component = componentNames.joinToString(", ").ifBlank { "Sin componente asignado" },
    category = categoryName,
    uploadDate = createdAt.substringBefore("T"),
    fileSize = "${sizeBytes / 1024 / 1024} MB",
    status = "Pendiente"
)

class MaintainersViewModel(
    private val repository: DocumentsRepository = DocumentsRepositoryImpl()
) : ViewModel() {
    
    private val _equipments = MutableStateFlow<List<Equipment>>(emptyList())
    val equipments: StateFlow<List<Equipment>> = _equipments.asStateFlow()
    
    private val _components = MutableStateFlow<List<Component>>(emptyList())
    val components: StateFlow<List<Component>> = _components.asStateFlow()
    
    private val _pendingDocuments = MutableStateFlow<List<PendingDocument>>(emptyList())
    val pendingDocuments: StateFlow<List<PendingDocument>> = _pendingDocuments.asStateFlow()

    private val _categories = MutableStateFlow<List<Category>>(emptyList())
    val categories: StateFlow<List<Category>> = _categories.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    // Errores de carga/aprobación/rechazo de documentos pendientes (a diferencia del resto
    // de este ViewModel, este flujo sí necesita mostrar errores reales al usuario).
    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    // true mientras approveDocument/rejectDocument está en vuelo — la pantalla de revisión
    // muestra un loader bloqueante con esto en vez de navegar de vuelta a la lista de inmediato,
    // que antes dejaba ver la lista vieja un instante y luego el documento desaparecía de golpe.
    private val _isSubmittingAction = MutableStateFlow(false)
    val isSubmittingAction: StateFlow<Boolean> = _isSubmittingAction.asStateFlow()

    private val _pdfDownloadState = MutableStateFlow<PdfDownloadState>(PdfDownloadState.Idle)
    val pdfDownloadState: StateFlow<PdfDownloadState> = _pdfDownloadState.asStateFlow()

    // Documento elegido en la lista de Validaciones para revisar en SignageValidationReviewScreen
    // — se guarda acá en vez de pasarlo como argumento de navegación (patrón ya usado para la
    // sesión de chat seleccionada), ya que la app no usa argumentos de ruta en ningún otro lado.
    private val _selectedPendingDocument = MutableStateFlow<PendingDocument?>(null)
    val selectedPendingDocument: StateFlow<PendingDocument?> = _selectedPendingDocument.asStateFlow()

    fun selectPendingDocumentForReview(doc: PendingDocument) {
        _selectedPendingDocument.value = doc
    }

    init {
        // MaintainersViewModel se crea al arrancar la app (antes del login, igual que
        // LibraryViewModel), sin token todavía. getEquipments()/getComponents()/getCategorias()
        // devuelven lista vacía en silencio sin token (no lanzan excepción), así que un solo
        // intento en init() dejaría los 3 mantenedores vacíos para siempre. Se recargan cuando
        // el login efectivamente ocurre (y de nuevo si el usuario cambia, ej. logout/login).
        viewModelScope.launch {
            SessionManager.instance.currentUser.collect { user ->
                if (user != null) {
                    loadAllData()
                    loadPendingDocuments()
                }
            }
        }
        // Refresca la cola de Validaciones cuando se sube un documento nuevo (u otra pantalla
        // cambia el estado de alguno) — sin esto, un documento recién subido quedaba invisible
        // aquí hasta que el usuario forzara un refresh manual (ej. logout/login).
        viewModelScope.launch {
            SessionManager.instance.documentsVersion.collect {
                if (SessionManager.instance.currentUser.value != null) loadPendingDocuments()
            }
        }
    }

    fun dismissActionError() {
        _actionError.value = null
    }

    fun loadAllData() {
        _isLoading.value = true
        viewModelScope.launch {
            try {
                // El mantenedor debe seguir mostrando los registros deshabilitados (con
                // opción de rehabilitar), a diferencia de otras pantallas (Biblioteca, Subir
                // Documento) que solo deben ofrecer los activos.
                _equipments.value = repository.getEquipments(includeInactive = true)
                _components.value = repository.getComponents(includeInactive = true)
                _categories.value = repository.getCategorias(includeInactive = true)
            } catch (e: Exception) {
                // handle error
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun loadPendingDocuments() {
        viewModelScope.launch {
            try {
                _pendingDocuments.value = repository.getPendingDocuments()
                _actionError.value = null
            } catch (e: Exception) {
                _actionError.value = e.message ?: "Error al cargar documentos pendientes."
            }
        }
    }

    fun approveDocument(versionId: String, notas: String?, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSubmittingAction.value = true
            try {
                repository.approveDocument(versionId, notas)
                loadPendingDocuments()
                SessionManager.instance.notifyDocumentsChanged()
                _actionError.value = null
                onSuccess()
            } catch (e: Exception) {
                _actionError.value = e.message ?: "Error al aprobar el documento."
            } finally {
                _isSubmittingAction.value = false
            }
        }
    }

    fun rejectDocument(versionId: String, notas: String?, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSubmittingAction.value = true
            try {
                repository.rejectDocument(versionId, notas)
                loadPendingDocuments()
                SessionManager.instance.notifyDocumentsChanged()
                _actionError.value = null
                onSuccess()
            } catch (e: Exception) {
                _actionError.value = e.message ?: "Error al rechazar el documento."
            } finally {
                _isSubmittingAction.value = false
            }
        }
    }

    fun previewPendingDocument(doc: PendingDocument) {
        viewModelScope.launch {
            _pdfDownloadState.value = PdfDownloadState.Downloading(doc.title)
            val file = repository.downloadPendingPdf(doc.versionId)
            _pdfDownloadState.value = if (file != null) {
                PdfDownloadState.Ready(file, doc.toDocument())
            } else {
                PdfDownloadState.Error("No se pudo cargar el PDF.")
            }
        }
    }

    fun closePdfPreview() {
        _pdfDownloadState.value = PdfDownloadState.Idle
    }

    // --- Equipos ---
    // Todas las mutaciones de Equipos/Componentes/Categorías reutilizan _isSubmittingAction
    // (mismo flag que approveDocument/rejectDocument) + onSuccess: la pantalla mantiene el
    // diálogo abierto con un loader hasta que la operación termina, en vez de cerrarlo de
    // inmediato y refrescar la lista de golpe sin avisar que algo se estaba guardando.

    fun createEquipment(code: String, name: String, location: String?, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSubmittingAction.value = true
            try {
                repository.createEquipment(code, name, location)
                _equipments.value = repository.getEquipments(includeInactive = true)
                _actionError.value = null
                onSuccess()
            } catch (e: Exception) {
                _actionError.value = e.message ?: "Error al crear el equipo."
            } finally {
                _isSubmittingAction.value = false
            }
        }
    }

    fun updateEquipment(id: String, code: String, name: String, location: String?, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSubmittingAction.value = true
            try {
                repository.updateEquipment(id, code, name, location)
                _equipments.value = repository.getEquipments(includeInactive = true)
                _actionError.value = null
                onSuccess()
            } catch (e: Exception) {
                _actionError.value = e.message ?: "Error al actualizar el equipo."
            } finally {
                _isSubmittingAction.value = false
            }
        }
    }

    fun deleteEquipment(id: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSubmittingAction.value = true
            try {
                repository.deleteEquipment(id)
                _equipments.value = repository.getEquipments(includeInactive = true)
                _actionError.value = null
                onSuccess()
            } catch (e: Exception) {
                _actionError.value = e.message ?: "Error al deshabilitar el equipo."
            } finally {
                _isSubmittingAction.value = false
            }
        }
    }

    fun activateEquipment(id: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSubmittingAction.value = true
            try {
                repository.activateEquipment(id)
                _equipments.value = repository.getEquipments(includeInactive = true)
                _actionError.value = null
                onSuccess()
            } catch (e: Exception) {
                _actionError.value = e.message ?: "Error al habilitar el equipo."
            } finally {
                _isSubmittingAction.value = false
            }
        }
    }

    // --- Componentes ---

    fun createComponent(equipmentId: String, code: String, name: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSubmittingAction.value = true
            try {
                repository.createComponent(equipmentId, code, name)
                _components.value = repository.getComponents(includeInactive = true)
                _actionError.value = null
                onSuccess()
            } catch (e: Exception) {
                _actionError.value = e.message ?: "Error al crear el componente."
            } finally {
                _isSubmittingAction.value = false
            }
        }
    }

    fun updateComponent(id: String, code: String, name: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSubmittingAction.value = true
            try {
                repository.updateComponent(id, code, name)
                _components.value = repository.getComponents(includeInactive = true)
                _actionError.value = null
                onSuccess()
            } catch (e: Exception) {
                _actionError.value = e.message ?: "Error al actualizar el componente."
            } finally {
                _isSubmittingAction.value = false
            }
        }
    }

    fun deleteComponent(id: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSubmittingAction.value = true
            try {
                repository.deleteComponent(id)
                _components.value = repository.getComponents(includeInactive = true)
                _actionError.value = null
                onSuccess()
            } catch (e: Exception) {
                _actionError.value = e.message ?: "Error al deshabilitar el componente."
            } finally {
                _isSubmittingAction.value = false
            }
        }
    }

    fun activateComponent(id: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSubmittingAction.value = true
            try {
                repository.activateComponent(id)
                _components.value = repository.getComponents(includeInactive = true)
                _actionError.value = null
                onSuccess()
            } catch (e: Exception) {
                _actionError.value = e.message ?: "Error al habilitar el componente."
            } finally {
                _isSubmittingAction.value = false
            }
        }
    }

    // --- Categorías ---

    fun createCategoria(name: String, description: String?, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSubmittingAction.value = true
            try {
                repository.createCategoria(name, description)
                _categories.value = repository.getCategorias(includeInactive = true)
                _actionError.value = null
                onSuccess()
            } catch (e: Exception) {
                _actionError.value = e.message ?: "Error al crear la categoría."
            } finally {
                _isSubmittingAction.value = false
            }
        }
    }

    fun updateCategoria(id: String, name: String, description: String?, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSubmittingAction.value = true
            try {
                repository.updateCategoria(id, name, description)
                _categories.value = repository.getCategorias(includeInactive = true)
                _actionError.value = null
                onSuccess()
            } catch (e: Exception) {
                _actionError.value = e.message ?: "Error al actualizar la categoría."
            } finally {
                _isSubmittingAction.value = false
            }
        }
    }

    fun deleteCategoria(id: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSubmittingAction.value = true
            try {
                repository.deleteCategoria(id)
                _categories.value = repository.getCategorias(includeInactive = true)
                _actionError.value = null
                onSuccess()
            } catch (e: Exception) {
                _actionError.value = e.message ?: "Error al deshabilitar la categoría."
            } finally {
                _isSubmittingAction.value = false
            }
        }
    }

    fun activateCategoria(id: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSubmittingAction.value = true
            try {
                repository.activateCategoria(id)
                _categories.value = repository.getCategorias(includeInactive = true)
                _actionError.value = null
                onSuccess()
            } catch (e: Exception) {
                _actionError.value = e.message ?: "Error al habilitar la categoría."
            } finally {
                _isSubmittingAction.value = false
            }
        }
    }
}

// 5b. DOCUMENT MANAGEMENT (GESTIÓN DE DOCUMENTOS) VIEW MODEL
class DocumentManagementViewModel(
    private val repository: DocumentsRepository = DocumentsRepositoryImpl()
) : ViewModel() {

    private val _documents = MutableStateFlow<List<AdminDocument>>(emptyList())
    val documents: StateFlow<List<AdminDocument>> = _documents.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isLoadingMore = MutableStateFlow(false)
    val isLoadingMore: StateFlow<Boolean> = _isLoadingMore.asStateFlow()

    private val _hasMore = MutableStateFlow(true)
    val hasMore: StateFlow<Boolean> = _hasMore.asStateFlow()

    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    // Caché simple de historial de versiones por documentoId — se pide una sola vez la primera
    // vez que se expande "Ver historial" en la pantalla, no cada vez que se vuelve a expandir.
    private val _historyByDocument = MutableStateFlow<Map<String, List<DocumentVersionHistoryEntry>>>(emptyMap())
    val historyByDocument: StateFlow<Map<String, List<DocumentVersionHistoryEntry>>> = _historyByDocument.asStateFlow()

    // Documento elegido para "Subir nueva versión" — se guarda acá en vez de pasarlo como
    // argumento de navegación (mismo patrón que selectedPendingDocument en MaintainersViewModel).
    private val _selectedDocumentForNewVersion = MutableStateFlow<AdminDocument?>(null)
    val selectedDocumentForNewVersion: StateFlow<AdminDocument?> = _selectedDocumentForNewVersion.asStateFlow()

    fun selectDocumentForNewVersion(doc: AdminDocument?) {
        _selectedDocumentForNewVersion.value = doc
    }

    fun loadHistoryIfNeeded(documentoId: String) {
        if (_historyByDocument.value.containsKey(documentoId)) return
        viewModelScope.launch {
            try {
                val historial = repository.getDocumentVersionHistory(documentoId)
                _historyByDocument.value = _historyByDocument.value + (documentoId to historial)
            } catch (e: Exception) {
                _actionError.value = e.message ?: "Error al cargar el historial de versiones."
            }
        }
    }

    private var currentSkip = 0
    private val pageSize = 50

    init {
        // Mismo patrón reactivo que MaintainersViewModel: este ViewModel se instancia en
        // MainActivity antes del login, así que un solo intento en init() dejaría la lista
        // vacía para siempre. Se recarga cuando el login efectivamente ocurre.
        viewModelScope.launch {
            SessionManager.instance.currentUser.collect { user ->
                if (user != null) refresh()
            }
        }
        // Refresca cuando un documento se aprueba/rechaza desde Validaciones (u otra pantalla
        // cambia el estado de un documento) — sin esto "Gestión de documentos" seguía mostrando
        // la versión vieja como "VERSIÓN ACTIVA" hasta que el usuario forzara un refresh manual.
        viewModelScope.launch {
            SessionManager.instance.documentsVersion.collect {
                if (SessionManager.instance.currentUser.value != null) refresh()
            }
        }
    }

    fun dismissActionError() {
        _actionError.value = null
    }

    fun refresh() {
        currentSkip = 0
        _hasMore.value = true
        loadPage(replace = true)
    }

    fun loadMore() {
        if (_hasMore.value && !_isLoadingMore.value) loadPage(replace = false)
    }

    private fun loadPage(replace: Boolean) {
        viewModelScope.launch {
            if (replace) _isLoading.value = true else _isLoadingMore.value = true
            try {
                val page = repository.getAdminDocuments(currentSkip, pageSize)
                _documents.value = if (replace) page else _documents.value + page
                _hasMore.value = page.size == pageSize
                currentSkip += page.size
                _actionError.value = null
            } catch (e: Exception) {
                _actionError.value = e.message ?: "Error al cargar documentos."
            } finally {
                _isLoading.value = false
                _isLoadingMore.value = false
            }
        }
    }

    // El estado de las versiones (Aprobada→Archivada al deshabilitar, nueva versión Pendiente al
    // subir) cambia con estas 3 acciones — se invalida la caché de ese documento para que la
    // próxima vez que se expanda "Ver historial" traiga datos frescos en vez de los viejos.
    private fun invalidateHistory(documentoId: String) {
        _historyByDocument.value = _historyByDocument.value - documentoId
    }

    fun disableDocument(id: String) {
        viewModelScope.launch {
            try {
                repository.disableDocument(id)
                invalidateHistory(id)
                refresh()
                SessionManager.instance.notifyDocumentsChanged()
            } catch (e: Exception) {
                _actionError.value = e.message ?: "Error al deshabilitar el documento."
            }
        }
    }

    fun enableDocument(id: String) {
        viewModelScope.launch {
            try {
                repository.enableDocument(id)
                invalidateHistory(id)
                refresh()
                SessionManager.instance.notifyDocumentsChanged()
            } catch (e: Exception) {
                _actionError.value = e.message ?: "Error al habilitar el documento."
            }
        }
    }

    fun uploadNewVersion(doc: AdminDocument, fileUri: String, onComplete: () -> Unit, onError: (String) -> Unit = {}) {
        viewModelScope.launch {
            try {
                repository.uploadNewVersion(doc.id, doc.title, fileUri)
                invalidateHistory(doc.id)
                refresh()
                SessionManager.instance.notifyDocumentsChanged()
                onComplete()
            } catch (e: Exception) {
                onError(e.message ?: "Error al subir la nueva versión.")
            }
        }
    }
}

// 5c. ADMIN (EMPRESAS / FAENAS / USUARIOS) VIEW MODEL
class AdminViewModel(
    private val repository: AdminRepository = AdminRepositoryImpl()
) : ViewModel() {

    private val _empresas = MutableStateFlow<List<Empresa>>(emptyList())
    val empresas: StateFlow<List<Empresa>> = _empresas.asStateFlow()

    private val _faenas = MutableStateFlow<List<Faena>>(emptyList())
    val faenas: StateFlow<List<Faena>> = _faenas.asStateFlow()

    private val _usuarios = MutableStateFlow<List<AdminUser>>(emptyList())
    val usuarios: StateFlow<List<AdminUser>> = _usuarios.asStateFlow()

    private val _selectedEmpresaId = MutableStateFlow<String?>(null)
    val selectedEmpresaId: StateFlow<String?> = _selectedEmpresaId.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    // Mismo flag que MaintainersViewModel/MaintainersScreen: cualquier alta/edición/baja/
    // reactivación (Empresa/Faena/Usuario) bloquea con el mismo diálogo de carga hasta que
    // termina, en vez de refrescar la lista de golpe sin avisar que se estaba guardando.
    private val _isSubmittingAction = MutableStateFlow(false)
    val isSubmittingAction: StateFlow<Boolean> = _isSubmittingAction.asStateFlow()

    init {
        // Mismo patrón reactivo post-login que MaintainersViewModel/DocumentManagementViewModel.
        // SysAdmin ve todas las empresas y elige una; AdminEmpresa queda fijo en la suya sin
        // selector (mismo criterio que canManageCategories/canValidate en MaintainersScreen).
        viewModelScope.launch {
            SessionManager.instance.currentUser.collect { user ->
                if (user != null) {
                    if (user.hasRole("SysAdmin")) {
                        loadEmpresas()
                    } else if (user.empresaId.isNotBlank()) {
                        selectEmpresa(user.empresaId)
                    }
                }
            }
        }
    }

    fun dismissActionError() {
        _actionError.value = null
    }

    fun loadEmpresas() {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                _empresas.value = repository.getEmpresas()
                _actionError.value = null
            } catch (e: Exception) {
                _actionError.value = e.message ?: "Error al cargar empresas."
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun selectEmpresa(empresaId: String) {
        _selectedEmpresaId.value = empresaId
        loadFaenas(empresaId)
        loadUsuarios(empresaId)
    }

    private fun loadFaenas(empresaId: String) {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                _faenas.value = repository.getFaenas(empresaId)
                _actionError.value = null
            } catch (e: Exception) {
                _actionError.value = e.message ?: "Error al cargar faenas."
            } finally {
                _isLoading.value = false
            }
        }
    }

    private fun loadUsuarios(empresaId: String) {
        viewModelScope.launch {
            try {
                _usuarios.value = repository.getUsuarios(empresaId)
            } catch (e: Exception) {
                _actionError.value = e.message ?: "Error al cargar usuarios."
            }
        }
    }

    private fun refreshCurrentEmpresa() {
        _selectedEmpresaId.value?.let {
            loadFaenas(it)
            loadUsuarios(it)
        }
    }

    // --- Empresas ---

    fun createEmpresa(name: String, rut: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSubmittingAction.value = true
            try {
                repository.createEmpresa(name, rut)
                loadEmpresas()
                onSuccess()
            } catch (e: Exception) {
                _actionError.value = e.message ?: "Error al crear la empresa."
            } finally {
                _isSubmittingAction.value = false
            }
        }
    }

    fun updateEmpresa(id: String, name: String, rut: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSubmittingAction.value = true
            try {
                repository.updateEmpresa(id, name, rut)
                loadEmpresas()
                onSuccess()
            } catch (e: Exception) {
                _actionError.value = e.message ?: "Error al actualizar la empresa."
            } finally {
                _isSubmittingAction.value = false
            }
        }
    }

    fun deactivateEmpresa(id: String) {
        viewModelScope.launch {
            _isSubmittingAction.value = true
            try {
                repository.deactivateEmpresa(id)
                loadEmpresas()
            } catch (e: Exception) {
                _actionError.value = e.message ?: "Error al deshabilitar la empresa."
            } finally {
                _isSubmittingAction.value = false
            }
        }
    }

    fun activateEmpresa(id: String) {
        viewModelScope.launch {
            _isSubmittingAction.value = true
            try {
                repository.activateEmpresa(id)
                loadEmpresas()
            } catch (e: Exception) {
                _actionError.value = e.message ?: "Error al habilitar la empresa."
            } finally {
                _isSubmittingAction.value = false
            }
        }
    }

    // --- Faenas ---

    fun createFaena(name: String, location: String?, onSuccess: () -> Unit = {}) {
        val empresaId = _selectedEmpresaId.value ?: return
        viewModelScope.launch {
            _isSubmittingAction.value = true
            try {
                repository.createFaena(empresaId, name, location)
                loadFaenas(empresaId)
                onSuccess()
            } catch (e: Exception) {
                _actionError.value = e.message ?: "Error al crear la faena."
            } finally {
                _isSubmittingAction.value = false
            }
        }
    }

    fun updateFaena(id: String, name: String, location: String?, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSubmittingAction.value = true
            try {
                repository.updateFaena(id, name, location)
                refreshCurrentEmpresa()
                onSuccess()
            } catch (e: Exception) {
                _actionError.value = e.message ?: "Error al actualizar la faena."
            } finally {
                _isSubmittingAction.value = false
            }
        }
    }

    fun deactivateFaena(id: String) {
        viewModelScope.launch {
            _isSubmittingAction.value = true
            try {
                repository.deactivateFaena(id)
                refreshCurrentEmpresa()
            } catch (e: Exception) {
                _actionError.value = e.message ?: "Error al deshabilitar la faena."
            } finally {
                _isSubmittingAction.value = false
            }
        }
    }

    fun activateFaena(id: String) {
        viewModelScope.launch {
            _isSubmittingAction.value = true
            try {
                repository.activateFaena(id)
                refreshCurrentEmpresa()
            } catch (e: Exception) {
                _actionError.value = e.message ?: "Error al habilitar la faena."
            } finally {
                _isSubmittingAction.value = false
            }
        }
    }

    // --- Usuarios ---

    fun invitarUsuario(
        email: String,
        fullName: String,
        faenaId: String,
        roles: List<Int>,
        onComplete: () -> Unit,
        onError: (String) -> Unit = {}
    ) {
        require(roles.isNotEmpty()) { "roles no puede estar vacío" }
        viewModelScope.launch {
            _isSubmittingAction.value = true
            try {
                // El endpoint de invitación solo acepta un rol (crea el usuario + la primera
                // asignación de faena); los roles adicionales para esa misma faena se agregan
                // encadenando el mismo endpoint que ya usa "Editar Usuario" para eso.
                val userId = repository.invitarUsuario(email, fullName, faenaId, roles.first())
                for (role in roles.drop(1)) {
                    repository.assignFaenaToUsuario(userId, faenaId, role)
                }
                refreshCurrentEmpresa()
                onComplete()
            } catch (e: Exception) {
                onError(e.message ?: "Error al invitar al usuario.")
            } finally {
                _isSubmittingAction.value = false
            }
        }
    }

    fun deactivateUsuario(id: String) {
        viewModelScope.launch {
            _isSubmittingAction.value = true
            try {
                repository.deactivateUsuario(id)
                refreshCurrentEmpresa()
            } catch (e: Exception) {
                _actionError.value = e.message ?: "Error al deshabilitar el usuario."
            } finally {
                _isSubmittingAction.value = false
            }
        }
    }

    fun activateUsuario(id: String) {
        viewModelScope.launch {
            _isSubmittingAction.value = true
            try {
                repository.activateUsuario(id)
                refreshCurrentEmpresa()
            } catch (e: Exception) {
                _actionError.value = e.message ?: "Error al habilitar el usuario."
            } finally {
                _isSubmittingAction.value = false
            }
        }
    }

    fun assignFaenaToUsuario(usuarioId: String, faenaId: String, role: Int, onError: (String) -> Unit = {}) {
        viewModelScope.launch {
            _isSubmittingAction.value = true
            try {
                repository.assignFaenaToUsuario(usuarioId, faenaId, role)
                refreshCurrentEmpresa()
            } catch (e: Exception) {
                onError(e.message ?: "Error al asignar la faena.")
            } finally {
                _isSubmittingAction.value = false
            }
        }
    }

    fun removeFaenaFromUsuario(usuarioId: String, faenaId: String, role: Int) {
        viewModelScope.launch {
            _isSubmittingAction.value = true
            try {
                repository.removeFaenaFromUsuario(usuarioId, faenaId, role)
                refreshCurrentEmpresa()
            } catch (e: Exception) {
                _actionError.value = e.message ?: "Error al quitar la asignación."
            } finally {
                _isSubmittingAction.value = false
            }
        }
    }

    fun changeCompanyRole(usuarioId: String, role: Int, onError: (String) -> Unit = {}) {
        viewModelScope.launch {
            _isSubmittingAction.value = true
            try {
                repository.changeCompanyRole(usuarioId, role)
                refreshCurrentEmpresa()
            } catch (e: Exception) {
                onError(e.message ?: "Error al cambiar el rol.")
            } finally {
                _isSubmittingAction.value = false
            }
        }
    }
}

// 6. SETTINGS (CONFIGURACIÓN) VIEW MODEL
// 7. USER PROFILE VIEW MODEL — identidad (nombre/cargo, solo lectura en la UI actual) y tema.
// Antes también gestionaba edición de nombre/cargo y 3 preferencias de notificación (con su
// propio botón "Guardar Cambios"); se retiraron junto con ProfileScreen.kt (Glass) porque la
// pantalla "Perfil y configuración" (Señalética Industrial, calco del prototipo) no tiene
// edición de esos campos ni preferencias de notificación. Las columnas de UserProfileEntity
// para eso se mantienen intactas (se evita una migración de esquema de Room), solo se dejan de
// leer/escribir desde acá — quedan con su valor por defecto persistido, invisibles.
class UserProfileViewModel(
    private val profileRepository: UserProfileRepository = UserProfileRepositoryImpl()
) : ViewModel() {

    private val _email = MutableStateFlow("")
    val email: StateFlow<String> = _email.asStateFlow()

    private val _name = MutableStateFlow("")
    val name: StateFlow<String> = _name.asStateFlow()

    private val _role = MutableStateFlow("")
    val role: StateFlow<String> = _role.asStateFlow()

    private val _appTheme = MutableStateFlow("Mine-Dark")
    val appTheme: StateFlow<String> = _appTheme.asStateFlow()

    init {
        viewModelScope.launch {
            SessionManager.instance.currentUser.collect { user ->
                if (user != null) {
                    _email.value = user.email
                    loadProfile(user.email, user.name, user.role)
                }
            }
        }
    }

    private fun loadProfile(userEmail: String, defaultName: String, defaultRole: String) {
        viewModelScope.launch {
            profileRepository.getProfile(userEmail).firstOrNull()?.let { entity ->
                _name.value = entity.name
                _role.value = entity.role
                val mappedTheme = when (entity.appTheme) {
                    "Oscuro" -> "Mine-Dark"
                    "Claro" -> "Daylight"
                    else -> entity.appTheme
                }
                _appTheme.value = mappedTheme
                SessionManager.instance.appTheme.value = mappedTheme
            } ?: run {
                _name.value = defaultName
                _role.value = defaultRole
                saveCurrentProfileToDb(userEmail, defaultName, defaultRole)
            }
        }
    }

    private suspend fun saveCurrentProfileToDb(email: String, name: String, role: String) {
        val entity = UserProfileEntity(
            email = email,
            name = name,
            role = role,
            appTheme = _appTheme.value
        )
        profileRepository.saveProfile(entity)
    }

    fun setAppTheme(theme: String) {
        _appTheme.value = theme
        SessionManager.instance.appTheme.value = theme
        viewModelScope.launch {
            try {
                val emailVal = _email.value
                if (emailVal.isNotEmpty()) {
                    val currentEntity = profileRepository.getProfile(emailVal).firstOrNull()
                    if (currentEntity != null) {
                        profileRepository.saveProfile(currentEntity.copy(appTheme = theme))
                    } else {
                        val entity = UserProfileEntity(
                            email = emailVal,
                            name = _name.value.ifBlank { "Usuario" },
                            role = _role.value.ifBlank { "Consultor" },
                            appTheme = theme
                        )
                        profileRepository.saveProfile(entity)
                    }
                }
            } catch (e: Exception) {
                // Fail silently for background saves
            }
        }
    }
}

// 8. DATA VIEW MODEL FOR CHARTS AND USAGE STATS
class DataViewModel(
    private val docRepository: DocumentsRepository = DocumentsRepositoryImpl()
) : ViewModel() {
    
    private val _manualUsageStats = MutableStateFlow<List<ManualUsageStat>>(emptyList())
    val manualUsageStats: StateFlow<List<ManualUsageStat>> = _manualUsageStats.asStateFlow()
    
    private val _aiQueryStats = MutableStateFlow<List<AiQueryStat>>(emptyList())
    val aiQueryStats: StateFlow<List<AiQueryStat>> = _aiQueryStats.asStateFlow()

    // Reales desde QnaQueryLog (Fase 7) — antes no existía ningún registro de preguntas
    // del chat, así que estas 2 tarjetas del prototipo ("Manuales más consultados por la
    // IA" / "Consultas de técnicos en el período") no se podían mostrar sin fabricar datos.
    private val _topConsultedManuals = MutableStateFlow<List<ManualUsageStat>>(emptyList())
    val topConsultedManuals: StateFlow<List<ManualUsageStat>> = _topConsultedManuals.asStateFlow()

    private val _queryVolumeStats = MutableStateFlow(QueryVolumeStat(totalQueries = 0, resolutionRatePercent = 0))
    val queryVolumeStats: StateFlow<QueryVolumeStat> = _queryVolumeStats.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()
    
    private val _timeframe = MutableStateFlow("Semanal") // "Semanal", "Mensual", "Anual"
    val timeframe: StateFlow<String> = _timeframe.asStateFlow()

    init {
        loadStats()
    }

    fun setTimeframe(value: String) {
        _timeframe.value = value
        loadStats()
    }

    fun loadStats() {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                // Las 3 llamadas son independientes entre sí (categorías/documentos/logs de
                // IA no dependen unas de otras) — se disparan en paralelo en vez de esperarlas
                // una por una, para no sumar sus tiempos.
                val categoriesAsync = async { docRepository.getCategorias() }
                val documentsAsync = async { docRepository.getDocuments() }
                val qnaLogsAsync = async { docRepository.getQnaLogs() }

                // "Uso de Manuales" pasó a ser real: distribución de documentos activos por
                // categoría (Category.documentCount, ya viene del backend). No existe ningún
                // registro de "quién vio/consultó qué manual" — mostrar eso como si fuera real
                // requeriría construir tracking de accesos nuevo en el backend.
                val categories = categoriesAsync.await()
                val totalDocs = categories.sumOf { it.documentCount }
                _manualUsageStats.value = categories
                    .filter { it.documentCount > 0 }
                    .sortedByDescending { it.documentCount }
                    .take(5)
                    .map { cat ->
                        ManualUsageStat(
                            docTitle = cat.name,
                            docCode = "",
                            queryCount = cat.documentCount,
                            percentage = if (totalDocs > 0) cat.documentCount.toFloat() / totalDocs else 0f
                        )
                    }

                // "Frecuencia de Consultas de IA" pasó a ser real: documentos aprobados
                // agrupados por período, usando la fecha de aprobación real de cada uno
                // (mismo motivo — no hay ningún log de consultas de chat en el backend).
                val documents = documentsAsync.await()
                _aiQueryStats.value = when (_timeframe.value) {
                    "Semanal" -> bucketByWeekday(documents)
                    "Mensual" -> bucketByWeekOfMonth(documents)
                    else -> bucketByTwoMonthPeriod(documents)
                }

                // "Manuales más consultados"/"Consultas de técnicos": 403 para roles no
                // admin-ish (getQnaLogs ya devuelve vacío en ese caso, ver Repositories.kt).
                val qnaLogs = qnaLogsAsync.await()
                _topConsultedManuals.value = computeTopConsultedManuals(qnaLogs)
                _queryVolumeStats.value = computeQueryVolumeStat(qnaLogs, _timeframe.value)
            } catch (e: Exception) {
                _manualUsageStats.value = emptyList()
                _aiQueryStats.value = emptyList()
                _topConsultedManuals.value = emptyList()
                _queryVolumeStats.value = QueryVolumeStat(totalQueries = 0, resolutionRatePercent = 0)
            } finally {
                _isLoading.value = false
            }
        }
    }

    // Agrupa TODAS las citas de manuales del log (sin acotar por período, mismo criterio
    // que manualUsageStats-por-categoría) y toma el top 5 por cantidad de citas.
    private fun computeTopConsultedManuals(logs: List<QnaQueryLog>): List<ManualUsageStat> {
        val totalCitas = logs.sumOf { it.citedDocuments.size }
        if (totalCitas == 0) return emptyList()

        return logs
            .flatMap { it.citedDocuments }
            .groupingBy { it.documentTitle }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(5)
            .map { (titulo, count) ->
                ManualUsageStat(
                    docTitle = titulo,
                    docCode = "",
                    queryCount = count,
                    percentage = count.toFloat() / totalCitas
                )
            }
    }

    // Mismas ventanas de corte que bucketByWeekday/bucketByWeekOfMonth/bucketByTwoMonthPeriod
    // (últimos 7 días / mes actual / año actual), aplicadas a la fecha real de cada consulta.
    private fun computeQueryVolumeStat(logs: List<QnaQueryLog>, timeframe: String): QueryVolumeStat {
        val now = Calendar.getInstance()
        val logsEnPeriodo = logs.filter { log ->
            val date = parseQueryTimestamp(log.timestamp) ?: return@filter false
            val cal = Calendar.getInstance().apply { time = date }
            when (timeframe) {
                "Semanal" -> {
                    val cutoff = Calendar.getInstance().apply {
                        add(Calendar.DAY_OF_YEAR, -6)
                        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                    }.timeInMillis
                    date.time >= cutoff
                }
                "Mensual" -> cal.get(Calendar.MONTH) == now.get(Calendar.MONTH) &&
                    cal.get(Calendar.YEAR) == now.get(Calendar.YEAR)
                else -> cal.get(Calendar.YEAR) == now.get(Calendar.YEAR)
            }
        }

        val total = logsEnPeriodo.size
        val respondidas = logsEnPeriodo.count { it.wasAnswered }
        val resolutionRate = if (total > 0) (respondidas * 100) / total else 0
        return QueryVolumeStat(totalQueries = total, resolutionRatePercent = resolutionRate)
    }

    // .NET serializa FechaCreacion (UTC) como ISO-8601 con fracción de segundos + "Z"
    // (ej. "2026-07-29T03:02:45.1234567Z") — se recorta a segundos y se parsea como UTC.
    private fun parseQueryTimestamp(raw: String): Date? = try {
        val base = raw.substringBefore(".").removeSuffix("Z")
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault()).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.parse(base)
    } catch (e: Exception) {
        null
    }

    private fun parseUploadDate(dateStr: String): Date? = try {
        SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).parse(dateStr)
    } catch (e: Exception) {
        null
    }

    private fun bucketByWeekday(documents: List<Document>): List<AiQueryStat> {
        val labels = listOf("Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom")
        val counts = IntArray(7)
        val cutoff = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, -6)
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        documents.forEach { doc ->
            val date = parseUploadDate(doc.uploadDate) ?: return@forEach
            if (date.time >= cutoff) {
                val dow = Calendar.getInstance().apply { time = date }.get(Calendar.DAY_OF_WEEK)
                counts[(dow + 5) % 7]++ // DAY_OF_WEEK: domingo=1..sábado=7 -> índice Lun=0..Dom=6
            }
        }
        return labels.mapIndexed { i, label -> AiQueryStat(label, counts[i]) }
    }

    private fun bucketByWeekOfMonth(documents: List<Document>): List<AiQueryStat> {
        val counts = IntArray(4)
        val now = Calendar.getInstance()
        val currentMonth = now.get(Calendar.MONTH)
        val currentYear = now.get(Calendar.YEAR)

        documents.forEach { doc ->
            val date = parseUploadDate(doc.uploadDate) ?: return@forEach
            val cal = Calendar.getInstance().apply { time = date }
            if (cal.get(Calendar.MONTH) == currentMonth && cal.get(Calendar.YEAR) == currentYear) {
                val weekIndex = ((cal.get(Calendar.DAY_OF_MONTH) - 1) / 7).coerceAtMost(3)
                counts[weekIndex]++
            }
        }
        return (1..4).map { AiQueryStat("Sem $it", counts[it - 1]) }
    }

    private fun bucketByTwoMonthPeriod(documents: List<Document>): List<AiQueryStat> {
        val periodLabels = listOf("Ene-Feb", "Mar-Abr", "May-Jun", "Jul-Ago", "Sep-Oct", "Nov-Dic")
        val counts = IntArray(6)
        val currentYear = Calendar.getInstance().get(Calendar.YEAR)

        documents.forEach { doc ->
            val date = parseUploadDate(doc.uploadDate) ?: return@forEach
            val cal = Calendar.getInstance().apply { time = date }
            if (cal.get(Calendar.YEAR) == currentYear) {
                counts[cal.get(Calendar.MONTH) / 2]++
            }
        }
        return periodLabels.mapIndexed { i, label -> AiQueryStat(label, counts[i]) }
    }
}


