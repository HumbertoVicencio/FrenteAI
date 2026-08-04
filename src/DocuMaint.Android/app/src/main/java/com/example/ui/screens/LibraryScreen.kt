package com.example.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DrawerState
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.models.Category
import com.example.models.Document
import com.example.ui.theme.*
import com.example.viewmodels.LibraryUiState
import com.example.viewmodels.LibraryViewModel
import com.example.viewmodels.PdfDownloadState
import com.example.viewmodels.SessionManager
import com.example.viewmodels.SyncBannerState
import kotlinx.coroutines.launch

// Migración a "Señalética Industrial" (Fase 3) — reescritura in-place: a diferencia de
// Dashboard/Chat, Biblioteca no tiene ni body compartido con otro rol ni un archivo
// compartido con una pantalla Glass (RichTextRenderer/PdfViewerDialog) que forzara a
// extraer a un archivo nuevo. LibraryViewModel no cambia su superficie pública.

@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    drawerState: DrawerState,
    onNavigateToUpload: () -> Unit = {},
    onNavigateToChat: () -> Unit = {},
    onAskAboutDoc: (Document) -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val offlineOnly by viewModel.offlineOnly.collectAsState()
    val downloadedDocs by viewModel.downloadedDocuments.collectAsState()
    val downloadProgress by viewModel.downloadProgress.collectAsState()
    val pdfDownloadState by viewModel.pdfDownloadState.collectAsState()
    val isOnline by SessionManager.instance.isOnline.collectAsState()
    val isWifi by SessionManager.instance.isWifi.collectAsState()
    val syncBanner by viewModel.syncBanner.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val selectedCategory by viewModel.selectedCategory.collectAsState()

    val coroutineScope = rememberCoroutineScope()
    var showCategoryMenu by remember { mutableStateOf(false) }
    val c = signageTokens()

    // Chequeo de pendientes al entrar a la pantalla — cubre el caso de estar en Wi-Fi de
    // forma estable cuando un documento nuevo se aprueba (sin eso, solo se detectaría en
    // la próxima transición de conectividad, que puede no llegar nunca).
    LaunchedEffect(Unit) {
        viewModel.checkForPendingDocuments()
    }

    // Botón de almacenamiento unificado (BAJAR/LIBERAR, calco del prototipo) — la
    // confirmación antes de liberar espacio y el aviso honesto de "sin conexión" (sin
    // prometer una cola automática que no existe en LibraryViewModel) viven acá, no en
    // el ViewModel.
    var pendingDownloadDoc by remember { mutableStateOf<Document?>(null) }
    var pendingRemoveDoc by remember { mutableStateOf<Document?>(null) }

    val totalDocs = (uiState as? LibraryUiState.Success)?.documents?.size ?: 0
    val downloadedCount = downloadedDocs.size
    val pendingSyncCount = (totalDocs - downloadedCount).coerceAtLeast(0)
    val biblioMeta = if (offlineOnly) {
        "Modo offline · $downloadedCount disponibles"
    } else {
        "$totalDocs documentos · $downloadedCount en el teléfono"
    }

    when (val state = pdfDownloadState) {
        is PdfDownloadState.Downloading -> {
            SignageLoadingDialog(
                title = "Abriendo manual",
                subtitle = "Descargando o abriendo el documento…"
            )
        }
        is PdfDownloadState.Ready -> {
            PdfViewerDialog(
                doc = state.doc,
                contentText = "",
                pdfFile = state.file,
                onDismiss = { viewModel.closePdfPreview() }
            )
        }
        is PdfDownloadState.Error -> {
            SignageAlertDialog(
                title = "Error",
                message = state.message,
                onDismissRequest = { viewModel.closePdfPreview() },
                accentColor = c.bad,
                dismissText = "Cerrar"
            )
        }
        else -> { /* Idle: sin diálogo */ }
    }

    pendingDownloadDoc?.let { doc ->
        SignageAlertDialog(
            title = "Sin conexión",
            message = "Conéctate a internet para descargar \"${doc.title}\".",
            onDismissRequest = { pendingDownloadDoc = null },
            dismissText = "Entendido"
        )
    }

    pendingRemoveDoc?.let { doc ->
        SignageAlertDialog(
            title = "¿Eliminar manual descargado?",
            message = "Se eliminará \"${doc.title}\" (${doc.fileSize}) de este teléfono. Puedes volver a descargarlo cuando quieras.",
            onDismissRequest = { pendingRemoveDoc = null },
            accentColor = c.bad,
            confirmText = "Eliminar",
            onConfirm = {
                viewModel.removeDownloadedDocument(doc.id)
                pendingRemoveDoc = null
            },
            dismissText = "Cancelar"
        )
    }

    SignageBackground {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            // Calco del prototipo: título, buscador y selector de categoría viven dentro de
            // un mismo bloque de header (mismo fondo, una sola línea divisoria al final) en
            // vez de secciones separadas.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(c.panel)
                    .drawBehind {
                        drawLine(color = c.line, start = Offset(0f, size.height), end = Offset(size.width, size.height), strokeWidth = 1.dp.toPx())
                    }
                    .padding(bottom = 14.dp)
            ) {
                SignageLibraryTopBar(
                    subtitle = biblioMeta,
                    onMenuClick = { coroutineScope.launch { drawerState.open() } }
                )

                SignageTextField(
                    value = searchQuery,
                    onValueChange = { viewModel.onSearchQueryChanged(it) },
                    label = "Buscar",
                    showLabel = false,
                    placeholder = "Buscar por código, equipo o componente",
                    leadingIcon = Icons.Default.Search,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    trailingContent = if (searchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { viewModel.onSearchQueryChanged("") }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "Limpiar búsqueda", tint = c.ink3, modifier = Modifier.size(16.dp))
                            }
                        }
                    } else null
                )

                if (categories.isNotEmpty()) {
                    SignageFilterChip(
                        label = "Categoría:",
                        value = selectedCategory?.name ?: "Todas",
                        placeholder = "Todas",
                        onClick = { showCategoryMenu = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        minHeight = 56.dp,
                        labelFontSize = 11.sp,
                        valueFontSize = 15.sp,
                        iconSize = 20.dp
                    ) {
                        DropdownMenu(
                            expanded = showCategoryMenu,
                            onDismissRequest = { showCategoryMenu = false },
                            modifier = Modifier.background(c.panel)
                        ) {
                            DropdownMenuItem(
                                text = { Text("Todas", color = c.ink, fontFamily = PlexSansFontFamily) },
                                onClick = { viewModel.selectCategory(null); showCategoryMenu = false }
                            )
                            categories.forEach { category ->
                                DropdownMenuItem(
                                    text = { Text(category.name, color = c.ink, fontFamily = PlexSansFontFamily) },
                                    onClick = { viewModel.selectCategory(category); showCategoryMenu = false }
                                )
                            }
                        }
                    }
                }
            }

            if (offlineOnly) {
                SignageCard(
                    accentColor = c.warn,
                    backgroundColor = c.panel2,
                    contentPadding = 12.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 14.dp)
                ) {
                    Text(
                        text = "Sin conexión · ves los $downloadedCount manuales guardados en el teléfono",
                        color = c.ink2,
                        fontFamily = PlexSansFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                }
            } else if (isWifi) {
                SignageCard(
                    accentColor = c.ai,
                    backgroundColor = c.aiSoft,
                    contentPadding = 12.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 14.dp)
                ) {
                    Text(
                        text = "Sincronización automática en Wi-Fi · $pendingSyncCount pendientes de descarga",
                        color = c.ink2,
                        fontFamily = PlexSansFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                }
            }

            syncBanner?.let { banner ->
                val (accent, message) = when (banner) {
                    is SyncBannerState.Error -> c.bad to banner.message
                    is SyncBannerState.Wifi -> c.warn to banner.message
                    is SyncBannerState.Info -> c.ok to banner.message
                }
                SignageCard(
                    accentColor = accent,
                    contentPadding = 12.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = message,
                            color = c.ink,
                            fontFamily = PlexSansFontFamily,
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { viewModel.dismissSyncBanner() }, modifier = Modifier.size(24.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = c.ink3, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            when (val state = uiState) {
                is LibraryUiState.Loading -> {
                    // Limitación aceptada de esta fase: el skeleton de carga se queda con
                    // estilo Glass — se migra cuando se aborde el resto de la app.
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp)
                    ) {
                        GlassListSkeleton(itemCount = 5, actionButtonCount = 0, trailingBadge = true)
                    }
                }
                is LibraryUiState.Error -> {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.ErrorOutline, contentDescription = "Error", tint = c.bad, modifier = Modifier.size(48.dp))
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(text = state.message, color = c.ink, fontFamily = PlexSansFontFamily, textAlign = TextAlign.Center)
                        }
                    }
                }
                is LibraryUiState.Success -> {
                    if (state.documents.isEmpty()) {
                        if (offlineOnly) {
                            Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    text = "No tienes manuales descargados localmente.",
                                    color = c.ink2,
                                    fontFamily = PlexSansFontFamily,
                                    fontSize = 14.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        } else {
                            SignageLibraryEmptyState(
                                query = searchQuery,
                                onAskAi = onNavigateToChat,
                                onClearSearch = { viewModel.onSearchQueryChanged("") },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(state.documents, key = { it.id }) { doc ->
                                val isDownloaded = downloadedDocs.any { it.id == doc.id }
                                SignageManualCard(
                                    doc = doc,
                                    isDownloaded = isDownloaded,
                                    downloadProgress = downloadProgress[doc.id],
                                    onOpenClick = { viewModel.openPdfPreview(doc) },
                                    onAskClick = { onAskAboutDoc(doc) },
                                    onStorageClick = {
                                        when {
                                            isDownloaded -> pendingRemoveDoc = doc
                                            !isOnline -> pendingDownloadDoc = doc
                                            else -> viewModel.downloadDocument(doc)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SignageLibraryTopBar(
    subtitle: String,
    onMenuClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = signageTokens()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onMenuClick) {
            SignageMenuIcon()
        }
        Column(modifier = Modifier.weight(1f).padding(start = 6.dp)) {
            Text(
                text = "Biblioteca técnica",
                color = c.ink,
                fontFamily = ArchivoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
            SignageLabel(text = subtitle, fontSize = 9.sp)
        }
    }
}

@Composable
private fun SignageManualMetaCell(label: String, value: String, modifier: Modifier = Modifier) {
    val c = signageTokens()
    Column(modifier = modifier) {
        SignageLabel(text = label, fontSize = 9.sp, lineHeight = 11.sp)
        Text(
            text = value,
            color = c.ink,
            fontFamily = PlexSansFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Badge de estado de descarga — 3 estados mutuamente excluyentes, calco del prototipo:
 * cuadrado sólido verde "en el teléfono", 2 barras animadas azules con el progreso real
 * "descargando N%", cuadrado hueco gris "solo en línea". */
@Composable
private fun SignageManualStatusBadge(isDownloaded: Boolean, downloadProgress: Float?) {
    val c = signageTokens()
    when {
        downloadProgress != null -> {
            val transition = rememberInfiniteTransition(label = "downloadBadge")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    repeat(2) { index ->
                        val scale by transition.animateFloat(
                            initialValue = 0.3f,
                            targetValue = 1f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(durationMillis = 450, delayMillis = index * 150),
                                repeatMode = RepeatMode.Reverse
                            ),
                            label = "downloadBar$index"
                        )
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(9.dp)
                                .scale(scaleX = 1f, scaleY = scale)
                                .background(c.ai)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                SignageLabel(text = "Descargando ${(downloadProgress * 100).toInt()}%", color = c.ai, fontSize = 10.sp)
            }
        }
        isDownloaded -> {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(8.dp).background(c.ok))
                Spacer(modifier = Modifier.width(6.dp))
                SignageLabel(text = "En el teléfono", color = c.ok, fontSize = 10.sp)
            }
        }
        else -> {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(8.dp).border(2.dp, c.ink3))
                Spacer(modifier = Modifier.width(6.dp))
                SignageLabel(text = "Solo en línea", color = c.ink3, fontSize = 10.sp)
            }
        }
    }
}

/** Card de manual: badge de código (equipo) + badge de estado, título/categoría, grilla
 * 2x2 de metadatos y pie de 3 botones (Abrir/Leer offline, Preguntar, Bajar/Liberar). */
@Composable
private fun SignageManualCard(
    doc: Document,
    isDownloaded: Boolean,
    downloadProgress: Float?,
    onOpenClick: () -> Unit,
    onAskClick: () -> Unit,
    onStorageClick: () -> Unit
) {
    val c = signageTokens()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(3.dp))
            .background(c.panel)
            .border(1.dp, c.line2, RoundedCornerShape(3.dp))
    ) {
        Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = doc.code,
                    color = c.signal,
                    fontFamily = PlexMonoFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier
                        .border(1.dp, c.signal, RoundedCornerShape(2.dp))
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                )
                SignageManualStatusBadge(isDownloaded = isDownloaded, downloadProgress = downloadProgress)
            }
            Column {
                Text(
                    text = doc.title,
                    color = c.ink,
                    fontFamily = ArchivoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    lineHeight = 20.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = doc.category,
                    color = c.ink2,
                    fontFamily = PlexSansFontFamily,
                    fontSize = 11.5.sp
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        drawLine(color = c.line, start = Offset(0f, 0f), end = Offset(size.width, 0f), strokeWidth = 1.dp.toPx())
                    }
                    .padding(top = 10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SignageManualMetaCell(label = "Equipo", value = doc.equipment, modifier = Modifier.weight(1f))
                    SignageManualMetaCell(label = "Componente", value = doc.component, modifier = Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.height(7.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SignageManualMetaCell(label = "Aprobado", value = doc.uploadDate, modifier = Modifier.weight(1f))
                    SignageManualMetaCell(label = "Peso", value = doc.fileSize, modifier = Modifier.weight(1f))
                }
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
                modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 52.dp).clickable(onClick = onOpenClick),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isDownloaded) "LEER OFFLINE" else "ABRIR",
                    color = c.ink,
                    fontFamily = PlexMonoFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    letterSpacing = 0.5.sp
                )
            }
            Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(c.line))
            Box(
                modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 52.dp).clickable(onClick = onAskClick),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "PREGUNTAR",
                    color = c.ai,
                    fontFamily = PlexMonoFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    letterSpacing = 0.5.sp
                )
            }
            Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(c.line))
            Box(
                modifier = Modifier.width(74.dp).fillMaxHeight().heightIn(min = 52.dp).clickable(onClick = onStorageClick),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isDownloaded) "LIBERAR" else "BAJAR",
                    color = c.ink3,
                    fontFamily = PlexMonoFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    letterSpacing = 0.5.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun SignageLibraryEmptyState(
    query: String,
    onAskAi: () -> Unit,
    onClearSearch: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = signageTokens()
    Column(
        modifier = modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(88.dp).border(2.dp, c.line2),
            contentAlignment = Alignment.Center
        ) {
            SignageHazardStripe(color = c.line, stripeWidth = 6.dp, modifier = Modifier.matchParentSize())
            Box(modifier = Modifier.width(26.dp).height(2.dp).background(c.ink3))
        }
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = "Sin resultados",
            color = c.ink,
            fontFamily = ArchivoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 21.sp
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = if (query.isNotBlank()) "No hay manuales aprobados que coincidan con «$query»." else "No hay manuales aprobados en tu faena.",
            color = c.ink2,
            fontFamily = PlexSansFontFamily,
            fontSize = 13.5.sp,
            lineHeight = 20.sp,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(20.dp))
        Column(modifier = Modifier.fillMaxWidth(0.85f), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            SignageButton(text = "Preguntarle a la IA", onClick = onAskAi, modifier = Modifier.fillMaxWidth())
            if (query.isNotBlank()) {
                SignageButton(
                    text = "Limpiar la búsqueda",
                    onClick = onClearSearch,
                    variant = SignageButtonVariant.Secondary,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
