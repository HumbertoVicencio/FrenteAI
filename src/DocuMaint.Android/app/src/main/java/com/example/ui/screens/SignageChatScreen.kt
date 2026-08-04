package com.example.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.models.Component
import com.example.models.Document
import com.example.models.Equipment
import com.example.models.Message
import com.example.ui.theme.*
import com.example.viewmodels.ChatViewModel
import com.example.viewmodels.PdfDownloadState
import com.example.viewmodels.SessionManager

// Migración a "Señalética Industrial" (Fase 2) de la pantalla de Chat con el asistente RAG.
// ChatViewModel no cambia — es un rediseño puramente visual. El renderer de markdown liviano
// (RichTextRenderer) sigue viviendo en ChatRichText.kt porque PdfViewerDialog.kt (aún en Glass)
// también lo usa — no se toca ese archivo más allá de la extracción original.

@Composable
fun SignageChatScreen(
    viewModel: ChatViewModel,
    onBackClick: () -> Unit,
    onOpenHistory: () -> Unit
) {
    val messages by viewModel.messages.collectAsState()
    val inputText by viewModel.inputText.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val error by viewModel.error.collectAsState()
    val selectedEquipment by viewModel.selectedEquipment.collectAsState()
    val selectedComponent by viewModel.selectedComponent.collectAsState()
    val equipmentsList by viewModel.equipmentsList.collectAsState()
    val componentsList by viewModel.componentsList.collectAsState()
    val documentCount by viewModel.documentCount.collectAsState()
    val pdfDownloadState by viewModel.pdfDownloadState.collectAsState()
    val currentUser by SessionManager.instance.currentUser.collectAsState()

    val listState = rememberLazyListState()
    val c = signageTokens()
    val isDark = MaterialTheme.colorScheme.surface == DarkSurface

    LaunchedEffect(messages.size, isLoading) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    // PDF viewer / estados de descarga — mismo flujo que antes, ahora con SignageAlertDialog.
    when (val state = pdfDownloadState) {
        is PdfDownloadState.Ready -> {
            PdfViewerDialog(
                doc = state.doc,
                contentText = state.doc.fragmentText?.ifBlank { state.doc.title } ?: state.doc.title,
                pdfFile = state.file,
                onDismiss = { viewModel.resetPdfDownloadState() }
            )
        }
        is PdfDownloadState.Downloading -> {
            SignageLoadingDialog(
                title = "Descargando manual",
                subtitle = state.documentTitle,
                onCancel = { viewModel.cancelPdfDownload() }
            )
        }
        is PdfDownloadState.Error -> {
            LaunchedEffect(state) {
                kotlinx.coroutines.delay(3000)
                viewModel.resetPdfDownloadState()
            }
            SignageAlertDialog(
                title = "Error al abrir manual",
                message = state.message,
                onDismissRequest = { viewModel.resetPdfDownloadState() },
                accentColor = c.bad,
                dismissText = "Cerrar"
            )
        }
        else -> { /* Idle: sin diálogo */ }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        SignageBackground {
            // Solo el inset superior — el inferior ya lo reserva el Scaffold global de
            // MainActivity.kt (SignageBottomNav mide su propio alto real + gesture-nav);
            // systemBarsPadding() acá duplicaba ese espacio bajo la barra de input.
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                SignageChatTopBar(
                    faenaName = currentUser?.sites?.firstOrNull()?.nombre,
                    documentCount = documentCount,
                    onBackClick = onBackClick,
                    onHistoryClick = onOpenHistory
                )
                SignageChatFilterRow(
                    selectedEquipment = selectedEquipment,
                    selectedComponent = selectedComponent,
                    equipmentsList = equipmentsList,
                    componentsList = componentsList,
                    onSelectEquipment = { viewModel.selectEquipment(it) },
                    onSelectComponent = { viewModel.selectComponent(it) },
                    onClearFilters = {
                        viewModel.selectEquipment(null)
                        viewModel.selectComponent(null)
                    }
                )

                if (error != null) {
                    SignageCard(
                        accentColor = c.bad,
                        contentPadding = 12.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.ErrorOutline, contentDescription = "Error", tint = c.bad, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = error ?: "",
                                color = c.ink,
                                fontFamily = PlexSansFontFamily,
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { viewModel.clearError() }, modifier = Modifier.size(24.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = c.ink3, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    contentPadding = PaddingValues(top = 12.dp, bottom = 16.dp)
                ) {
                    items(messages, key = { it.id }) { message ->
                        if (message.sender == "user") {
                            SignageUserMessage(message = message)
                        } else {
                            SignageAiMessage(
                                message = message,
                                isDark = isDark,
                                onOpenPdf = { doc -> viewModel.downloadPdfForDocument(doc) }
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                    if (isLoading) {
                        item { SignageThinkingIndicator() }
                    }
                }

                SignageChatInputBar(
                    inputText = inputText,
                    onTextChange = { viewModel.onInputTextChanged(it) },
                    onSend = { viewModel.sendMessage() },
                    enabled = inputText.trim().isNotEmpty() && !isLoading
                )
            }
        }
    }
}

/** Calco del prototipo: flecha "atrás" (no abre el drawer izquierdo), título + subtítulo
 * con la faena real y el conteo real de manuales aprobados, y un solo ícono a la derecha
 * que abre el panel de historial — sin toggle de tema (ya vive en Mi Perfil) ni botón de
 * "reiniciar chat" ("Nueva consulta" en el panel de historial cubre ese caso de uso). */
@Composable
private fun SignageChatTopBar(
    faenaName: String?,
    documentCount: Int,
    onBackClick: () -> Unit,
    onHistoryClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = signageTokens()
    val subtitle = if (faenaName != null) {
        "$faenaName · $documentCount manuales indexados"
    } else {
        "$documentCount manuales indexados"
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(c.panel)
            .drawBehind {
                drawLine(color = c.line, start = Offset(0f, size.height), end = Offset(size.width, size.height), strokeWidth = 1.dp.toPx())
            }
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBackClick) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = c.ink)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Chat IA",
                color = c.ink,
                fontFamily = ArchivoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
            SignageLabel(text = subtitle, fontSize = 9.sp)
        }
        IconButton(onClick = onHistoryClick) {
            Icon(Icons.Default.Menu, contentDescription = "Historial", tint = c.ink)
        }
    }
}

private fun Modifier.dashedBorder(width: Dp, color: Color, cornerRadius: Dp): Modifier = this.drawBehind {
    drawRoundRect(
        color = color,
        style = Stroke(
            width = width.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
        ),
        cornerRadius = CornerRadius(cornerRadius.toPx())
    )
}

@Composable
private fun SignageChatFilterRow(
    selectedEquipment: Equipment?,
    selectedComponent: Component?,
    equipmentsList: List<Equipment>,
    componentsList: List<Component>,
    onSelectEquipment: (Equipment?) -> Unit,
    onSelectComponent: (Component?) -> Unit,
    onClearFilters: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = signageTokens()
    var showEqMenu by remember { mutableStateOf(false) }
    var showCompMenu by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(c.panel)
            .drawBehind {
                drawLine(color = c.line, start = Offset(0f, size.height), end = Offset(size.width, size.height), strokeWidth = 1.dp.toPx())
            }
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SignageFilterChip(
            label = "Equipo:",
            value = selectedEquipment?.name,
            placeholder = "Equipo",
            onClick = { showEqMenu = true }
        ) {
            DropdownMenu(
                expanded = showEqMenu,
                onDismissRequest = { showEqMenu = false },
                modifier = Modifier.background(c.panel)
            ) {
                DropdownMenuItem(
                    text = { Text("Sin filtro (todos)", color = c.ink, fontFamily = PlexSansFontFamily) },
                    onClick = { onSelectEquipment(null); showEqMenu = false }
                )
                equipmentsList.forEach { eq ->
                    DropdownMenuItem(
                        text = { Text(eq.name, color = c.ink, fontFamily = PlexSansFontFamily) },
                        onClick = { onSelectEquipment(eq); showEqMenu = false }
                    )
                }
            }
        }
        SignageFilterChip(
            label = "Comp.:",
            value = selectedComponent?.name,
            placeholder = "Componente",
            onClick = { showCompMenu = true }
        ) {
            DropdownMenu(
                expanded = showCompMenu,
                onDismissRequest = { showCompMenu = false },
                modifier = Modifier.background(c.panel)
            ) {
                DropdownMenuItem(
                    text = { Text("Sin filtro (todos)", color = c.ink, fontFamily = PlexSansFontFamily) },
                    onClick = { onSelectComponent(null); showCompMenu = false }
                )
                componentsList.forEach { comp ->
                    DropdownMenuItem(
                        text = { Text(comp.name, color = c.ink, fontFamily = PlexSansFontFamily) },
                        onClick = { onSelectComponent(comp); showCompMenu = false }
                    )
                }
            }
        }
        if (selectedEquipment != null || selectedComponent != null) {
            Row(
                modifier = Modifier
                    .heightIn(min = 40.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .dashedBorder(1.dp, c.line2, 2.dp)
                    .clickable(onClick = onClearFilters)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SignageLabel(text = "Limpiar", fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun SignageUserMessage(message: Message, modifier: Modifier = Modifier) {
    val c = signageTokens()
    Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
        Row(
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .height(IntrinsicSize.Min)
                .clip(RoundedCornerShape(2.dp))
                .background(c.panel2)
        ) {
            Text(
                text = message.content,
                color = c.ink,
                fontFamily = PlexSansFontFamily,
                fontSize = 15.sp,
                lineHeight = 21.sp,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 13.dp, top = 13.dp, end = 11.dp, bottom = 13.dp)
            )
            Box(modifier = Modifier.width(3.dp).fillMaxHeight().background(c.signal))
        }
        Spacer(modifier = Modifier.height(4.dp))
        SignageLabel(text = message.timestamp, fontSize = 9.sp)
    }
}

@Composable
private fun SignageAiMessage(
    message: Message,
    isDark: Boolean,
    onOpenPdf: (Document) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = signageTokens()
    // Estado de expandido por posición dentro de matchedDocuments, scopeado al mensaje —
    // Document no trae un id estable por cita (el mismo manual puede citarse dos veces con
    // fragmentos distintos), pero la lista es inmutable una vez cargada para un message.id fijo.
    val expandedCitations = remember(message.id) { mutableStateMapOf<Int, Boolean>() }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painter = painterResource(R.drawable.ic_logo_frenteai_signage),
                contentDescription = null,
                tint = c.ai,
                modifier = Modifier.width(11.dp).height(14.dp)
            )
            Spacer(modifier = Modifier.width(7.dp))
            SignageLabel(text = "Pulso", color = c.ai, fontSize = 9.sp)
        }
        Spacer(modifier = Modifier.height(9.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(2.dp))
                .background(c.panel)
                .border(1.dp, c.line2, RoundedCornerShape(2.dp))
                .padding(start = 15.dp, top = 15.dp, end = 15.dp, bottom = 13.dp)
        ) {
            RichTextRenderer(text = message.content, isUser = false, isDark = isDark)

            if (message.matchedDocuments.isNotEmpty()) {
                Spacer(modifier = Modifier.height(13.dp))
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.line))
                Spacer(modifier = Modifier.height(12.dp))
                SignageLabel(
                    text = if (message.matchedDocuments.size == 1) "Manual citado" else "${message.matchedDocuments.size} manuales citados",
                    fontSize = 9.sp
                )
                Spacer(modifier = Modifier.height(9.dp))
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    message.matchedDocuments.forEachIndexed { index, doc ->
                        val expanded = expandedCitations[index] == true
                        SignageCitationCard(
                            doc = doc,
                            expanded = expanded,
                            onToggleExpand = { expandedCitations[index] = !expanded },
                            onOpenPdf = { onOpenPdf(doc) }
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        SignageLabel(text = message.timestamp, fontSize = 9.sp)
    }
}

@Composable
private fun SignageCitationThumb() {
    val c = signageTokens()
    Column(
        modifier = Modifier
            .width(44.dp)
            .height(58.dp)
            .background(c.paper)
            .border(1.dp, c.line2)
            .padding(5.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth(0.7f).height(2.5.dp).background(c.signal))
        Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(c.paperInk.copy(alpha = 0.35f)))
        Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(c.paperInk.copy(alpha = 0.35f)))
        Box(modifier = Modifier.fillMaxWidth(0.8f).height(2.dp).background(c.paperInk.copy(alpha = 0.35f)))
        Box(modifier = Modifier.fillMaxWidth().weight(1f).background(c.paperInk.copy(alpha = 0.12f)))
    }
}

/** Card de cita RAG: miniatura + código + título + equipo, con acciones para abrir el
 * PDF o expandir el fragmento citado (usa doc.fragmentText — sin salto de página, la
 * firma actual de PdfViewerDialog no lo permite). */
@Composable
private fun SignageCitationCard(
    doc: Document,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onOpenPdf: () -> Unit
) {
    val c = signageTokens()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(2.dp))
            .background(c.bg)
            .border(1.dp, c.line2, RoundedCornerShape(2.dp))
    ) {
        Row(modifier = Modifier.padding(11.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SignageCitationThumb()
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                // doc.code acá es el GUID del documento (lo necesita downloadPdfForDocument para
                // pedir /api/documentos/{id}/pdf, ver ChatRepositoryImpl.sendQuery) — no es un
                // dato para mostrar al usuario, así que el título lleva el rol destacado en su lugar.
                Text(
                    text = doc.title,
                    color = c.ink,
                    fontFamily = PlexSansFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    lineHeight = 17.sp
                )
                val refLine = if (doc.component.isNotBlank()) "${doc.equipment} · ${doc.component}" else doc.equipment
                Text(
                    text = refLine,
                    color = c.ink3,
                    fontFamily = PlexMonoFontFamily,
                    fontSize = 11.sp
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .drawBehind {
                    drawLine(color = c.line, start = Offset(0f, 0f), end = Offset(size.width, 0f), strokeWidth = 1.dp.toPx())
                }
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .heightIn(min = 48.dp)
                    .clickable(onClick = onOpenPdf),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "VER EN EL PDF",
                    color = c.signal,
                    fontFamily = PlexMonoFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    letterSpacing = 0.5.sp,
                    textAlign = TextAlign.Center
                )
            }
            Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(c.line))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .heightIn(min = 48.dp)
                    .clickable(onClick = onToggleExpand),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (expanded) "OCULTAR FRAGMENTO" else "VER FRAGMENTO",
                    color = c.ink2,
                    fontFamily = PlexMonoFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    letterSpacing = 0.5.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
        if (expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        drawLine(color = c.line, start = Offset(0f, 0f), end = Offset(size.width, 0f), strokeWidth = 1.dp.toPx())
                    }
                    .background(c.panel2)
                    .padding(13.dp)
            ) {
                SignageLabel(text = "Fragmento citado", fontSize = 9.sp)
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                    Box(modifier = Modifier.width(3.dp).fillMaxHeight().background(c.ai))
                    Text(
                        text = doc.fragmentText?.ifBlank { null } ?: "Sin fragmento disponible para esta cita.",
                        color = c.ink,
                        fontFamily = PlexMonoFontFamily,
                        fontSize = 13.sp,
                        lineHeight = 21.sp,
                        modifier = Modifier.padding(start = 11.dp)
                    )
                }
            }
        }
    }
}

/** Indicador "pensando" tipo ecualizador de 4 barras animadas (calco del prototipo, motivo
 * `faiBar` reutilizado ahí para varios estados de actividad de IA/red). */
@Composable
private fun SignageThinkingIndicator(modifier: Modifier = Modifier) {
    val c = signageTokens()
    val transition = rememberInfiniteTransition(label = "thinking")

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(2.dp))
            .background(c.panel)
            .dashedBorder(1.dp, c.line2, 2.dp)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            repeat(4) { index ->
                val scale by transition.animateFloat(
                    initialValue = 0.3f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 450, delayMillis = index * 120),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "thinkingBar$index"
                )
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(16.dp)
                        .scale(scaleX = 1f, scaleY = scale)
                        .background(c.ai)
                )
            }
        }
        Spacer(modifier = Modifier.width(11.dp))
        Text(
            text = "Pulso está buscando en los\nmanuales de faena…",
            color = c.ink2,
            fontFamily = PlexMonoFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = 16.sp
        )
    }
}

@Composable
private fun SignageChatInputBar(
    inputText: String,
    onTextChange: (String) -> Unit,
    onSend: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    val c = signageTokens()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(c.panel)
            .drawBehind {
                drawLine(color = c.line2, start = Offset(0f, 0f), end = Offset(size.width, 0f), strokeWidth = 1.dp.toPx())
            }
            .padding(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 14.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SignageTextField(
            value = inputText,
            onValueChange = onTextChange,
            label = "Consulta",
            showLabel = false,
            placeholder = "Escribe tu consulta técnica…",
            modifier = Modifier.weight(1f),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { if (enabled) onSend() })
        )
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(if (enabled) c.signal else c.panel2)
                .clickable(enabled = enabled, onClick = onSend),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Send,
                contentDescription = "Enviar",
                tint = if (enabled) c.signalInk else c.ink3,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

