package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.DrawerState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.models.AdminDocument
import com.example.models.DocumentVersionHistoryEntry
import com.example.ui.theme.*
import com.example.viewmodels.DocumentManagementViewModel
import kotlinx.coroutines.launch

// Migración a "Señalética Industrial" (Fase 9) — calco del prototipo (FrenteAI.dc.html, pantalla
// sDocs, líneas 1071-1141). El botón "+" del header es una adición propia (no está en el
// prototipo): abre UploadDocumentScreen en modo "documento nuevo" — el prototipo no tiene ninguna
// pantalla de creación de documento, solo el formulario modal de "subir nueva versión" para uno
// ya existente.
@Composable
fun DocumentManagementScreen(
    viewModel: DocumentManagementViewModel,
    drawerState: DrawerState,
    onCreateDocument: () -> Unit,
    onUploadVersion: (AdminDocument) -> Unit
) {
    val c = signageTokens()
    val coroutineScope = rememberCoroutineScope()

    val documents by viewModel.documents.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val isLoadingMore by viewModel.isLoadingMore.collectAsState()
    val hasMore by viewModel.hasMore.collectAsState()
    val actionError by viewModel.actionError.collectAsState()
    val historyByDocument by viewModel.historyByDocument.collectAsState()

    var disableConfirm by remember { mutableStateOf<Pair<AdminDocument, Boolean>?>(null) } // doc, activando
    val expandedDocs = remember { mutableStateMapOf<String, Boolean>() }

    var filterEquipo by remember { mutableStateOf<String?>(null) }
    var filterComponente by remember { mutableStateOf<String?>(null) }
    var filterCategoria by remember { mutableStateOf<String?>(null) }
    var filterEstado by remember { mutableStateOf<String?>(null) }
    var showEquipoMenu by remember { mutableStateOf(false) }
    var showComponenteMenu by remember { mutableStateOf(false) }
    var showCategoriaMenu by remember { mutableStateOf(false) }
    var showEstadoMenu by remember { mutableStateOf(false) }

    val equipoOptions = remember(documents) { documents.map { it.equipmentName }.distinct().sorted() }
    val componenteOptions = remember(documents) {
        documents.flatMap { it.componentNames.split(",").map { name -> name.trim() } }.filter { it.isNotBlank() }.distinct().sorted()
    }
    val categoriaOptions = remember(documents) { documents.map { it.categoryName }.distinct().sorted() }

    val filteredDocuments = remember(documents, filterEquipo, filterComponente, filterCategoria, filterEstado) {
        documents.filter { doc ->
            (filterEquipo == null || doc.equipmentName == filterEquipo) &&
                (filterComponente == null || doc.componentNames.contains(filterComponente!!)) &&
                (filterCategoria == null || doc.categoryName == filterCategoria) &&
                (filterEstado == null || doc.status == filterEstado)
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(c.bg)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.panel)
                .drawBehind {
                    drawLine(color = c.line, start = Offset(0f, size.height), end = Offset(size.width, size.height), strokeWidth = 1.dp.toPx())
                }
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp).padding(start = 6.dp, end = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { coroutineScope.launch { drawerState.open() } }, modifier = Modifier.size(52.dp)) {
                    SignageMenuIcon()
                }
                Column(modifier = Modifier.weight(1f).padding(start = 4.dp)) {
                    SignageLabel(text = "Panel administrativo", color = c.signal, fontSize = 9.sp, lineHeight = 11.sp)
                    Text(
                        text = "Gestión de documentos",
                        color = c.ink,
                        fontFamily = ArchivoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        lineHeight = 19.sp,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(c.signal)
                        .clickable(onClick = onCreateDocument),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Nuevo documento", tint = c.signalInk)
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                SignageFilterChip(
                    label = "Equipo",
                    value = filterEquipo,
                    placeholder = "Equipo",
                    onClick = { showEquipoMenu = true },
                    minHeight = 40.dp
                ) {
                    DropdownMenu(expanded = showEquipoMenu, onDismissRequest = { showEquipoMenu = false }, modifier = Modifier.background(c.panel)) {
                        DropdownMenuItem(text = { Text("Todos", color = c.ink, fontFamily = PlexSansFontFamily) }, onClick = { filterEquipo = null; showEquipoMenu = false })
                        equipoOptions.forEach { opt ->
                            DropdownMenuItem(text = { Text(opt, color = c.ink, fontFamily = PlexSansFontFamily) }, onClick = { filterEquipo = opt; showEquipoMenu = false })
                        }
                    }
                }
                SignageFilterChip(
                    label = "Componente",
                    value = filterComponente,
                    placeholder = "Componente",
                    onClick = { showComponenteMenu = true },
                    minHeight = 40.dp
                ) {
                    DropdownMenu(expanded = showComponenteMenu, onDismissRequest = { showComponenteMenu = false }, modifier = Modifier.background(c.panel)) {
                        DropdownMenuItem(text = { Text("Todos", color = c.ink, fontFamily = PlexSansFontFamily) }, onClick = { filterComponente = null; showComponenteMenu = false })
                        componenteOptions.forEach { opt ->
                            DropdownMenuItem(text = { Text(opt, color = c.ink, fontFamily = PlexSansFontFamily) }, onClick = { filterComponente = opt; showComponenteMenu = false })
                        }
                    }
                }
                SignageFilterChip(
                    label = "Categoría",
                    value = filterCategoria,
                    placeholder = "Categoría",
                    onClick = { showCategoriaMenu = true },
                    minHeight = 40.dp
                ) {
                    DropdownMenu(expanded = showCategoriaMenu, onDismissRequest = { showCategoriaMenu = false }, modifier = Modifier.background(c.panel)) {
                        DropdownMenuItem(text = { Text("Todas", color = c.ink, fontFamily = PlexSansFontFamily) }, onClick = { filterCategoria = null; showCategoriaMenu = false })
                        categoriaOptions.forEach { opt ->
                            DropdownMenuItem(text = { Text(opt, color = c.ink, fontFamily = PlexSansFontFamily) }, onClick = { filterCategoria = opt; showCategoriaMenu = false })
                        }
                    }
                }
                SignageFilterChip(
                    label = "Estado",
                    value = filterEstado,
                    placeholder = "Estado",
                    onClick = { showEstadoMenu = true },
                    minHeight = 40.dp
                ) {
                    DropdownMenu(expanded = showEstadoMenu, onDismissRequest = { showEstadoMenu = false }, modifier = Modifier.background(c.panel)) {
                        DropdownMenuItem(text = { Text("Todos", color = c.ink, fontFamily = PlexSansFontFamily) }, onClick = { filterEstado = null; showEstadoMenu = false })
                        listOf("Activo", "Obsoleto", "Pendiente").forEach { opt ->
                            DropdownMenuItem(text = { Text(opt, color = c.ink, fontFamily = PlexSansFontFamily) }, onClick = { filterEstado = opt; showEstadoMenu = false })
                        }
                    }
                }
            }
        }

        if (actionError != null) {
            Row(
                modifier = Modifier.fillMaxWidth().background(c.bad.copy(alpha = 0.12f)).border(1.dp, c.bad.copy(alpha = 0.4f)).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = c.bad, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = actionError ?: "", color = c.ink, fontFamily = PlexSansFontFamily, fontSize = 12.sp, modifier = Modifier.weight(1f))
                Text(
                    text = "CERRAR",
                    color = c.ink2,
                    fontFamily = PlexMonoFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 10.sp,
                    modifier = Modifier.clickable { viewModel.dismissActionError() }.padding(4.dp)
                )
            }
        }

        if (isLoading) {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp)
            ) {
                GlassListSkeleton(itemCount = 4, actionButtonCount = 2, trailingBadge = true)
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(16.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (filteredDocuments.isEmpty()) {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().padding(top = 40.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = if (documents.isEmpty()) "No hay documentos cargados todavía." else "Ningún documento coincide con los filtros.",
                                color = c.ink3,
                                fontFamily = PlexSansFontFamily,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
                items(filteredDocuments) { doc ->
                    DocumentManagementCard(
                        doc = doc,
                        expanded = expandedDocs[doc.id] == true,
                        history = historyByDocument[doc.id],
                        onToggleHistory = {
                            val next = !(expandedDocs[doc.id] ?: false)
                            expandedDocs[doc.id] = next
                            if (next) viewModel.loadHistoryIfNeeded(doc.id)
                        },
                        onUploadVersion = { onUploadVersion(doc) },
                        onDisable = { disableConfirm = doc to false },
                        onEnable = { disableConfirm = doc to true }
                    )
                }
                if (hasMore) {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                            if (isLoadingMore) {
                                SignageLabel(text = "Cargando…", fontSize = 10.sp)
                            } else {
                                Text(
                                    text = "CARGAR MÁS",
                                    color = c.signal,
                                    fontFamily = PlexMonoFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.sp,
                                    letterSpacing = 1.sp,
                                    modifier = Modifier.clickable { viewModel.loadMore() }.padding(12.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    disableConfirm?.let { (doc, activando) ->
        SignageAlertDialog(
            title = if (activando) "¿Reactivar este documento?" else "¿Dar de baja este documento?",
            message = if (activando)
                "\"${doc.title}\" vuelve a estar disponible para los técnicos y la IA vuelve a citarlo como fuente."
            else
                "\"${doc.title}\" deja de mostrarse a los técnicos y sale del índice de la IA. El historial se conserva; puedes reactivarlo después.",
            onDismissRequest = { disableConfirm = null },
            accentColor = if (activando) c.ok else c.bad,
            confirmText = if (activando) "Reactivar" else "Dar de baja",
            onConfirm = {
                if (activando) viewModel.enableDocument(doc.id) else viewModel.disableDocument(doc.id)
                disableConfirm = null
            },
            dismissText = "Cancelar"
        )
    }
}

// Reconstruido a mano (no vía SignageCard) para poder calcar el prototipo exactamente: el
// prototipo separa el contenido con padding (código/título/equipo/versión activa) de dos filas
// de "botón" que van de borde a borde de la tarjeta (HISTORIAL con fondo panel-2, y
// Subir/Dar de baja transparentes con divisor vertical entre ambas) — SignageCard aplica el
// mismo padding a todo el contenido por igual, no permite mezclar ambos.
@Composable
private fun DocumentManagementCard(
    doc: AdminDocument,
    expanded: Boolean,
    history: List<DocumentVersionHistoryEntry>?,
    onToggleHistory: () -> Unit,
    onUploadVersion: () -> Unit,
    onDisable: () -> Unit,
    onEnable: () -> Unit
) {
    val c = signageTokens()
    val (accent, label) = when (doc.status) {
        "Activo" -> c.ok to "ACTIVO"
        "Obsoleto" -> c.ink3 to "OBSOLETO"
        else -> c.warn to "PENDIENTE"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(3.dp))
            .background(c.panel)
            .border(1.dp, c.line2, RoundedCornerShape(3.dp))
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Column(modifier = Modifier.padding(13.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = doc.equipmentCode,
                        color = c.signal,
                        fontFamily = PlexMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        modifier = Modifier.border(1.dp, c.signal, RoundedCornerShape(2.dp)).padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(8.dp).background(accent))
                        Spacer(modifier = Modifier.width(6.dp))
                        SignageLabel(text = label, color = accent, fontSize = 9.sp, lineHeight = 11.sp)
                    }
                }
                Text(
                    text = doc.title,
                    color = c.ink,
                    fontFamily = ArchivoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    lineHeight = 20.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 10.dp)
                )
                Text(
                    text = listOfNotNull(doc.equipmentName, doc.componentNames.ifBlank { null }, doc.categoryName).joinToString(" · "),
                    color = c.ink2,
                    fontFamily = PlexSansFontFamily,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp)
                )
                HorizontalDivider(color = c.line, modifier = Modifier.padding(top = 9.dp))
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 9.dp)) {
                    SignageLabel(text = "Versión activa", fontSize = 9.sp, lineHeight = 11.sp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "v${doc.versionNumber} · ${formatPendingDocumentDate(doc.activeVersionDate)}",
                        color = c.ink,
                        fontFamily = PlexMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp
                    )
                }
            }

            // Botón "historial" de borde a borde (fondo panel-2, calco del prototipo).
            Text(
                text = if (expanded) "OCULTAR HISTORIAL" else "HISTORIAL (${doc.versionNumber})",
                color = c.ink2,
                fontFamily = PlexMonoFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 10.sp,
                letterSpacing = 1.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        drawLine(color = c.line, start = Offset(0f, 0f), end = Offset(size.width, 0f), strokeWidth = 1.dp.toPx())
                    }
                    .background(c.panel2)
                    .clickable(onClick = onToggleHistory)
                    .padding(vertical = 13.dp)
            )

            if (expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawBehind {
                            drawLine(color = c.line, start = Offset(0f, 0f), end = Offset(size.width, 0f), strokeWidth = 1.dp.toPx())
                        }
                        .padding(13.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    if (history == null) {
                        SignageLabel(text = "Cargando historial…", fontSize = 9.sp, lineHeight = 11.sp)
                    } else {
                        history.forEachIndexed { index, entry ->
                            VersionHistoryRow(entry)
                            if (index < history.lastIndex) HorizontalDivider(color = c.line)
                        }
                    }
                }
            }

            // Fila "Subir nueva versión / Dar de baja" de borde a borde, transparente, con
            // divisor vertical entre ambas (calco del prototipo).
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .drawBehind {
                        drawLine(color = c.line, start = Offset(0f, 0f), end = Offset(size.width, 0f), strokeWidth = 1.dp.toPx())
                    }
            ) {
                Text(
                    text = "SUBIR NUEVA VERSIÓN",
                    color = c.signal,
                    fontFamily = PlexMonoFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    letterSpacing = 0.6.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(onClick = onUploadVersion)
                        .padding(vertical = 13.dp)
                )
                Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(c.line))
                Text(
                    text = if (doc.status == "Obsoleto") "REACTIVAR" else "DAR DE BAJA",
                    color = c.ink2,
                    fontFamily = PlexMonoFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    letterSpacing = 0.6.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxHeight()
                        .clickable(onClick = if (doc.status == "Obsoleto") onEnable else onDisable)
                        .padding(horizontal = 18.dp, vertical = 13.dp)
                )
            }
        }
    }
}

@Composable
private fun VersionHistoryRow(entry: DocumentVersionHistoryEntry) {
    val c = signageTokens()
    // Calco del prototipo: chip relleno para Aprobada/Pendiente, solo borde para
    // Archivada/Rechazada — y una sola línea de autor (Validó si ya se validó, si no Subió),
    // no las dos por separado.
    val (statusColor, statusSoftBg, statusLabel) = when (entry.status) {
        "Approved" -> Triple(c.ok, c.okSoft, "APROBADA")
        "Rejected" -> Triple(c.bad, null, "RECHAZADA")
        "Archived" -> Triple(c.ink3, null, "ARCHIVADA")
        "Deprecated" -> Triple(c.ink3, null, "DEPRECADA")
        else -> Triple(c.warn, c.signalSoft, "PENDIENTE")
    }
    val autorLine = if (entry.validatedBy != null) "Validó: ${entry.validatedBy}" else "Subió: ${entry.createdBy}"
    val fecha = entry.validationDate ?: entry.createdAt

    Column(
        modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = "v${entry.versionNumber}", color = c.ink, fontFamily = PlexMonoFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            Spacer(modifier = Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(2.dp))
                    .then(
                        if (statusSoftBg != null) Modifier.background(statusSoftBg)
                        else Modifier.border(1.dp, statusColor.copy(alpha = 0.5f), RoundedCornerShape(2.dp))
                    )
                    .padding(horizontal = 6.dp, vertical = 3.dp)
            ) {
                SignageLabel(text = statusLabel, color = statusColor, fontSize = 9.sp, lineHeight = 11.sp)
            }
            Spacer(modifier = Modifier.weight(1f))
            Text(text = formatPendingDocumentDate(fecha), color = c.ink3, fontFamily = PlexMonoFontFamily, fontSize = 10.sp)
        }
        Text(
            text = autorLine,
            color = c.ink3,
            fontFamily = PlexMonoFontFamily,
            fontSize = 10.sp,
            modifier = Modifier.padding(top = 5.dp)
        )
        if (!entry.notasValidacion.isNullOrBlank()) {
            Row(modifier = Modifier.padding(top = 6.dp)) {
                Box(modifier = Modifier.width(3.dp).background(c.bad))
                Text(
                    text = entry.notasValidacion,
                    color = c.ink2,
                    fontFamily = PlexSansFontFamily,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(start = 10.dp)
                )
            }
        }
    }
}
