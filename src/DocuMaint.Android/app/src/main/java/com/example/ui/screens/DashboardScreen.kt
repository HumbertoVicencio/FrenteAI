package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.models.Document
import com.example.models.User
import com.example.ui.theme.*
import com.example.viewmodels.ChatViewModel
import com.example.viewmodels.DashboardUiState
import com.example.viewmodels.DashboardViewModel
import com.example.viewmodels.DataViewModel
import com.example.viewmodels.LibraryViewModel
import com.example.viewmodels.SessionManager

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    dataViewModel: DataViewModel,
    libraryViewModel: LibraryViewModel,
    chatViewModel: ChatViewModel,
    drawerState: DrawerState,
    onNavigateToChat: () -> Unit,
    onNavigateToLibrary: () -> Unit,
    onNavigateToProfile: () -> Unit,
    onNavigateToValidations: () -> Unit,
    onAskAboutDoc: (Document) -> Unit,
    onResumeChatSession: (String) -> Unit,
    onOpenHistory: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val coroutineScope = rememberCoroutineScope()
    val currentUser by SessionManager.instance.currentUser.collectAsState()
    // Técnico/VisualizadorDocumento (la mayoría de los usuarios reales) ven un dashboard
    // operativo de terreno; cualquier rol administrativo/de validación ve el de KPIs. Un
    // usuario con ambos (ej. AdminDocumentos + Tecnico en otra faena) ve el administrativo.
    val isAdminIsh = currentUser?.let {
        it.hasRole("AdminDocumentos") || it.hasRole("ValidadorDocumentos") ||
            it.hasRole("AdminEmpresa") || it.hasRole("SysAdmin")
    } == true

    // El dashboard técnico vive en OperationalDashboardScreen.kt, el administrativo en
    // AdminDashboardScreen.kt — ambos en "Señalética Industrial" desde la Fase 7. Antes
    // compartían el mismo fondo/header renderizado acá, lo que hacía imposible reskinar
    // uno sin arriesgar el otro (ver hallazgo de arquitectura del plan de la Fase 1).
    if (!isAdminIsh) {
        OperationalDashboardScreen(
            viewModel = viewModel,
            currentUser = currentUser,
            libraryViewModel = libraryViewModel,
            chatViewModel = chatViewModel,
            drawerState = drawerState,
            onNavigateToChat = onNavigateToChat,
            onNavigateToLibrary = onNavigateToLibrary,
            onNavigateToProfile = onNavigateToProfile,
            onAskAboutDoc = onAskAboutDoc,
            onResumeChatSession = onResumeChatSession,
            onOpenHistory = onOpenHistory
        )
        return
    }

    val c = signageTokens()

    when (val state = uiState) {
        is DashboardUiState.Loading -> {
            // Limitación aceptada de esta fase: el skeleton de carga se queda con estilo
            // Glass, mismo criterio ya aceptado en OperationalDashboardScreen.kt.
            Column(modifier = Modifier.fillMaxSize().background(c.bg).statusBarsPadding()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        GlassMetricCardSkeleton(modifier = Modifier.weight(1f))
                        GlassMetricCardSkeleton(modifier = Modifier.weight(1f))
                    }
                    GlassListSkeleton(itemCount = 3, actionButtonCount = 0, trailingBadge = false)
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
        is DashboardUiState.Error -> {
            Column(modifier = Modifier.fillMaxSize().background(c.bg).statusBarsPadding()) {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.ErrorOutline, contentDescription = "Error", tint = c.bad, modifier = Modifier.size(48.dp))
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(text = state.message, color = c.ink, fontFamily = PlexSansFontFamily, textAlign = TextAlign.Center)
                        Spacer(modifier = Modifier.height(16.dp))
                        SignageButton(text = "Reintentar", onClick = { viewModel.loadDashboardData() })
                    }
                }
            }
        }
        is DashboardUiState.Success -> {
            // Solo la rama admin llega hasta acá: la técnica retorna antes (early return
            // arriba) vía OperationalDashboardScreen.kt.
            AdminDashboardScreen(
                state = state,
                dataViewModel = dataViewModel,
                drawerState = drawerState,
                onLibraryClick = onNavigateToLibrary,
                onValidationsClick = onNavigateToValidations,
                onAskAboutDoc = onAskAboutDoc,
                onProfileClick = onNavigateToProfile
            )
        }
    }
}


// internal (no private): OperationalDashboardScreen.kt también la usa. En Kotlin
// `private` en una declaración de nivel superior es de ámbito de ARCHIVO, no de
// paquete — por eso no basta con que ambos archivos compartan package.
internal fun firstNameOf(user: User?): String {
    val name = user?.name?.trim().orEmpty()
    return name.substringBefore(" ")
}

