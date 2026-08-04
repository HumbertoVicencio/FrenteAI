package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.DrawerState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.models.AiQueryStat
import com.example.models.Document
import com.example.models.ManualUsageStat
import com.example.ui.theme.*
import com.example.viewmodels.DashboardUiState
import com.example.viewmodels.DataViewModel
import com.example.viewmodels.SessionManager
import kotlinx.coroutines.launch

// Migración a "Señalética Industrial" (Fase 7) — calco del panel administrativo del
// prototipo (FrenteAI.dc.html líneas 702-875). Reemplaza por completo a
// DashboardSuccessContent (Glass) en DashboardScreen.kt. Todos los datos son reales:
// KPIs/cobertura/documentación reciente vienen de DashboardUiState.Success (ya real
// antes de esta fase); "Manuales más consultados"/"Consultas de técnicos" son nuevos,
// alimentados por QnaQueryLog (ver DataViewModel.loadStats) — antes no existían porque
// no había ningún registro real de preguntas del chat.
@Composable
fun AdminDashboardScreen(
    state: DashboardUiState.Success,
    dataViewModel: DataViewModel,
    drawerState: DrawerState,
    onLibraryClick: () -> Unit,
    onValidationsClick: () -> Unit,
    onAskAboutDoc: (Document) -> Unit,
    onProfileClick: () -> Unit
) {
    val c = signageTokens()
    val coroutineScope = rememberCoroutineScope()
    val currentUser by SessionManager.instance.currentUser.collectAsState()
    var selectedTab by remember { mutableStateOf(0) } // 0 = Resumen General, 1 = Análisis IA y Manuales

    val initials = remember(currentUser) {
        (currentUser?.name ?: "")
            .split(" ")
            .filter { it.isNotEmpty() }
            .take(2)
            .map { it.first().uppercase() }
            .joinToString("")
            .ifEmpty { "?" }
    }
    val rolEnLaApp = remember(currentUser) {
        val raw = currentUser?.sites?.firstOrNull()?.rol ?: currentUser?.role ?: ""
        roleDisplayName(raw)
    }
    val faenaNombre = currentUser?.sites?.firstOrNull()?.nombre

    Column(modifier = Modifier.fillMaxSize().background(c.bg)) {
        // HEADER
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
                    Text(
                        text = "PANEL ADMINISTRATIVO",
                        color = c.signal,
                        fontFamily = PlexMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 9.sp,
                        lineHeight = 11.sp,
                        letterSpacing = 1.6.sp
                    )
                    Text(
                        text = "Bienvenido, ${firstNameOf(currentUser)}",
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
                        .size(34.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(c.panel2)
                        .border(1.dp, c.line2, RoundedCornerShape(2.dp))
                        .clickable(onClick = onProfileClick),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = initials, color = c.ink, fontFamily = PlexMonoFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
                }
            }
            Text(
                text = listOfNotNull(rolEnLaApp.uppercase(), faenaNombre?.uppercase()).joinToString(" · "),
                color = c.ink3,
                fontFamily = PlexMonoFontFamily,
                fontSize = 10.sp,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(start = 14.dp, bottom = 10.dp)
            )
            Row(modifier = Modifier.fillMaxWidth().drawBehind {
                drawLine(color = c.line, start = Offset(0f, 0f), end = Offset(size.width, 0f), strokeWidth = 1.dp.toPx())
            }) {
                AdminTabButton(label = "Resumen General", selected = selectedTab == 0, modifier = Modifier.weight(1f)) { selectedTab = 0 }
                AdminTabButton(label = "Análisis IA y Manuales", selected = selectedTab == 1, modifier = Modifier.weight(1f)) { selectedTab = 1 }
            }
        }

        if (selectedTab == 0) {
            AdminResumenTab(state = state, onLibraryClick = onLibraryClick, onValidationsClick = onValidationsClick, onAskAboutDoc = onAskAboutDoc)
        } else {
            AdminAnalisisTab(dataViewModel = dataViewModel)
        }
    }
}

@Composable
private fun AdminTabButton(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = signageTokens()
    Box(
        modifier = modifier
            .heightIn(min = 50.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Box(modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(3.dp).background(c.signal))
        }
        Text(
            text = label,
            color = if (selected) c.signal else c.ink2,
            fontFamily = PlexSansFontFamily,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            fontSize = 13.sp,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun AdminResumenTab(
    state: DashboardUiState.Success,
    onLibraryClick: () -> Unit,
    onValidationsClick: () -> Unit,
    onAskAboutDoc: (Document) -> Unit
) {
    val c = signageTokens()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 24.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AdminKpiCard(
                    label = "MANUALES IA",
                    value = "${state.documentsCount}",
                    subtitle = "documentos cargados",
                    accentColor = c.ai,
                    modifier = Modifier.weight(1f)
                )
                AdminKpiCard(
                    label = "EQUIPOS EN FAENA",
                    value = "${state.equipmentsCount}",
                    subtitle = "modelos monitoreados",
                    accentColor = c.ink2,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
        }

        item {
            AdminValidacionesCriticasCard(pendingCount = state.pendingValidationsCount, onClick = onValidationsClick)
            Spacer(modifier = Modifier.height(16.dp))
        }

        item {
            AdminCoberturaDocumentalCard(state = state)
            Spacer(modifier = Modifier.height(20.dp))
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SignageLabel(text = "Documentación reciente aprobada", fontSize = 9.sp)
                Text(
                    text = "BIBLIOTECA",
                    color = c.signal,
                    fontFamily = PlexMonoFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 10.sp,
                    modifier = Modifier.clickable(onClick = onLibraryClick)
                )
            }
            Spacer(modifier = Modifier.height(9.dp))
        }

        if (state.recentDocuments.isEmpty()) {
            item {
                Text(
                    text = "Aún no hay documentos aprobados en esta faena.",
                    color = c.ink3,
                    fontFamily = PlexSansFontFamily,
                    fontSize = 12.sp
                )
            }
        } else {
            item {
                SignageGroupedCard(itemCount = state.recentDocuments.size) { index ->
                    AdminRecentDocRow(doc = state.recentDocuments[index], onClick = { onAskAboutDoc(state.recentDocuments[index]) })
                }
            }
        }
    }
}

@Composable
private fun AdminKpiCard(label: String, value: String, subtitle: String, accentColor: Color, modifier: Modifier = Modifier) {
    val c = signageTokens()
    Column(
        modifier = modifier
            .background(c.panel)
            .border(1.dp, c.line2)
            .drawBehind {
                drawLine(color = accentColor, start = Offset(0f, 1.5f.dp.toPx()), end = Offset(size.width, 1.5f.dp.toPx()), strokeWidth = 3.dp.toPx())
            }
            .padding(13.dp, 14.dp, 12.dp, 13.dp)
    ) {
        SignageLabel(text = label, fontSize = 9.sp)
        Text(
            text = value,
            color = c.ink,
            fontFamily = ArchivoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 34.sp,
            lineHeight = 38.sp,
            modifier = Modifier.padding(top = 8.dp)
        )
        Text(
            text = subtitle,
            color = c.ink2,
            fontFamily = PlexSansFontFamily,
            fontSize = 11.5.sp,
            lineHeight = 15.sp,
            modifier = Modifier.padding(top = 5.dp)
        )
    }
}

@Composable
private fun AdminValidacionesCriticasCard(pendingCount: Int, onClick: () -> Unit) {
    val c = signageTokens()
    val colaHay = pendingCount > 0
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .background(c.panel)
            .border(2.dp, c.signal)
            .then(if (colaHay) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        SignageHazardStripe(color = c.signal, modifier = Modifier.width(8.dp).fillMaxHeight())
        Column(modifier = Modifier.weight(1f).padding(13.dp, 14.dp, 13.dp, 13.dp)) {
            SignageLabel(text = "Validaciones críticas", color = c.signal, fontSize = 9.sp)
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(11.dp), modifier = Modifier.padding(top = 9.dp)) {
                Text(text = "$pendingCount", color = c.ink, fontFamily = ArchivoFontFamily, fontWeight = FontWeight.Bold, fontSize = 40.sp, lineHeight = 40.sp)
                Text(
                    text = "documentos pendientes de firma\ny verificación de seguridad",
                    color = c.ink2,
                    fontFamily = PlexSansFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }
            if (colaHay) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 13.dp)
                        .heightIn(min = 52.dp)
                        .background(c.signal),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "IR A VALIDACIONES",
                        color = c.signalInk,
                        fontFamily = ArchivoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        letterSpacing = 1.sp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = c.signalInk, modifier = Modifier.size(14.dp))
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 12.dp)) {
                    Box(modifier = Modifier.size(8.dp).background(c.ok))
                    Text(
                        text = "  NADA BLOQUEANDO TERRENO",
                        color = c.ok,
                        fontFamily = PlexMonoFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 11.sp,
                        letterSpacing = 0.5.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminCoberturaDocumentalCard(state: DashboardUiState.Success) {
    val c = signageTokens()
    val totalEquipments = state.equipments.size
    Column(
        modifier = Modifier.fillMaxWidth().background(c.panel).border(1.dp, c.line2).padding(13.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
            SignageLabel(text = "Cobertura documental", fontSize = 9.sp)
            Text(text = "${state.coveragePercent}%", color = c.ink, fontFamily = ArchivoFontFamily, fontWeight = FontWeight.Bold, fontSize = 26.sp)
        }
        Box(modifier = Modifier.fillMaxWidth().padding(top = 10.dp).height(12.dp).background(c.panel2)) {
            Box(modifier = Modifier.fillMaxWidth(state.coveragePercent / 100f).fillMaxHeight().background(c.signal))
        }
        Text(
            text = if (totalEquipments == 0) "Sin equipos registrados en la faena."
                else "${totalEquipments - state.equipmentsWithoutManual.size} de $totalEquipments equipos cuentan con manual aprobado.",
            color = c.ink2,
            fontFamily = PlexSansFontFamily,
            fontSize = 12.sp,
            modifier = Modifier.padding(top = 8.dp)
        )

        if (state.equipmentsWithoutManual.isNotEmpty()) {
            Column(modifier = Modifier.padding(top = 13.dp)) {
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.line))
                SignageLabel(text = "Sin documentación", fontSize = 9.sp, modifier = Modifier.padding(top = 11.dp, bottom = 8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    state.equipmentsWithoutManual.take(4).forEach { eq ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = eq.code,
                                color = c.ink2,
                                fontFamily = PlexMonoFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.sp,
                                modifier = Modifier.border(1.dp, c.line2, RoundedCornerShape(2.dp)).padding(horizontal = 5.dp, vertical = 3.dp)
                            )
                            Text(
                                text = eq.name,
                                color = c.ink,
                                fontFamily = PlexSansFontFamily,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Box(modifier = Modifier.size(9.dp).border(2.dp, c.warn))
                        }
                    }
                    if (state.equipmentsWithoutManual.size > 4) {
                        Text(
                            text = "+${state.equipmentsWithoutManual.size - 4} más sin documentación",
                            color = c.ink3,
                            fontFamily = PlexSansFontFamily,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminRecentDocRow(doc: Document, onClick: () -> Unit) {
    val c = signageTokens()
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = doc.code,
            color = c.ink2,
            fontFamily = PlexMonoFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.sp,
            modifier = Modifier.border(1.dp, c.line2, RoundedCornerShape(2.dp)).padding(horizontal = 5.dp, vertical = 3.dp)
        )
        Text(
            text = doc.title,
            color = c.ink,
            fontFamily = PlexSansFontFamily,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            modifier = Modifier.weight(1f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(text = doc.status, color = c.ok, fontFamily = PlexMonoFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 10.sp)
    }
}

@Composable
private fun AdminAnalisisTab(dataViewModel: DataViewModel) {
    val c = signageTokens()
    val timeframe by dataViewModel.timeframe.collectAsState()
    val manualStats by dataViewModel.manualUsageStats.collectAsState()
    val queryStats by dataViewModel.aiQueryStats.collectAsState()
    val topConsulted by dataViewModel.topConsultedManuals.collectAsState()
    val queryVolume by dataViewModel.queryVolumeStats.collectAsState()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 24.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth().border(1.dp, c.line2, RoundedCornerShape(2.dp))) {
                listOf("Semanal", "Mensual", "Anual").forEachIndexed { index, tf ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 46.dp)
                            .then(if (index > 0) Modifier.border(androidx.compose.foundation.BorderStroke(1.dp, c.line)) else Modifier)
                            .clickable { dataViewModel.setTimeframe(tf) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tf,
                            color = if (timeframe == tf) c.signal else c.ink2,
                            fontFamily = PlexMonoFontFamily,
                            fontWeight = if (timeframe == tf) FontWeight.SemiBold else FontWeight.Normal,
                            fontSize = 12.sp
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }

        item {
            Column(modifier = Modifier.fillMaxWidth().background(c.panel).border(1.dp, c.line2).padding(13.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    SignageLabel(text = "Documentos aprobados", fontSize = 9.sp)
                    Text(text = "${queryStats.sumOf { it.queryCount }}", color = c.ink, fontFamily = ArchivoFontFamily, fontWeight = FontWeight.Bold, fontSize = 22.sp)
                }
                Spacer(modifier = Modifier.height(10.dp))
                SignageLineChart(stats = queryStats)
            }
            Spacer(modifier = Modifier.height(20.dp))
        }

        item {
            SignageLabel(text = "Documentos por categoría", fontSize = 9.sp, modifier = Modifier.padding(bottom = 10.dp))
            Column(modifier = Modifier.fillMaxWidth().background(c.panel).border(1.dp, c.line2).padding(13.dp)) {
                SignageStatBarList(stats = manualStats, barColor = c.ai, unitLabel = "documento(s)")
            }
            Spacer(modifier = Modifier.height(20.dp))
        }

        item {
            SignageLabel(text = "Manuales más consultados por la IA", fontSize = 9.sp, modifier = Modifier.padding(bottom = 10.dp))
            Column(modifier = Modifier.fillMaxWidth().background(c.panel).border(1.dp, c.line2).padding(13.dp)) {
                if (topConsulted.isEmpty()) {
                    Text(
                        text = "Aún no hay consultas registradas que citen manuales.",
                        color = c.ink3,
                        fontFamily = PlexSansFontFamily,
                        fontSize = 12.sp
                    )
                } else {
                    SignageStatBarList(stats = topConsulted, barColor = c.signal, unitLabel = "cita(s)")
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(c.panel)
                    .border(1.dp, c.line2)
                    .drawBehind {
                        drawLine(color = c.ai, start = Offset(1.5f.dp.toPx(), 0f), end = Offset(1.5f.dp.toPx(), size.height), strokeWidth = 3.dp.toPx())
                    }
                    .padding(15.dp, 13.dp, 13.dp, 13.dp)
            ) {
                Column {
                    SignageLabel(text = "Consultas de técnicos en el período", fontSize = 9.sp)
                    Text(
                        text = "${queryVolume.totalQueries}",
                        color = c.ink,
                        fontFamily = ArchivoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 34.sp,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    Text(
                        text = if (queryVolume.totalQueries > 0)
                            "El ${queryVolume.resolutionRatePercent}% de las consultas se resolvió citando un manual; el resto quedó sin respuesta por falta de documentación."
                        else "Aún no se han hecho consultas al Asistente IA en este período.",
                        color = c.ink2,
                        fontFamily = PlexSansFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                }
            }
        }
    }
}

/** Barra de progreso reutilizada tanto para "Documentos por Categoría" como para
 * "Manuales más consultados por la IA" — mismo shape de dato (ManualUsageStat),
 * distinto color/etiqueta de unidad. */
@Composable
private fun SignageStatBarList(stats: List<ManualUsageStat>, barColor: Color, unitLabel: String) {
    val c = signageTokens()
    Column(verticalArrangement = Arrangement.spacedBy(13.dp)) {
        stats.forEach { stat ->
            Column {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        text = stat.docTitle,
                        color = c.ink,
                        fontFamily = PlexSansFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(text = "${stat.queryCount}", color = c.ink2, fontFamily = PlexMonoFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
                }
                Box(modifier = Modifier.fillMaxWidth().padding(top = 6.dp).height(9.dp).background(c.panel2)) {
                    Box(modifier = Modifier.fillMaxWidth(stat.percentage).fillMaxHeight().background(barColor))
                }
                Text(
                    text = "${(stat.percentage * 100).toInt()}% · $unitLabel",
                    color = c.ink3,
                    fontFamily = PlexMonoFontFamily,
                    fontSize = 10.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

/** Línea + área de acento, calco visual del gráfico del prototipo (SVG polygon+polyline)
 * pero dibujado con Canvas — mismos datos reales que ya usaba GlassLineChart. */
@Composable
private fun SignageLineChart(stats: List<AiQueryStat>) {
    val c = signageTokens()
    if (stats.isEmpty()) {
        Text(text = "No hay datos en este período.", color = c.ink3, fontFamily = PlexSansFontFamily, fontSize = 12.sp)
        return
    }
    val maxVal = (stats.maxOfOrNull { it.queryCount } ?: 0).coerceAtLeast(1)

    Column {
        Canvas(modifier = Modifier.fillMaxWidth().height(112.dp)) {
            val chartHeight = size.height
            val chartWidth = size.width

            val gridYs = listOf(0f, chartHeight * 0.5f, chartHeight)
            gridYs.forEach { y ->
                drawLine(color = c.line, start = Offset(0f, y), end = Offset(chartWidth, y), strokeWidth = 1.dp.toPx())
            }

            val points = stats.mapIndexed { index, stat ->
                val xRatio = if (stats.size > 1) index.toFloat() / (stats.size - 1) else 0.5f
                val yRatio = stat.queryCount.toFloat() / maxVal
                Offset(xRatio * chartWidth, chartHeight * (1f - yRatio))
            }

            if (points.size > 1) {
                val fillPath = Path().apply {
                    moveTo(points.first().x, chartHeight)
                    points.forEach { lineTo(it.x, it.y) }
                    lineTo(points.last().x, chartHeight)
                    close()
                }
                drawPath(path = fillPath, brush = Brush.verticalGradient(listOf(c.signalSoft, c.signalSoft.copy(alpha = 0f)), startY = 0f, endY = chartHeight))

                val strokePath = Path().apply {
                    moveTo(points.first().x, points.first().y)
                    for (i in 1 until points.size) lineTo(points[i].x, points[i].y)
                }
                drawPath(path = strokePath, color = c.signal, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }

            points.lastOrNull()?.let { drawCircle(color = c.signal, radius = 4.5.dp.toPx(), center = it) }
        }
        Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            stats.forEach { stat ->
                Text(text = stat.dayOfWeek, color = c.ink3, fontFamily = PlexMonoFontFamily, fontSize = 9.sp, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            }
        }
        Box(modifier = Modifier.fillMaxWidth().padding(top = 10.dp).drawBehind {
            drawLine(color = c.line, start = Offset(0f, 0f), end = Offset(size.width, 0f), strokeWidth = 1.dp.toPx())
        }.padding(top = 10.dp)) {
            Text(text = "MÁXIMO EN EL PERÍODO: $maxVal / DÍA", color = c.ink3, fontFamily = PlexMonoFontFamily, fontSize = 11.sp)
        }
    }
}
