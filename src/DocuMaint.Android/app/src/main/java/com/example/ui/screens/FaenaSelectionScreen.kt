package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.models.Faena
import com.example.ui.theme.*
import com.example.viewmodels.FaenaSelectionViewModel
import com.example.viewmodels.LibraryViewModel

// Pantalla "Selecciona tu faena" (calco de FrenteAI_ prototipo Android navegable/FrenteAI.dc.html
// líneas 139-169) — se muestra justo después del login cuando el usuario tiene más de una faena
// asignada (MainActivity.kt decide eso), y también se reutiliza desde "CAMBIAR" en la tarjeta
// "FAENA ACTIVA" del drawer (MainDrawerLayout.kt). No usa MainDrawerLayout (mismo criterio que
// SignageProfileScreen/UploadDocumentScreen: pantalla de "detalle", sin hamburguesa).
//
// El prototipo muestra una 3ª columna "OFFLINE" (peso descargado) por faena — dato que no existe
// de verdad: la caché local (Room) se guarda por usuario, no por faena. Se reemplaza por el
// tamaño TOTAL ya descargado en el dispositivo (agregado, no específico de esa faena), etiquetado
// "CACHÉ TOTAL" para no insinuar que pertenece solo a esa faena — decisión confirmada con el
// usuario. Tampoco se implementa la retención de "7 días" que menciona el prototipo (la caché
// sigue siendo por-usuario; los manuales de una faena ya no elegida simplemente dejan de listarse).
@Composable
fun FaenaSelectionScreen(
    viewModel: FaenaSelectionViewModel,
    libraryViewModel: LibraryViewModel,
    canGoBack: Boolean,
    onBack: () -> Unit,
    onFaenaSelected: () -> Unit
) {
    val c = signageTokens()
    val faenas by viewModel.faenas.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val error by viewModel.error.collectAsState()
    val selectingFaenaId by viewModel.selectingFaenaId.collectAsState()
    val storageStats by libraryViewModel.storageStats.collectAsState()

    // Entrada obligatoria post-login (canGoBack = false): no hay pantalla anterior a la que
    // volver, así que el botón físico de back se bloquea en vez de sacar al usuario a un
    // estado sin faena elegida.
    BackHandler(enabled = !canGoBack) {}

    LaunchedEffect(Unit) { viewModel.loadFaenas() }

    Column(modifier = Modifier.fillMaxSize().background(c.bg)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.panel)
                .drawBehind {
                    drawLine(color = c.line, start = Offset(0f, size.height), end = Offset(size.width, size.height), strokeWidth = 1.dp.toPx())
                }
                .statusBarsPadding()
                .padding(horizontal = 22.dp)
        ) {
            if (canGoBack) {
                IconButton(onClick = onBack, modifier = Modifier.padding(top = 6.dp).offset(x = (-12).dp).size(44.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = c.ink)
                }
            } else {
                Spacer(modifier = Modifier.height(26.dp))
            }
            SignageLabel(text = "Selección de faena", color = c.ink3, fontSize = 10.sp, lineHeight = 12.sp)
            Text(
                text = "Selecciona\ntu faena",
                color = c.ink,
                fontFamily = ArchivoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 30.sp,
                lineHeight = 32.sp,
                modifier = Modifier.padding(top = 10.dp)
            )
            Text(
                text = "Se descargarán los manuales aprobados de la faena que elijas.",
                color = c.ink2,
                fontFamily = PlexSansFontFamily,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                modifier = Modifier.padding(top = 12.dp, bottom = 18.dp)
            )
        }

        if (error != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 10.dp)
                    .background(c.bad.copy(alpha = 0.12f))
                    .border(1.dp, c.bad.copy(alpha = 0.4f))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = c.bad, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = error ?: "", color = c.ink, fontFamily = PlexSansFontFamily, fontSize = 12.sp, modifier = Modifier.weight(1f))
                Text(
                    text = "REINTENTAR",
                    color = c.signal,
                    fontFamily = PlexMonoFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 10.sp,
                    modifier = Modifier.clickable { viewModel.loadFaenas() }.padding(4.dp)
                )
            }
        }

        if (isLoading) {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(18.dp)
            ) {
                GlassListSkeleton(itemCount = 2, actionButtonCount = 0, trailingBadge = false)
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 18.dp),
                contentPadding = PaddingValues(top = 14.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(faenas, key = { it.id }) { faena ->
                    FaenaSelectionCard(
                        faena = faena,
                        isSelecting = selectingFaenaId == faena.id,
                        cacheBytes = storageStats?.usedBytes ?: 0L,
                        onClick = { viewModel.selectFaena(faena.id) { ok -> if (ok) onFaenaSelected() } }
                    )
                }
                item {
                    Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min).background(c.panel2).padding(14.dp)) {
                        Box(modifier = Modifier.width(3.dp).fillMaxHeight().background(c.ink3))
                        Text(
                            text = "Puedes cambiar de faena en cualquier momento desde el menú lateral.",
                            color = c.ink2,
                            fontFamily = PlexSansFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            modifier = Modifier.padding(start = 10.dp)
                        )
                    }
                }
            }
        }
    }

    // La tarjeta ya muestra su propio spinner chico, pero pasar de una faena a otra implica
    // recargar biblioteca/chat/dashboard enteros — este overlay evita que la transición se
    // sienta como que "no pasó nada" mientras el nuevo token/faena terminan de aplicarse.
    if (selectingFaenaId != null) {
        SignageLoadingDialog(title = "Cambiando de faena", subtitle = "Un momento...")
    }
}

@Composable
private fun FaenaSelectionCard(
    faena: Faena,
    isSelecting: Boolean,
    cacheBytes: Long,
    onClick: () -> Unit
) {
    val c = signageTokens()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(3.dp))
            .background(c.panel)
            .border(1.dp, c.line2, RoundedCornerShape(3.dp))
            .clickable(enabled = !isSelecting, onClick = onClick)
    ) {
        Box(modifier = Modifier.width(4.dp).fillMaxHeight().background(c.signal))
        Column(modifier = Modifier.weight(1f).padding(start = 14.dp, top = 18.dp, end = 16.dp, bottom = 18.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = faena.name,
                        color = c.ink,
                        fontFamily = ArchivoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        lineHeight = 25.sp
                    )
                    if (faena.location.isNotBlank()) {
                        Text(
                            text = faena.location,
                            color = c.ink2,
                            fontFamily = PlexSansFontFamily,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                }
                if (isSelecting) {
                    CircularProgressIndicator(modifier = Modifier.padding(top = 6.dp).size(18.dp), strokeWidth = 2.dp, color = c.signal)
                } else {
                    ChevronTriangle(color = c.signal, modifier = Modifier.padding(top = 8.dp))
                }
            }
            HorizontalDivider(color = c.line, modifier = Modifier.padding(top = 14.dp))
            Row(modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
                FaenaStatColumn(value = "${faena.documentCount}", label = "Documentos", modifier = Modifier.weight(1f))
                FaenaStatColumn(value = "${faena.equipmentCount}", label = "Equipos", modifier = Modifier.weight(1f))
                FaenaStatColumn(value = formatStorageAmount(cacheBytes), label = "Caché total", modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun FaenaStatColumn(value: String, label: String, modifier: Modifier = Modifier) {
    val c = signageTokens()
    Column(modifier = modifier) {
        Text(text = value, color = c.ink, fontFamily = PlexMonoFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 19.sp)
        SignageLabel(text = label, fontSize = 9.sp, modifier = Modifier.padding(top = 3.dp))
    }
}

// Triángulo apuntando a la derecha (calco del clip-path del prototipo) — no hay ícono Material
// equivalente a ese recorte exacto, se dibuja a mano con un Path de 3 puntos.
@Composable
private fun ChevronTriangle(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(width = 11.dp, height = 14.dp)) {
        val path = Path().apply {
            moveTo(0f, 0f)
            lineTo(size.width, size.height / 2f)
            lineTo(0f, size.height)
            close()
        }
        drawPath(path, color = color)
    }
}
