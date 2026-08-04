package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ChatSessionEntity
import com.example.models.Document
import com.example.models.User
import com.example.ui.theme.*
import com.example.viewmodels.ChatViewModel
import com.example.viewmodels.DashboardUiState
import com.example.viewmodels.DashboardViewModel
import com.example.viewmodels.LibraryViewModel
import com.example.viewmodels.PdfDownloadState
import com.example.viewmodels.SessionManager
import kotlinx.coroutines.launch

// Dashboard para Técnico/VisualizadorDocumento: la mayoría real de los usuarios del sistema,
// para quienes los KPIs administrativos (validaciones pendientes, conteo de equipos) no
// significan nada. Prioriza lo que un técnico de terreno necesita: estado de sincronización
// offline, acceso directo a la IA, últimos manuales abiertos, últimos chats y documentación
// reciente. Reconstruido con el sistema visual "Señalética Industrial" (Fase 1 del rediseño) —
// separado de DashboardScreen.kt a propósito (ver hallazgo de arquitectura del plan: el header
// y el fondo eran compartidos con el dashboard admin) para que ninguna edición de esta pantalla
// pueda tocar por accidente la rama admin, que sigue en el sistema Glass sin cambios.

// Tiempo relativo en español ("hace un momento", "hace 5 min", "hace 2 h", "hace 3 días").
// Para la card de estado del Dashboard: un técnico offline-first necesita saber qué tan
// fresca está su biblioteca, no una fecha absoluta que tendría que interpretar.
private fun relativeTimeEs(thenMillis: Long, nowMillis: Long): String {
    val diff = (nowMillis - thenMillis).coerceAtLeast(0)
    val minutes = diff / 60_000
    val hours = diff / 3_600_000
    val days = diff / 86_400_000
    return when {
        minutes < 1 -> "hace un momento"
        minutes < 60 -> "hace $minutes min"
        hours < 24 -> if (hours == 1L) "hace 1 h" else "hace $hours h"
        days < 30 -> if (days == 1L) "hace 1 día" else "hace $days días"
        else -> "hace más de un mes"
    }
}

@Composable
fun OperationalDashboardScreen(
    viewModel: DashboardViewModel,
    currentUser: User?,
    libraryViewModel: LibraryViewModel,
    chatViewModel: ChatViewModel,
    drawerState: DrawerState,
    onNavigateToChat: () -> Unit,
    onNavigateToLibrary: () -> Unit,
    onNavigateToProfile: () -> Unit,
    onAskAboutDoc: (Document) -> Unit,
    onResumeChatSession: (String) -> Unit,
    onOpenHistory: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val coroutineScope = rememberCoroutineScope()
    val c = signageTokens()

    SignageBackground {
        // Solo el inset superior (barra de estado) — el inferior ya lo reserva el Scaffold
        // global de MainActivity.kt (SignageBottomNav mide su propio alto real + gesture-nav);
        // usar systemBarsPadding() acá duplicaba ese espacio y dejaba un hueco extra abajo.
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            SignageHeaderDock(
                onMenuClick = { coroutineScope.launch { drawerState.open() } },
                onProfileClick = onNavigateToProfile
            )

            when (val state = uiState) {
                is DashboardUiState.Loading -> {
                    // Limitación aceptada de esta fase: el skeleton de carga se queda con
                    // estilo Glass — se migra cuando se aborde el resto de la app.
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
                is DashboardUiState.Error -> {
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
                is DashboardUiState.Success -> {
                    OperationalDashboardContent(
                        state = state,
                        currentUser = currentUser,
                        libraryViewModel = libraryViewModel,
                        chatViewModel = chatViewModel,
                        onChatClick = onNavigateToChat,
                        onLibraryClick = onNavigateToLibrary,
                        onAskAboutDoc = onAskAboutDoc,
                        onResumeChatSession = onResumeChatSession,
                        onOpenHistory = onOpenHistory
                    )
                }
            }
        }
    }
}

@Composable
fun OperationalDashboardContent(
    state: DashboardUiState.Success,
    currentUser: User?,
    libraryViewModel: LibraryViewModel,
    chatViewModel: ChatViewModel,
    onChatClick: () -> Unit,
    onLibraryClick: () -> Unit,
    onAskAboutDoc: (Document) -> Unit,
    onResumeChatSession: (String) -> Unit,
    onOpenHistory: () -> Unit
) {
    val recentlyViewedDocs by libraryViewModel.recentlyViewedDocuments.collectAsState()
    val recentChatSessions by chatViewModel.sessionsList.collectAsState()
    val isOnline by SessionManager.instance.isOnline.collectAsState()
    val isWifi by SessionManager.instance.isWifi.collectAsState()
    val pendingCount by SessionManager.instance.pendingChangesCount.collectAsState()
    // SessionManager.instance.isSyncing es una cola cosmética no relacionada a manuales
    // (cambios administrativos pendientes de Mantenedores) — la sincronización real de
    // documentos vive en LibraryViewModel.isSyncing, que es la que hay que reflejar acá.
    val isSyncing by libraryViewModel.isSyncing.collectAsState()
    val lastSyncAt by libraryViewModel.lastSyncAt.collectAsState()

    val c = signageTokens()

    // Re-evalúa el texto "hace X" cada 60s sin depender de otra recomposición. Es un reloj
    // ligero: solo cambia el instante de referencia, el cálculo del texto vive más abajo.
    var relativeNow by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(60_000)
            relativeNow = System.currentTimeMillis()
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = "Hola, ${firstNameOf(currentUser)}",
                color = c.ink,
                fontFamily = ArchivoFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 28.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            SignageLabel(text = "Asistente técnico de terreno")
            Spacer(modifier = Modifier.height(20.dp))
        }

        // Estado de sincronización — lo más relevante para un técnico offline-first
        item {
            val statusAccent = if (isSyncing) c.ai else if (isOnline) c.ok else c.warn
            SignageCard(modifier = Modifier.fillMaxWidth(), accentColor = statusAccent) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = when {
                            isSyncing -> Icons.Default.Sync
                            !isOnline -> Icons.Default.WifiOff
                            isWifi -> Icons.Default.Wifi
                            else -> Icons.Default.SignalCellular4Bar
                        },
                        contentDescription = null,
                        tint = statusAccent,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = when {
                                isSyncing -> "Sincronizando manuales..."
                                !isOnline -> "Sin conexión — trabajando offline"
                                else -> "Conectado — biblioteca al día"
                            },
                            color = c.ink,
                            fontFamily = PlexSansFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp
                        )
                        // Segunda línea informativa: prioriza los cambios administrativos
                        // pendientes; si no hay, muestra cuándo se sincronizó la biblioteca por
                        // última vez (confianza offline-first: "no estoy con datos viejos").
                        val secondaryText = when {
                            pendingCount > 0 -> "$pendingCount cambio(s) pendiente(s) de sincronizar"
                            isSyncing -> null
                            lastSyncAt != null -> "Actualizado ${relativeTimeEs(lastSyncAt!!, relativeNow)}"
                            !isOnline -> "Los manuales descargados están disponibles"
                            else -> null
                        }
                        if (secondaryText != null) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = secondaryText,
                                color = c.ink2,
                                fontFamily = PlexSansFontFamily,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }

        // Chat con la IA — acceso destacado, a todo el ancho, con borde de 2px y franja
        // diagonal de acento como en el prototipo (motivo de señalética de seguridad).
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .clip(RoundedCornerShape(3.dp))
                    .background(c.panel)
                    .border(2.dp, c.ink, RoundedCornerShape(3.dp))
                    .clickable(onClick = onChatClick)
            ) {
                SignageHazardStripe(
                    color = c.signal,
                    modifier = Modifier.width(8.dp).fillMaxHeight()
                )
                Column(modifier = Modifier.padding(16.dp)) {
                    SignageLabel(text = "Asistente RAG · Solo manuales aprobados", color = c.ink3)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Pregúntale a la IA",
                        color = c.ink,
                        fontFamily = ArchivoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp,
                        lineHeight = 27.sp
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(c.signal),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Send, contentDescription = null, tint = c.signalInk, modifier = Modifier.size(16.dp))
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Responde citando el fragmento exacto del manual.",
                            color = c.ink2,
                            fontFamily = PlexSansFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(28.dp))
        }

        // Últimos manuales abiertos
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SignageLabel(text = "Últimos manuales abiertos", fontSize = 13.sp)
                Text(
                    text = "VER TODO",
                    color = c.signal,
                    fontFamily = PlexMonoFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(2.dp))
                        .clickable(onClick = onLibraryClick)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
        if (recentlyViewedDocs.isEmpty()) {
            item {
                SignageEmptyHint(message = "Los manuales que abras van a aparecer acá.")
                Spacer(modifier = Modifier.height(24.dp))
            }
        } else {
            item {
                SignageGroupedCard(itemCount = recentlyViewedDocs.size) { index ->
                    val recentDoc = recentlyViewedDocs[index]
                    SignageManualRow(
                        doc = recentDoc.document,
                        viewedAt = recentDoc.viewedAt,
                        now = relativeNow,
                        onClick = { libraryViewModel.openPdfPreview(recentDoc.document) }
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
            }
        }

        // Conversaciones recientes — retomar una conversación sin pasar por Chat IA > Historial.
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SignageLabel(text = "Conversaciones recientes", fontSize = 13.sp)
                Text(
                    text = "HISTORIAL",
                    color = c.signal,
                    fontFamily = PlexMonoFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(2.dp))
                        .clickable(onClick = onOpenHistory)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
        if (recentChatSessions.isEmpty()) {
            item {
                SignageEmptyHint(message = "Todavía no hiciste consultas. Toca \"Pregúntale a la IA\" para empezar.")
                Spacer(modifier = Modifier.height(24.dp))
            }
        } else {
            item {
                val sessions = recentChatSessions.take(3)
                SignageGroupedCard(itemCount = sessions.size) { index ->
                    val session = sessions[index]
                    SignageChatRow(session = session, onClick = { onResumeChatSession(session.id) })
                }
                Spacer(modifier = Modifier.height(14.dp))
            }
        }

        // Documentación reciente (aprobada) — misma lista compacta (SignageGroupedCard) que los
        // dos bloques de arriba, en vez de una card independiente con margen por cada fila.
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SignageLabel(text = "Documentación reciente", fontSize = 13.sp)
                Text(
                    text = "BIBLIOTECA",
                    color = c.signal,
                    fontFamily = PlexMonoFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(2.dp))
                        .clickable(onClick = onLibraryClick)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
        if (state.recentDocuments.isEmpty()) {
            item {
                SignageEmptyHint(message = "Aún no hay documentos aprobados en tu faena.")
                Spacer(modifier = Modifier.height(24.dp))
            }
        } else {
            item {
                SignageGroupedCard(itemCount = state.recentDocuments.size) { index ->
                    val doc = state.recentDocuments[index]
                    SignageDocRowCompact(doc = doc, onChatClick = { onAskAboutDoc(doc) })
                }
            }
        }
    }

    // Visualizador de PDF para el acceso directo desde "Últimos manuales abiertos" — mismo
    // patrón que Biblioteca (LibraryScreen.kt).
    when (val pdfState = libraryViewModel.pdfDownloadState.collectAsState().value) {
        is PdfDownloadState.Idle -> {}
        is PdfDownloadState.Downloading -> {
            SignageLoadingDialog(
                title = "Abriendo PDF",
                subtitle = "Descargando o abriendo el documento..."
            )
        }
        is PdfDownloadState.Ready -> {
            PdfViewerDialog(
                doc = pdfState.doc,
                contentText = "",
                pdfFile = pdfState.file,
                onDismiss = { libraryViewModel.closePdfPreview() }
            )
        }
        is PdfDownloadState.Error -> {
            SignageAlertDialog(
                title = "Error",
                message = pdfState.message,
                onDismissRequest = { libraryViewModel.closePdfPreview() },
                accentColor = c.bad
            )
        }
    }
}

/** Estado vacío guiado — reemplazo de DashboardEmptyHint, sin ícono decorativo (el
 * prototipo resuelve los vacíos solo con tipografía, sin iconografía adicional). */
@Composable
private fun SignageEmptyHint(message: String, modifier: Modifier = Modifier) {
    SignageCard(modifier = modifier.fillMaxWidth()) {
        Text(
            text = message,
            color = signageTokens().ink2,
            fontFamily = PlexSansFontFamily,
            fontSize = 13.sp,
            lineHeight = 18.sp
        )
    }
}

/**
 * Miniatura de página tipo "hoja de papel" (calco del prototipo): un rectángulo con 3 líneas
 * horizontales alineadas abajo, simulando texto; la última línea es más corta y de color de
 * acento, como un subrayado destacado. Reemplaza el ícono genérico de Material Design.
 */
@Composable
private fun SignageManualThumb(accentColor: Color) {
    val c = signageTokens()
    Column(
        modifier = Modifier
            .width(48.dp)
            .height(64.dp)
            .background(c.paper)
            .border(1.dp, c.line2),
        verticalArrangement = Arrangement.Bottom
    ) {
        Column(
            modifier = Modifier.padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(modifier = Modifier.fillMaxWidth().height(2.5.dp).background(c.ink3.copy(alpha = 0.5f)))
            Box(modifier = Modifier.fillMaxWidth().height(2.5.dp).background(c.ink3.copy(alpha = 0.5f)))
            Box(modifier = Modifier.fillMaxWidth(0.6f).height(2.5.dp).background(accentColor))
        }
    }
}

/** Fila de "último manual abierto": código + hace X + título + equipo. */
@Composable
private fun SignageManualRow(doc: Document, viewedAt: Long, now: Long, onClick: () -> Unit) {
    val c = signageTokens()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SignageManualThumb(accentColor = c.signal)
        Spacer(modifier = Modifier.width(13.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (doc.code.isNotBlank()) {
                    SignageLabel(text = doc.code, color = c.signal)
                    Spacer(modifier = Modifier.width(7.dp))
                }
                Text(
                    text = relativeTimeEs(viewedAt, now).uppercase(),
                    color = c.ink3,
                    fontFamily = PlexMonoFontFamily,
                    fontSize = 10.sp
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = doc.title,
                color = c.ink,
                fontFamily = PlexSansFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = doc.equipment,
                color = c.ink2,
                fontFamily = PlexSansFontFamily,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Fila de conversación reciente con acento lateral azul acero (voz de la IA). */
@Composable
private fun SignageChatRow(session: ChatSessionEntity, onClick: () -> Unit) {
    val c = signageTokens()
    val dateStr = remember(session.timestamp) {
        java.text.SimpleDateFormat("dd/MM/yyyy HH:mm", java.util.Locale.getDefault())
            .format(java.util.Date(session.timestamp))
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clickable(onClick = onClick)
    ) {
        Box(modifier = Modifier.width(3.dp).fillMaxHeight().background(c.ai))
        Column(modifier = Modifier.padding(13.dp)) {
            Text(
                text = session.title,
                color = c.ink,
                fontFamily = PlexSansFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                lineHeight = 18.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = dateStr, color = c.ink3, fontFamily = PlexMonoFontFamily, fontSize = 10.sp)
        }
    }
}
