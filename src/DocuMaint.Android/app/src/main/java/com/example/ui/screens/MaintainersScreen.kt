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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.models.Component
import com.example.models.Equipment
import com.example.models.Category
import com.example.ui.theme.*
import com.example.viewmodels.MaintainersViewModel
import kotlinx.coroutines.launch

// Migración a "Señalética Industrial" (Fase 10) — última pantalla admin-ish pendiente. Calco del
// prototipo (FrenteAI.dc.html, pantalla sGestion, líneas 877-945): header con botón "Nuevo" +
// tabs con contador real, tarjetas con badge de código + estado, footer de acciones de borde a
// borde (mismo patrón ya usado en DocumentManagementCard, Fase 9 — reconstruido a mano en vez de
// SignageCard porque este no permite mezclar contenido con padding y footer de borde a borde).
// Los diálogos de alta/edición (EquipmentFormDialog/ComponentFormDialog/CategoryFormDialog) quedan
// en Glass por ahora — mismo criterio ya aceptado con el visor de PDF en fases anteriores.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MaintainersScreen(
    viewModel: MaintainersViewModel,
    drawerState: DrawerState,
    initialTab: Int = 0
) {
    val c = signageTokens()
    var activeTab by remember { mutableStateOf(initialTab) }
    val coroutineScope = rememberCoroutineScope()

    val equipments by viewModel.equipments.collectAsState()
    val components by viewModel.components.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val actionError by viewModel.actionError.collectAsState()
    val isSubmittingAction by viewModel.isSubmittingAction.collectAsState()

    var showAddDialog by remember { mutableStateOf(false) }
    // Ítem en edición por tipo (no-null = diálogo de edición abierto, reutiliza el mismo
    // formulario que "Agregar" pero prellenado)
    var editingEquipment by remember { mutableStateOf<Equipment?>(null) }
    var editingComponent by remember { mutableStateOf<Component?>(null) }
    var editingCategory by remember { mutableStateOf<Category?>(null) }
    // Confirmación genérica de deshabilitar/reactivar: (etiqueta, accentColor, texto de acción, acción a ejecutar)
    var confirmAction by remember { mutableStateOf<MaintainerConfirmAction?>(null) }
    val currentUser by com.example.viewmodels.SessionManager.instance.currentUser.collectAsState()
    // Crear/editar/eliminar Equipos/Componentes/Categorías está restringido a AdminDocumentos
    // en el backend ([Authorize(Roles="AdminDocumentos")] en Equipos/Componentes/CategoriasController).
    val canManageTaxonomy = currentUser?.hasRole("AdminDocumentos") == true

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
                modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp).padding(start = 6.dp, end = 14.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { coroutineScope.launch { drawerState.open() } }, modifier = Modifier.size(52.dp)) {
                    SignageMenuIcon()
                }
                Column(modifier = Modifier.weight(1f).padding(start = 4.dp)) {
                    SignageLabel(text = "Configuración de parámetros", color = c.signal, fontSize = 9.sp, lineHeight = 11.sp)
                    Text(
                        text = when (activeTab) {
                            0 -> "Equipos"
                            1 -> "Componentes"
                            else -> "Categorías"
                        },
                        color = c.ink,
                        fontFamily = ArchivoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        lineHeight = 19.sp,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                if (canManageTaxonomy) {
                    Text(
                        text = when (activeTab) {
                            0 -> "+ EQUIPO"
                            1 -> "+ COMPONENTE"
                            else -> "+ CATEGORÍA"
                        },
                        color = c.signal,
                        fontFamily = PlexMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        letterSpacing = 0.4.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(2.dp))
                            .background(c.signalSoft)
                            .border(1.dp, c.signal, RoundedCornerShape(2.dp))
                            .clickable { showAddDialog = true }
                            .padding(horizontal = 10.dp, vertical = 11.dp)
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        drawLine(color = c.line, start = Offset(0f, 0f), end = Offset(size.width, 0f), strokeWidth = 1.dp.toPx())
                    }
            ) {
                MaintainerTab(label = "Equipos", count = equipments.size, active = activeTab == 0, onClick = { activeTab = 0 }, modifier = Modifier.weight(1f))
                MaintainerTab(label = "Componentes", count = components.size, active = activeTab == 1, onClick = { activeTab = 1 }, modifier = Modifier.weight(1f))
                MaintainerTab(label = "Categorías", count = categories.size, active = activeTab == 2, onClick = { activeTab = 2 }, modifier = Modifier.weight(1f))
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
                GlassListSkeleton(itemCount = 5, actionButtonCount = 2, trailingBadge = true)
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(16.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min).background(c.panel2).padding(11.dp)) {
                        Box(modifier = Modifier.width(3.dp).fillMaxHeight().background(c.ink3))
                        Text(
                            text = when (activeTab) {
                                0 -> "Los registros no se eliminan: se dan de baja. Un equipo inactivo conserva su historial y sus documentos, pero no se puede asociar a documentos nuevos."
                                1 -> "Los registros no se eliminan: se dan de baja. Un componente inactivo conserva su historial y sus documentos, pero no se puede asociar a documentos nuevos."
                                else -> "Los registros no se eliminan: se dan de baja. Una categoría inactiva conserva su historial y sus documentos, pero no se puede asociar a documentos nuevos."
                            },
                            color = c.ink2,
                            fontFamily = PlexSansFontFamily,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            modifier = Modifier.padding(start = 10.dp)
                        )
                    }
                }
                when (activeTab) {
                    0 -> {
                        items(equipments) { eq ->
                            MaintainerRecordCard(
                                code = eq.code,
                                title = eq.name,
                                extra = eq.description.ifBlank { null },
                                statLeft = eq.location.ifBlank { "Sin ubicación" },
                                statRight = "${eq.componentCount} comp. · ${eq.documentCount} doc.",
                                isActive = eq.isActive,
                                canManage = canManageTaxonomy,
                                onEdit = { editingEquipment = eq },
                                onDisable = {
                                    confirmAction = MaintainerConfirmAction(
                                        label = "el equipo \"${eq.name}\"",
                                        activando = false,
                                        action = { onSuccess -> viewModel.deleteEquipment(eq.id, onSuccess) }
                                    )
                                },
                                onEnable = {
                                    confirmAction = MaintainerConfirmAction(
                                        label = "el equipo \"${eq.name}\"",
                                        activando = true,
                                        action = { onSuccess -> viewModel.activateEquipment(eq.id, onSuccess) }
                                    )
                                }
                            )
                        }
                    }
                    1 -> {
                        items(components) { comp ->
                            MaintainerRecordCard(
                                code = comp.code,
                                title = comp.name,
                                extra = "Equipo: ${comp.equipmentCode} — ${comp.equipmentName}",
                                statLeft = "${comp.documentCount} documento(s)",
                                statRight = null,
                                isActive = comp.isActive,
                                canManage = canManageTaxonomy,
                                onEdit = { editingComponent = comp },
                                onDisable = {
                                    confirmAction = MaintainerConfirmAction(
                                        label = "el componente \"${comp.name}\"",
                                        activando = false,
                                        action = { onSuccess -> viewModel.deleteComponent(comp.id, onSuccess) }
                                    )
                                },
                                onEnable = {
                                    confirmAction = MaintainerConfirmAction(
                                        label = "el componente \"${comp.name}\"",
                                        activando = true,
                                        action = { onSuccess -> viewModel.activateComponent(comp.id, onSuccess) }
                                    )
                                }
                            )
                        }
                    }
                    2 -> {
                        items(categories) { cat ->
                            MaintainerRecordCard(
                                code = null,
                                title = cat.name,
                                extra = cat.description.ifBlank { null },
                                statLeft = "${cat.documentCount} documento(s)",
                                statRight = null,
                                isActive = cat.isActive,
                                canManage = canManageTaxonomy,
                                onEdit = { editingCategory = cat },
                                onDisable = {
                                    confirmAction = MaintainerConfirmAction(
                                        label = "la categoría \"${cat.name}\"",
                                        activando = false,
                                        action = { onSuccess -> viewModel.deleteCategoria(cat.id, onSuccess) }
                                    )
                                },
                                onEnable = {
                                    confirmAction = MaintainerConfirmAction(
                                        label = "la categoría \"${cat.name}\"",
                                        activando = true,
                                        action = { onSuccess -> viewModel.activateCategoria(cat.id, onSuccess) }
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // ADD NEW ITEM DIALOG — el diálogo se queda abierto (con el loader de más abajo encima)
    // hasta que la operación termina con éxito; antes se cerraba al toque y la lista cambiaba
    // de golpe un instante después, sin avisar que algo se estaba guardando.
    if (showAddDialog) {
        when (activeTab) {
            0 -> EquipmentFormDialog(
                existing = null,
                onDismiss = { showAddDialog = false },
                onSave = { code, name, location ->
                    viewModel.createEquipment(code, name, location, onSuccess = { showAddDialog = false })
                }
            )
            1 -> ComponentFormDialog(
                existing = null,
                equipments = equipments,
                onDismiss = { showAddDialog = false },
                onSave = { equipmentId, code, name ->
                    viewModel.createComponent(equipmentId, code, name, onSuccess = { showAddDialog = false })
                }
            )
            2 -> CategoryFormDialog(
                existing = null,
                onDismiss = { showAddDialog = false },
                onSave = { name, description ->
                    viewModel.createCategoria(name, description, onSuccess = { showAddDialog = false })
                }
            )
        }
    }

    // EDIT DIALOGS (mismo formulario que Agregar, prellenado)
    editingEquipment?.let { eq ->
        EquipmentFormDialog(
            existing = eq,
            onDismiss = { editingEquipment = null },
            onSave = { code, name, location ->
                viewModel.updateEquipment(eq.id, code, name, location, onSuccess = { editingEquipment = null })
            }
        )
    }
    editingComponent?.let { comp ->
        ComponentFormDialog(
            existing = comp,
            equipments = equipments,
            onDismiss = { editingComponent = null },
            onSave = { _, code, name ->
                viewModel.updateComponent(comp.id, code, name, onSuccess = { editingComponent = null })
            }
        )
    }
    editingCategory?.let { cat ->
        CategoryFormDialog(
            existing = cat,
            onDismiss = { editingCategory = null },
            onSave = { name, description ->
                viewModel.updateCategoria(cat.id, name, description, onSuccess = { editingCategory = null })
            }
        )
    }

    // CONFIRMAR DESHABILITAR/REACTIVAR (genérico para Equipo/Componente/Categoría) — mismo
    // criterio: se cierra recién cuando pending.action() avisa que terminó (onSuccess), no al
    // tocar el botón.
    confirmAction?.let { pending ->
        if (pending.activando) {
            ConfirmEnableDialog(
                itemLabel = pending.label,
                onConfirm = { pending.action { confirmAction = null } },
                onDismiss = { confirmAction = null }
            )
        } else {
            ConfirmDisableDialog(
                itemLabel = pending.label,
                onConfirm = { pending.action { confirmAction = null } },
                onDismiss = { confirmAction = null }
            )
        }
    }

    // LOADING — cualquier alta/edición/baja/reactivación en curso bloquea con esto hasta que
    // termine, para que el refresco de la lista de atrás nunca se vea "de golpe".
    if (isSubmittingAction) {
        SignageLoadingDialog(title = "Guardando", subtitle = "Un momento...")
    }
}

private data class MaintainerConfirmAction(val label: String, val activando: Boolean, val action: (onSuccess: () -> Unit) -> Unit)

// internal (no private): AdminScreen.kt (Empresas/Faenas/Usuarios) también la usa —
// mismo lenguaje visual de tabs con contador.
@Composable
fun MaintainerTab(label: String, count: Int, active: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = signageTokens()
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                color = if (active) c.signal else c.ink2,
                fontFamily = PlexSansFontFamily,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                fontSize = 12.5.sp
            )
            Spacer(modifier = Modifier.width(7.dp))
            if (active) {
                Box(
                    modifier = Modifier
                        .height(17.dp)
                        .widthIn(min = 17.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(c.signal),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$count",
                        color = c.signalInk,
                        fontFamily = PlexMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 9.sp,
                        lineHeight = 9.sp,
                        modifier = Modifier.padding(horizontal = 3.dp)
                    )
                }
            } else {
                Text(text = "$count", color = c.ink3, fontFamily = PlexMonoFontFamily, fontSize = 9.sp)
            }
        }
        if (active) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(c.signal)
            )
        }
    }
}

// Tarjeta compartida por Equipos/Componentes/Categorías — código (nulo en Categorías, que no
// tiene ese campo real), estado, título, línea "extra", 1-2 stats, y footer de borde a borde con
// EDITAR/DESHABILITAR-REACTIVAR (mismo patrón que DocumentManagementCard, Fase 9).
// internal (no private): AdminScreen.kt reutiliza esta misma tarjeta para Empresas/Faenas
// (misma forma: código opcional + título + línea "extra" + 1-2 stats + footer editar/deshabilitar).
@Composable
fun MaintainerRecordCard(
    code: String?,
    title: String,
    extra: String?,
    statLeft: String,
    statRight: String?,
    isActive: Boolean,
    canManage: Boolean,
    onEdit: () -> Unit,
    onDisable: () -> Unit,
    onEnable: () -> Unit
) {
    val c = signageTokens()
    val accent = if (isActive) c.ok else c.ink3

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(3.dp))
            .background(c.panel)
            .border(1.dp, c.line2, RoundedCornerShape(3.dp))
    ) {
        Column(modifier = Modifier.padding(13.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(modifier = Modifier.weight(1f)) {
                    if (code != null) {
                        Text(
                            text = code,
                            color = c.signal,
                            fontFamily = PlexMonoFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            modifier = Modifier.border(1.dp, c.signal, RoundedCornerShape(2.dp)).padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isActive) {
                        Box(modifier = Modifier.size(8.dp).background(c.ok))
                    } else {
                        Box(modifier = Modifier.size(8.dp).border(2.dp, c.ink3))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    SignageLabel(text = if (isActive) "Activo" else "De baja", color = accent, fontSize = 9.sp, lineHeight = 11.sp)
                }
            }
            Text(
                text = title,
                color = c.ink,
                fontFamily = ArchivoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                lineHeight = 20.sp,
                modifier = Modifier.padding(top = 10.dp)
            )
            if (!extra.isNullOrBlank()) {
                Text(
                    text = extra,
                    color = c.ink2,
                    fontFamily = PlexSansFontFamily,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            HorizontalDivider(color = c.line, modifier = Modifier.padding(top = 9.dp))
            Row(modifier = Modifier.fillMaxWidth().padding(top = 9.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(text = statLeft, color = c.ink, fontFamily = PlexMonoFontFamily, fontWeight = FontWeight.Medium, fontSize = 11.sp)
                if (statRight != null) {
                    Text(text = statRight, color = c.ink3, fontFamily = PlexMonoFontFamily, fontSize = 11.sp)
                }
            }
        }

        if (canManage) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .drawBehind {
                        drawLine(color = c.line, start = Offset(0f, 0f), end = Offset(size.width, 0f), strokeWidth = 1.dp.toPx())
                    }
            ) {
                Text(
                    text = "EDITAR",
                    color = c.ink,
                    fontFamily = PlexMonoFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    letterSpacing = 0.6.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(onClick = onEdit)
                        .padding(vertical = 13.dp)
                )
                Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(c.line))
                Text(
                    text = if (isActive) "DESHABILITAR" else "REACTIVAR",
                    color = if (isActive) c.ink2 else c.ok,
                    fontFamily = PlexMonoFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    letterSpacing = 0.6.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(onClick = if (isActive) onDisable else onEnable)
                        .padding(vertical = 13.dp)
                )
            }
        }
    }
}

// --- DIÁLOGOS DE ALTA/EDICIÓN --- (Señalética Industrial, Fase 11)

// internal (no private): AdminScreen.kt reutiliza el mismo título/botones de formulario.
@Composable
fun MaintainerFormTitle(text: String) {
    val c = signageTokens()
    Text(
        text = text,
        color = c.ink,
        fontFamily = ArchivoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
        modifier = Modifier.padding(bottom = 18.dp)
    )
}

@Composable
fun MaintainerFormButtons(
    confirmText: String,
    isValid: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 22.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SignageButton(
            text = "Cancelar",
            onClick = onDismiss,
            variant = SignageButtonVariant.Secondary,
            modifier = Modifier.weight(1f).heightIn(min = 56.dp)
        )
        SignageButton(
            text = confirmText,
            onClick = onConfirm,
            enabled = isValid,
            modifier = Modifier.weight(1f).heightIn(min = 56.dp)
        )
    }
}

@Composable
fun EquipmentFormDialog(
    existing: Equipment?,
    onDismiss: () -> Unit,
    onSave: (code: String, name: String, location: String?) -> Unit
) {
    var code by remember { mutableStateOf(existing?.code ?: "") }
    var name by remember { mutableStateOf(existing?.name ?: "") }
    val isValid = code.isNotBlank() && name.isNotBlank()

    SignageFormDialogContainer(onDismissRequest = onDismiss) {
        MaintainerFormTitle(if (existing == null) "Registrar nuevo equipo" else "Editar equipo")

        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            SignageTextField(value = code, onValueChange = { code = it }, label = "Código", placeholder = "ej: CMN-930E")
            SignageTextField(value = name, onValueChange = { name = it }, label = "Nombre del equipo", placeholder = "ej: Camión Electrónico 930E")
        }

        MaintainerFormButtons(
            confirmText = if (existing == null) "Registrar" else "Guardar",
            isValid = isValid,
            onDismiss = onDismiss,
            onConfirm = { onSave(code, name, existing?.location) }
        )
    }
}

@Composable
fun ComponentFormDialog(
    existing: Component?,
    equipments: List<Equipment>,
    onDismiss: () -> Unit,
    onSave: (equipmentId: String, code: String, name: String) -> Unit
) {
    val c = signageTokens()
    var code by remember { mutableStateOf(existing?.code ?: "") }
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var selectedEquipment by remember {
        mutableStateOf(equipments.firstOrNull { it.id == existing?.equipmentId })
    }
    var showEquipmentMenu by remember { mutableStateOf(false) }
    val isValid = code.isNotBlank() && name.isNotBlank() && (existing != null || selectedEquipment != null)

    SignageFormDialogContainer(onDismissRequest = onDismiss) {
        MaintainerFormTitle(if (existing == null) "Registrar nuevo componente" else "Editar componente")

        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Column {
                SignageLabel(text = "Equipo")
                Spacer(modifier = Modifier.height(8.dp))
                if (existing != null) {
                    // El backend no permite reasignar el equipo de un componente ya existente.
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 64.dp)
                            .border(1.dp, c.line2, RoundedCornerShape(3.dp))
                            .background(c.panel2, RoundedCornerShape(3.dp))
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = "${existing.equipmentCode} — ${existing.equipmentName}",
                            color = c.ink2,
                            fontFamily = PlexSansFontFamily,
                            fontSize = 15.sp
                        )
                    }
                } else {
                    SignageFilterChip(
                        label = "",
                        value = selectedEquipment?.let { "${it.code} — ${it.name}" },
                        placeholder = "Selecciona un equipo",
                        onClick = { showEquipmentMenu = true },
                        minHeight = 64.dp,
                        valueFontSize = 15.sp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        DropdownMenu(expanded = showEquipmentMenu, onDismissRequest = { showEquipmentMenu = false }, modifier = Modifier.background(c.panel)) {
                            equipments.forEach { eq ->
                                DropdownMenuItem(
                                    text = { Text("${eq.code} — ${eq.name}", color = c.ink, fontFamily = PlexSansFontFamily) },
                                    onClick = { selectedEquipment = eq; showEquipmentMenu = false }
                                )
                            }
                        }
                    }
                }
            }
            SignageTextField(value = code, onValueChange = { code = it }, label = "Código", placeholder = "ej: CMP-AZ")
            SignageTextField(value = name, onValueChange = { name = it }, label = "Nombre del componente", placeholder = "ej: Blower AZ")
        }

        MaintainerFormButtons(
            confirmText = if (existing == null) "Registrar" else "Guardar",
            isValid = isValid,
            onDismiss = onDismiss,
            onConfirm = { onSave(selectedEquipment?.id ?: existing?.equipmentId ?: "", code, name) }
        )
    }
}

@Composable
fun CategoryFormDialog(
    existing: Category?,
    onDismiss: () -> Unit,
    onSave: (name: String, description: String?) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    val isValid = name.isNotBlank()

    SignageFormDialogContainer(onDismissRequest = onDismiss) {
        MaintainerFormTitle(if (existing == null) "Registrar nueva categoría" else "Editar categoría")

        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            SignageTextField(value = name, onValueChange = { name = it }, label = "Nombre", placeholder = "ej: Manual de Operación")
            SignageTextField(value = description, onValueChange = { description = it }, label = "Descripción (opcional)", placeholder = "ej: Documentación de operación estándar")
        }

        MaintainerFormButtons(
            confirmText = if (existing == null) "Registrar" else "Guardar",
            isValid = isValid,
            onDismiss = onDismiss,
            onConfirm = { onSave(name, description.ifBlank { null }) }
        )
    }
}

@Composable
fun ConfirmDisableDialog(
    itemLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = signageTokens()
    SignageAlertDialog(
        title = "¿Deshabilitar $itemLabel?",
        message = "Dejará de aparecer en los listados y selectores para nuevos documentos, pero podrás volver a habilitarlo cuando quieras.",
        onDismissRequest = onDismiss,
        accentColor = c.bad,
        dismissText = "Cancelar",
        confirmText = "Deshabilitar",
        onConfirm = onConfirm
    )
}

@Composable
fun ConfirmEnableDialog(
    itemLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = signageTokens()
    SignageAlertDialog(
        title = "¿Reactivar $itemLabel?",
        message = "Volverá a aparecer en los listados y selectores, y podrá asociarse a nuevos documentos.",
        onDismissRequest = onDismiss,
        accentColor = c.ok,
        dismissText = "Cancelar",
        confirmText = "Reactivar",
        onConfirm = onConfirm
    )
}
