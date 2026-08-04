package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DrawerState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.models.PendingDocument
import com.example.ui.theme.*
import com.example.viewmodels.MaintainersViewModel
import com.example.viewmodels.PdfDownloadState
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

// Migración a "Señalética Industrial" (Fase 8) — calco del prototipo (FrenteAI.dc.html,
// pantallas sValidaciones/sValidar, líneas 947-1069). Reemplaza a la tab "Validaciones" que
// vivía dentro de MaintainersScreen.kt (ahora solo Equipos/Componentes/Categorías).
//
// El código de documento tipo "PTT-ELE-022" del mock del prototipo no existe en el backend
// real — se usa equipmentCode (real) para el badge mono ("930E · v2").

// .NET serializa CreatedAt (UTC) como ISO-8601 con fracción de segundos + "Z"
// (ej. "2026-07-29T08:14:32.1234567Z") — mismo criterio que parseQueryTimestamp en ViewModels.kt.
internal fun parsePendingDocumentDate(raw: String): Date? = try {
    val base = raw.substringBefore(".").removeSuffix("Z")
    SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault()).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }.parse(base)
} catch (e: Exception) {
    null
}

// internal (no private): DocumentManagementScreen.kt también la usa para fechas de historial de versiones.
internal fun formatPendingDocumentDate(raw: String): String {
    val date = parsePendingDocumentDate(raw) ?: return raw
    val target = Calendar.getInstance().apply { time = date }
    val today = Calendar.getInstance()
    val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
    fun sameDay(a: Calendar, b: Calendar) =
        a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
    val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(date)
    return when {
        sameDay(target, today) -> "HOY $time"
        sameDay(target, yesterday) -> "AYER $time"
        else -> SimpleDateFormat("dd MMM yyyy", Locale("es", "CL")).format(date).uppercase()
    }
}

// Calco del prototipo (líneas 974-975): fondo relleno (no borde), color de texto y de fondo
// son de acentos DISTINTOS (ej. "Nueva versión" = texto warn sobre fondo signal-soft) — no es
// el mismo tono en dos intensidades, así que recibe ambos colores por separado.
@Composable
private fun ValidationTypeChip(label: String, textColor: Color, backgroundColor: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(2.dp))
            .background(backgroundColor)
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        SignageLabel(text = label, color = textColor, fontSize = 9.sp, lineHeight = 11.sp)
    }
}

@Composable
private fun ReplacementNote(doc: PendingDocument, modifier: Modifier = Modifier) {
    val c = signageTokens()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(c.panel2)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.width(3.dp).height(16.dp).background(c.warn))
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = if (doc.versionNumber > 1) "Reemplaza v${doc.versionNumber - 1}" else "No reemplaza ninguna versión anterior",
            color = c.ink2,
            fontFamily = PlexMonoFontFamily,
            fontSize = 11.sp,
            lineHeight = 13.sp
        )
    }
}

@Composable
fun SignageValidationsListScreen(
    viewModel: MaintainersViewModel,
    drawerState: DrawerState,
    onOpenReview: (PendingDocument) -> Unit
) {
    val c = signageTokens()
    val coroutineScope = rememberCoroutineScope()
    val pendingDocuments by viewModel.pendingDocuments.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()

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
                    SignageLabel(text = "Flujo de validación", color = c.signal, fontSize = 9.sp, lineHeight = 11.sp)
                    Text(
                        text = "Validaciones",
                        color = c.ink,
                        fontFamily = ArchivoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        lineHeight = 19.sp,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                if (pendingDocuments.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 34.dp, minHeight = 34.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(c.signal)
                            .padding(horizontal = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${pendingDocuments.size}",
                            color = c.signalInk,
                            fontFamily = ArchivoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .border(1.dp, c.line2, RoundedCornerShape(2.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(modifier = Modifier.size(10.dp).background(c.ok))
                    }
                }
            }
            Text(
                text = if (pendingDocuments.isEmpty()) "Cola limpia · nada bloqueando terreno"
                    else "${pendingDocuments.size} versiones esperan revisión · no llegan a terreno hasta ser aprobadas",
                color = if (pendingDocuments.isEmpty()) c.ok else c.ink2,
                fontFamily = PlexSansFontFamily,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 11.dp)
            )
        }

        if (isLoading) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                GlassListSkeleton(itemCount = 3, actionButtonCount = 0, trailingBadge = true)
            }
        } else if (pendingDocuments.isEmpty()) {
            // Calco del prototipo (líneas 994-1001): mismo ícono cuadrado-en-marco que el
            // indicador "cola limpia" del header, a mayor escala, para que quede claro que la
            // pantalla no está cargando/rota — simplemente no hay nada pendiente ahora mismo.
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 40.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier.size(80.dp).border(2.dp, c.ok),
                    contentAlignment = Alignment.Center
                ) {
                    Box(modifier = Modifier.size(30.dp).background(c.ok))
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Cola limpia",
                    color = c.ink,
                    fontFamily = ArchivoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    lineHeight = 24.sp,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "No hay versiones esperando validación. Todo lo aprobado ya está indexado para la IA.",
                    color = c.ink2,
                    fontFamily = PlexSansFontFamily,
                    fontSize = 13.sp,
                    lineHeight = 20.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp).widthIn(max = 270.dp)
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(16.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(pendingDocuments, key = { it.versionId }) { doc ->
                    // Calco del prototipo (líneas 970-992): sin esquinas redondeadas, borde
                    // line-2, barra de acento de 4dp en warn (no signal) — reconstruida a mano
                    // (mismo patrón que DocumentManagementCard) porque SignageCard no permite
                    // esas 3 cosas a la vez (esquinas rectas + barra de 4dp + footer de borde a
                    // borde separado del contenido con padding).
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem()
                            .height(IntrinsicSize.Min)
                            .background(c.panel)
                            .border(1.dp, c.line2)
                    ) {
                        Box(modifier = Modifier.width(4.dp).fillMaxHeight().background(c.warn))
                        Column(modifier = Modifier.weight(1f)) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 13.dp, top = 13.dp, end = 13.dp, bottom = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(9.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${doc.equipmentCode} · v${doc.versionNumber}",
                                        color = c.ink,
                                        fontFamily = PlexMonoFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.sp,
                                        lineHeight = 13.sp,
                                        modifier = Modifier.border(1.dp, c.line2, RoundedCornerShape(2.dp)).padding(horizontal = 6.dp, vertical = 4.dp)
                                    )
                                    if (doc.versionNumber > 1) {
                                        ValidationTypeChip(label = "Nueva versión", textColor = c.warn, backgroundColor = c.signalSoft)
                                    } else {
                                        ValidationTypeChip(label = "Documento nuevo", textColor = c.ai, backgroundColor = c.aiSoft)
                                    }
                                }
                                Text(
                                    text = doc.title,
                                    color = c.ink,
                                    fontFamily = ArchivoFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.5.sp,
                                    lineHeight = 19.sp
                                )
                                Column {
                                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.line))
                                    Spacer(modifier = Modifier.height(9.dp))
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            SignageLabel(text = "Equipo", fontSize = 9.sp, lineHeight = 10.sp)
                                            Text(
                                                text = "${doc.equipmentCode} — ${doc.equipmentName}",
                                                color = c.ink,
                                                fontFamily = PlexSansFontFamily,
                                                fontSize = 11.5.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(top = 0.dp)
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            SignageLabel(text = "Componente", fontSize = 9.sp, lineHeight = 10.sp)
                                            Text(
                                                text = doc.componentNames.joinToString(", ").ifBlank { "Sin componente" },
                                                color = c.ink,
                                                fontFamily = PlexSansFontFamily,
                                                fontSize = 11.5.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(top = 0.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            SignageLabel(text = "Subió", fontSize = 9.sp, lineHeight = 10.sp)
                                            Text(text = doc.createdBy, color = c.ink, fontFamily = PlexSansFontFamily, fontSize = 11.5.sp, modifier = Modifier.padding(top = 0.dp))
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            SignageLabel(text = "Cuándo", fontSize = 9.sp, lineHeight = 10.sp)
                                            Text(
                                                text = formatPendingDocumentDate(doc.createdAt),
                                                color = c.ink,
                                                fontFamily = PlexMonoFontFamily,
                                                fontSize = 11.5.sp,
                                                modifier = Modifier.padding(top = 0.dp)
                                            )
                                        }
                                    }
                                }
                                ReplacementNote(doc = doc)
                            }
                            Text(
                                text = "REVISAR Y DECIDIR",
                                color = c.signal,
                                fontFamily = ArchivoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                letterSpacing = 1.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .drawBehind {
                                        drawLine(color = c.line, start = Offset(0f, 0f), end = Offset(size.width, 0f), strokeWidth = 1.dp.toPx())
                                    }
                                    .clickable { onOpenReview(doc) }
                                    .wrapContentHeight(Alignment.CenterVertically)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SignageValidationReviewScreen(
    doc: PendingDocument,
    viewModel: MaintainersViewModel,
    onBack: () -> Unit
) {
    val c = signageTokens()
    val pdfDownloadState by viewModel.pdfDownloadState.collectAsState()
    val actionError by viewModel.actionError.collectAsState()
    val isSubmittingAction by viewModel.isSubmittingAction.collectAsState()
    var checkPdf by remember { mutableStateOf(false) }
    var checkEquipo by remember { mutableStateOf(false) }
    var checkSeguridad by remember { mutableStateOf(false) }
    var pendingAction by remember { mutableStateOf<String?>(null) } // "aprobar" | "rechazar"
    val checksOk = checkPdf && checkEquipo && checkSeguridad
    val checksCount = listOf(checkPdf, checkEquipo, checkSeguridad).count { it }

    Column(modifier = Modifier.fillMaxSize().background(c.bg)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.panel)
                .drawBehind {
                    drawLine(color = c.line, start = Offset(0f, size.height), end = Offset(size.width, size.height), strokeWidth = 1.dp.toPx())
                }
                .statusBarsPadding()
                .heightIn(min = 58.dp)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(52.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = c.ink)
            }
            Column(modifier = Modifier.padding(start = 4.dp)) {
                SignageLabel(text = "Validación de documento", color = c.signal, fontSize = 9.sp, lineHeight = 11.sp)
                Text(
                    text = "${doc.equipmentCode} · v${doc.versionNumber}",
                    color = c.ink,
                    fontFamily = ArchivoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    lineHeight = 19.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (actionError != null) {
                Row(
                    modifier = Modifier.fillMaxWidth().background(c.bad.copy(alpha = 0.12f)).border(1.dp, c.bad.copy(alpha = 0.4f)).padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = c.bad, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = actionError ?: "", color = c.ink, fontFamily = PlexSansFontFamily, fontSize = 12.sp, modifier = Modifier.weight(1f))
                }
            }

            // Panel resumen
            Column(modifier = Modifier.fillMaxWidth().background(c.panel).border(1.dp, c.line2).padding(13.dp)) {
                Text(
                    text = doc.title,
                    color = c.ink,
                    fontFamily = ArchivoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 19.sp,
                    lineHeight = 23.sp
                )
                Row(modifier = Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        SignageLabel(text = "Equipo", fontSize = 9.sp, lineHeight = 10.sp)
                        Text(text = "${doc.equipmentCode} — ${doc.equipmentName}", color = c.ink, fontFamily = PlexSansFontFamily, fontSize = 12.sp, modifier = Modifier.padding(top = 0.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        SignageLabel(text = "Componente", fontSize = 9.sp, lineHeight = 10.sp)
                        Text(
                            text = doc.componentNames.joinToString(", ").ifBlank { "Sin componente" },
                            color = c.ink, fontFamily = PlexSansFontFamily, fontSize = 12.sp, modifier = Modifier.padding(top = 0.dp)
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        SignageLabel(text = "Subió", fontSize = 9.sp, lineHeight = 10.sp)
                        Text(text = doc.createdBy, color = c.ink, fontFamily = PlexSansFontFamily, fontSize = 12.sp, modifier = Modifier.padding(top = 0.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        SignageLabel(text = "Recibido", fontSize = 9.sp, lineHeight = 10.sp)
                        Text(text = formatPendingDocumentDate(doc.createdAt), color = c.ink, fontFamily = PlexMonoFontFamily, fontSize = 12.sp, modifier = Modifier.padding(top = 0.dp))
                        Text(text = formatStorageAmount(doc.sizeBytes), color = c.ink3, fontFamily = PlexMonoFontFamily, fontSize = 9.sp)
                    }
                }
                ReplacementNote(doc = doc, modifier = Modifier.padding(top = 12.dp))
            }

            // Panel PDF
            Column(modifier = Modifier.fillMaxWidth().background(c.panel2).padding(12.dp)) {
                SignageLabel(text = "PDF recibido", fontSize = 9.sp, modifier = Modifier.padding(bottom = 10.dp))
                Column(modifier = Modifier.fillMaxWidth().background(c.paper).border(1.dp, c.line2).padding(14.dp)) {
                    Text(
                        text = "${doc.equipmentCode} · v${doc.versionNumber} · BORRADOR",
                        color = c.paperInk.copy(alpha = 0.55f),
                        fontFamily = PlexMonoFontFamily,
                        fontSize = 8.sp,
                        letterSpacing = 0.5.sp
                    )
                    Text(
                        text = doc.title,
                        color = c.paperInk,
                        fontFamily = ArchivoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        lineHeight = 17.sp,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                    Column(modifier = Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(modifier = Modifier.fillMaxWidth().height(3.dp).background(c.paperInk.copy(alpha = 0.25f)))
                        Box(modifier = Modifier.fillMaxWidth().height(3.dp).background(c.paperInk.copy(alpha = 0.25f)))
                        Box(modifier = Modifier.fillMaxWidth(0.7f).height(3.dp).background(c.paperInk.copy(alpha = 0.25f)))
                    }
                    Box(modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
                        SignageHazardStripe(color = c.paperInk.copy(alpha = 0.32f), modifier = Modifier.fillMaxWidth().height(74.dp), stripeWidth = 6.dp)
                    }
                }
                SignageButton(
                    text = "Abrir PDF completo",
                    onClick = { viewModel.previewPendingDocument(doc) },
                    variant = SignageButtonVariant.Secondary,
                    modifier = Modifier.fillMaxWidth().padding(top = 11.dp)
                )
            }

            // Panel checklist
            Row(modifier = Modifier.fillMaxWidth().border(2.dp, c.ink)) {
                SignageHazardStripe(color = c.warn, modifier = Modifier.width(8.dp).fillMaxHeight())
                Column(modifier = Modifier.weight(1f).padding(13.dp)) {
                    SignageLabel(text = "Antes de aprobar · $checksCount de 3 verificaciones", fontSize = 9.sp)
                    Text(
                        text = "Al aprobar, esta versión queda disponible en terreno y la IA empieza a citarla como fuente. La anterior pasa a archivada.",
                        color = c.ink2,
                        fontFamily = PlexSansFontFamily,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                    Column(modifier = Modifier.padding(top = 10.dp)) {
                        ChecklistRow(label = "Revisé el PDF completo, no solo la portada", checked = checkPdf, onToggle = { checkPdf = !checkPdf })
                        ChecklistRow(label = "El equipo y el componente declarados son los correctos", checked = checkEquipo, onToggle = { checkEquipo = !checkEquipo })
                        ChecklistRow(label = "Cumple el estándar de seguridad operacional de la faena", checked = checkSeguridad, onToggle = { checkSeguridad = !checkSeguridad })
                    }
                }
            }
        }

        // Barra inferior fija
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.panel)
                .border(1.dp, c.line2)
                .padding(12.dp, 12.dp, 12.dp, 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SignageButton(
                text = "Rechazar",
                onClick = { pendingAction = "rechazar" },
                variant = SignageButtonVariant.Destructive,
                modifier = Modifier.weight(1f)
            )
            if (checksOk) {
                SignageButton(
                    text = "Aprobar",
                    onClick = { pendingAction = "aprobar" },
                    variant = SignageButtonVariant.Ok,
                    modifier = Modifier.weight(1f)
                )
            } else {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 64.dp)
                        .background(c.panel2)
                        .border(1.dp, c.line),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "APROBAR\nFALTAN VERIFICACIONES",
                        color = c.ink3,
                        fontFamily = PlexMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp,
                        lineHeight = 13.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }

    // PDF preview real (descargado por versionId)
    when (val state = pdfDownloadState) {
        is PdfDownloadState.Idle -> {}
        is PdfDownloadState.Downloading -> {
            SignageLoadingDialog(title = "Abriendo PDF", subtitle = "Descargando el documento...")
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
                dismissText = "OK"
            )
        }
    }

    // Confirmar aprobar/rechazar (con notas opcionales) — reutiliza el diálogo ya existente.
    // Solo se vuelve a la lista cuando la operación TERMINA con éxito (onSuccess), no al tocar
    // el botón: navegar de inmediato dejaba ver la lista vieja un instante y el documento recién
    // aprobado desaparecía de golpe un momento después, sin transición.
    pendingAction?.let { action ->
        ApproveRejectDialog(
            doc = doc,
            action = action,
            onDismiss = { pendingAction = null },
            onConfirm = { notas ->
                if (action == "aprobar") viewModel.approveDocument(doc.versionId, notas, onSuccess = onBack)
                else viewModel.rejectDocument(doc.versionId, notas, onSuccess = onBack)
                pendingAction = null
            }
        )
    }

    if (isSubmittingAction) {
        SignageLoadingDialog(title = "Guardando decisión", subtitle = "Un momento...")
    }
}

@Composable
private fun ChecklistRow(label: String, checked: Boolean, onToggle: () -> Unit) {
    val c = signageTokens()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .drawBehind {
                drawLine(color = c.line, start = Offset(0f, 0f), end = Offset(size.width, 0f), strokeWidth = 1.dp.toPx())
            }
            .clickable(onClick = onToggle)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (checked) {
            Box(modifier = Modifier.size(26.dp).background(c.signal), contentAlignment = Alignment.Center) {
                Box(modifier = Modifier.size(11.dp).background(c.signalInk))
            }
        } else {
            Box(modifier = Modifier.size(26.dp).border(2.dp, c.line2))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = label,
            color = c.ink,
            fontFamily = PlexSansFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 12.5.sp,
            lineHeight = 17.sp,
            modifier = Modifier.weight(1f)
        )
    }
}

// Confirmación de aprobar/rechazar con notas opcionales (movido desde MaintainersScreen.kt —
// ahora solo lo usa el flujo de Validaciones).
@Composable
fun ApproveRejectDialog(
    doc: PendingDocument,
    action: String, // "aprobar" | "rechazar"
    onDismiss: () -> Unit,
    onConfirm: (notas: String?) -> Unit
) {
    var notas by remember { mutableStateOf("") }
    val isApprove = action == "aprobar"
    val c = signageTokens()
    val accentColor = if (isApprove) c.ok else c.bad

    SignageFormDialogContainer(onDismissRequest = onDismiss, accentColor = accentColor) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(accentColor.copy(alpha = 0.15f))
                .border(1.dp, accentColor, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isApprove) Icons.Default.CheckCircle else Icons.Default.Cancel,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(28.dp)
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = if (isApprove) "¿Aprobar este documento?" else "¿Rechazar este documento?",
            color = c.ink,
            fontFamily = ArchivoFontFamily,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = doc.title,
            color = c.ink2,
            fontFamily = PlexSansFontFamily,
            fontSize = 13.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(16.dp))
        SignageTextField(
            value = notas,
            onValueChange = { notas = it },
            label = "Notas (opcional)",
            placeholder = if (isApprove) "ej: Verificado, cumple estándar" else "ej: Falta información de torque en la página 3"
        )
        Spacer(modifier = Modifier.height(20.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SignageButton(
                text = "Cancelar",
                onClick = onDismiss,
                variant = SignageButtonVariant.Secondary,
                modifier = Modifier.weight(1f).heightIn(min = 56.dp)
            )
            SignageButton(
                text = if (isApprove) "Aprobar" else "Rechazar",
                onClick = { onConfirm(notas.ifBlank { null }) },
                variant = if (isApprove) SignageButtonVariant.Ok else SignageButtonVariant.Destructive,
                modifier = Modifier.weight(1f).heightIn(min = 56.dp)
            )
        }
    }
}
