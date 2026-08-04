package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.DatabaseProvider
import com.example.data.local.RecentlyViewedDocumentEntity
import com.example.models.Document
import com.example.ui.theme.*
import com.example.utils.PdfHelper
import com.example.viewmodels.SessionManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

// El fragmento citado viene tal cual se extrajo del PDF (sin saltos de línea, mezclando
// texto de cuerpo con encabezados/pies de página) — se ve como un bloque de texto plano
// sin ninguna estructura. Se insertan saltos de párrafo en los límites de oración (punto/
// signo de pregunta/exclamación seguido de mayúscula) para que se pueda leer, reutilizando
// RichTextRenderer (mismo componente que ya usa el chat) para el espaciado entre bloques.
private val sentenceBoundaryRegex = Regex("(?<=[.?!])\\s+(?=[A-ZÁÉÍÓÚÑ0-9])")
private fun formatFragmentText(raw: String): String =
    raw.trim().replace(sentenceBoundaryRegex, "\n\n")

// Migración a "Señalética Industrial" (Fase 4) — reescritura in-place: un solo composable
// autocontenido, sigue siendo un Dialog() (no una ruta de navegación) porque lo abren 4
// pantallas distintas (Biblioteca, Chat, Dashboard del técnico, Mantenedores — esta última
// aún en Glass) cada una con su propio PdfDownloadState. La firma no cambia.
@Composable
fun PdfViewerDialog(
    doc: Document,
    contentText: String,
    pdfFile: File? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val c = signageTokens()

    // La ventana propia del Dialog (más abajo) no recibe el inset real de la barra de
    // navegación del sistema — WindowInsets.navigationBars reporta 0 dentro de ella incluso
    // con decorFitsSystemWindows(false), confirmado con logs (rootColumn ocupaba la pantalla
    // completa igual). Acá, en cambio, todavía estamos en el árbol de composición de la
    // Activity (mismo que usa el footer y sí obtiene el inset real) — se calcula acá y se pasa
    // como padding fijo al contenido del diálogo.
    val navBarBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    var isRendering by remember { mutableStateOf(true) }
    var pdfPages by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var renderError by remember { mutableStateOf<String?>(null) }

    // Reading mode: 0 for PDF Render (PDFium), 1 for Plain Text
    var selectedTab by remember { mutableIntStateOf(0) }

    // Página actual (una a la vez, calco del prototipo) y zoom / ancho de página: 0.7f a 1.3f
    var currentPage by remember { mutableStateOf(0) }
    var zoomScale by remember { mutableFloatStateOf(1.0f) }

    // Registra "visto recientemente" para el Dashboard operativo — antes no había ningún
    // rastro de qué documento abrió el usuario, solo si lo había descargado. Se dispara acá
    // porque este diálogo es el único punto en común por el que pasa cualquier apertura de
    // PDF, venga de Biblioteca, Chat o Mantenedores.
    LaunchedEffect(doc.id) {
        val user = SessionManager.instance.currentUser.value ?: return@LaunchedEffect
        val faenaId = user.faenaActualId ?: return@LaunchedEffect
        // Cuando el PDF se abre desde una cita del chat, doc.code no es un código legible sino
        // el GUID interno del documento (lo reutiliza downloadPdfForDocument para armar la URL
        // de descarga, ver ChatViewModel.downloadPdfForDocument) — si se persistiera tal cual acá
        // terminaría mostrándose ese GUID en "Últimos manuales abiertos" del Dashboard.
        val isGuid = doc.code.matches(Regex("(?i)^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$"))
        DatabaseProvider.getDatabase().recentlyViewedDocumentDao().recordView(
            RecentlyViewedDocumentEntity(
                id = doc.id,
                userEmail = user.email,
                faenaId = faenaId,
                title = doc.title,
                code = if (isGuid) "" else doc.code,
                equipment = doc.equipment,
                component = doc.component,
                category = doc.category,
                uploadDate = doc.uploadDate,
                fileSize = doc.fileSize,
                status = doc.status
            )
        )
    }

    val isDark = MaterialTheme.colorScheme.surface == DarkSurface

    // Asynchronously render PDF pages using native PDFium (PdfRenderer)
    LaunchedEffect(doc, pdfFile) {
        withContext(Dispatchers.IO) {
            try {
                val targetFile = if (pdfFile != null && pdfFile.exists()) {
                    // Usar el archivo real descargado provisto explícitamente
                    pdfFile
                } else {
                    // Fallback para Library/Offline mode. Se nombra por doc.id (único por
                    // documento) para no colisionar con otros manuales del mismo equipo.
                    val manualsDir = File(context.filesDir, "manuals")
                    val fallbackFile = File(manualsDir, "${doc.id}.pdf")

                    if (!fallbackFile.exists()) {
                        PdfHelper.generatePdfFile(context, doc.title, doc.id, doc.code, doc.category, contentText)
                    } else {
                        fallbackFile
                    }
                }

                val bitmaps = PdfHelper.renderPdfToImages(context, targetFile)
                withContext(Dispatchers.Main) {
                    if (bitmaps.isEmpty()) {
                        renderError = "No se pudieron renderizar las páginas del documento."
                    } else {
                        pdfPages = bitmaps
                        currentPage = 0
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    renderError = "Error al procesar el archivo PDF: ${e.message}"
                }
            } finally {
                withContext(Dispatchers.Main) {
                    isRendering = false
                }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(c.bg)
                .padding(bottom = navBarBottomPadding)
                .testTag("pdf_viewer_dialog")
        ) {
            // HEADER — igual a doc.title + equipo/categoría de siempre (no se muestra doc.code:
            // cuando el diálogo se abre desde una cita del chat es el GUID interno del documento,
            // no un código legible, mismo motivo por el que tampoco se persiste tal cual arriba).
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(c.panel)
                    .drawBehind {
                        drawLine(color = c.line, start = Offset(0f, size.height), end = Offset(size.width, size.height), strokeWidth = 1.dp.toPx())
                    }
                    .padding(bottom = 8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 6.dp, end = 12.dp, top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("pdf_viewer_close_button")) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = c.ink)
                    }
                    Column(modifier = Modifier.weight(1f).padding(start = 2.dp)) {
                        Text(
                            text = doc.title,
                            color = c.ink,
                            fontFamily = ArchivoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        SignageLabel(text = "${doc.equipment} · ${doc.category}", fontSize = 10.sp)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // TAB SWITCHER — la pestaña de fragmento solo existe si contentText no está en
                // blanco (o sea, solo cuando se abre desde una cita del chat), igual que antes.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SignagePdfTabButton(
                        text = "Vista PDF",
                        active = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        modifier = Modifier.weight(1f).testTag("pdf_tab_button")
                    )
                    if (contentText.isNotBlank()) {
                        SignagePdfTabButton(
                            text = "Fragmento citado",
                            active = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            modifier = Modifier.weight(1f).testTag("text_tab_button")
                        )
                    }
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (selectedTab == 0) {
                    when {
                        isRendering -> {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                CircularProgressIndicator(color = c.signal)
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = "Cargando manual…",
                                    color = c.ink2,
                                    fontFamily = PlexSansFontFamily,
                                    fontSize = 14.sp
                                )
                            }
                        }
                        renderError != null -> {
                            Column(
                                modifier = Modifier.fillMaxSize().padding(24.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = c.bad, modifier = Modifier.size(48.dp))
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = renderError!!,
                                    color = c.ink,
                                    fontFamily = PlexSansFontFamily,
                                    textAlign = TextAlign.Center,
                                    fontSize = 14.sp
                                )
                            }
                        }
                        else -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(top = 16.dp, bottom = 16.dp)
                                    .testTag("pdf_pages_list"),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(zoomScale * 0.92f)
                                        .background(c.paper)
                                        .border(1.dp, c.line2)
                                ) {
                                    Image(
                                        bitmap = pdfPages[currentPage].asImageBitmap(),
                                        contentDescription = "Página ${currentPage + 1}",
                                        modifier = Modifier.fillMaxWidth(),
                                        contentScale = ContentScale.FillWidth
                                    )
                                }
                            }
                        }
                    }
                } else {
                    // FRAGMENTO CITADO — mismo contenido/lógica de siempre, solo reskineado.
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(20.dp)
                    ) {
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(
                                Icons.Default.Info,
                                contentDescription = null,
                                tint = c.ink3,
                                modifier = Modifier.size(14.dp).padding(top = 2.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Extracto del manual que la IA usó para responder — puede empezar o cortar a mitad de una sección.",
                                color = c.ink3,
                                fontFamily = PlexSansFontFamily,
                                fontSize = 11.sp,
                                lineHeight = 15.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(c.panel)
                                .border(1.dp, c.line2)
                                .padding(18.dp)
                        ) {
                            RichTextRenderer(
                                text = formatFragmentText(contentText),
                                isUser = false,
                                isDark = isDark
                            )
                        }
                    }
                }

                // BARRA INFERIOR anclada al fondo de este Box (no un hermano del Column raiz):
                // dentro de un Dialog, el Column raiz no reservaba correctamente el alto de este
                // hijo no-weight bajo los insets del sistema (confirmado con uiautomator: la
                // barra terminaba dibujandose fuera del area visible aunque deberia haber
                // reservado espacio) - anclarla con align(BottomCenter) la mantiene siempre
                // dentro de los limites de este Box sin importar eso.
                if (selectedTab == 0 && !isRendering && renderError == null && pdfPages.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(c.panel)
                            .drawBehind {
                                drawLine(color = c.line2, start = Offset(0f, 0f), end = Offset(size.width, 0f), strokeWidth = 1.dp.toPx())
                            }
                    ) {
                        val progress = (currentPage + 1).toFloat() / pdfPages.size.toFloat()
                        Box(modifier = Modifier.fillMaxWidth().height(4.dp).background(c.panel2)) {
                            Box(modifier = Modifier.fillMaxWidth(progress).height(4.dp).background(c.signal))
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val hasPrev = currentPage > 0
                            Box(
                                modifier = Modifier
                                    .width(76.dp)
                                    .height(64.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .border(1.dp, c.line2, RoundedCornerShape(3.dp))
                                    .then(if (hasPrev) Modifier.clickable { currentPage-- } else Modifier)
                                    .alpha(if (hasPrev) 1f else 0.35f),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Página anterior", tint = c.ink)
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { zoomScale = (zoomScale - 0.1f).coerceAtLeast(0.7f) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Default.ZoomOut, contentDescription = "Alejar", tint = c.ink3, modifier = Modifier.size(16.dp))
                                    }
                                    Text(
                                        text = "Página ${currentPage + 1} / ${pdfPages.size}",
                                        color = c.ink,
                                        fontFamily = PlexMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp,
                                        modifier = Modifier.padding(horizontal = 4.dp)
                                    )
                                    IconButton(
                                        onClick = { zoomScale = (zoomScale + 0.1f).coerceAtMost(1.3f) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Default.ZoomIn, contentDescription = "Acercar", tint = c.ink3, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }

                            val hasNext = currentPage < pdfPages.size - 1
                            Box(
                                modifier = Modifier
                                    .width(76.dp)
                                    .height(64.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .border(1.dp, c.line2, RoundedCornerShape(3.dp))
                                    .then(if (hasNext) Modifier.clickable { currentPage++ } else Modifier)
                                    .alpha(if (hasNext) 1f else 0.35f),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Página siguiente", tint = c.ink)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Botón de pestaña plano (borde 1px, texto mono mayúsculas) — reemplazo del segmented
 * control Glass. Un solo consumidor (el switcher PDF/Fragmento citado de este diálogo). */
@Composable
private fun SignagePdfTabButton(text: String, active: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = signageTokens()
    Box(
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(if (active) c.signalSoft else Color.Transparent)
            .border(1.dp, if (active) c.signal else c.line2, RoundedCornerShape(2.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text.uppercase(),
            color = if (active) c.signal else c.ink3,
            fontFamily = PlexMonoFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            letterSpacing = 0.8.sp
        )
    }
}
