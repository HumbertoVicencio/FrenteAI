package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.example.models.AdminUser
import com.example.models.Empresa
import com.example.models.Faena
import com.example.ui.theme.*
import com.example.viewmodels.AdminViewModel
import com.example.viewmodels.SessionManager
import kotlinx.coroutines.launch

// Migración a "Señalética Industrial" (última pantalla admin-ish pendiente). No existe un
// mock de esta pantalla en el prototipo (es una feature que nació directo en el código), así
// que se sigue el mismo lenguaje visual ya establecido en MaintainersScreen.kt (tabs con
// contador, tarjetas con footer de borde a borde, SignageFormDialogContainer) en vez de calcar
// un HTML — reutiliza varios composables de allá (MaintainerTab/MaintainerRecordCard/
// MaintainerFormTitle/MaintainerFormButtons) para no duplicar el mismo patrón dos veces.

private val ROLE_OPTIONS = listOf(
    "Administrador de Empresa" to 2,
    "Administrador de Documentos" to 3,
    "Validador de Documentos" to 4,
    "Técnico de Mantenimiento" to 5,
    "Visualizador de Documentos" to 6
)

// El backend devuelve el rol de cada asignación como el nombre literal del enum (ej.
// "Tecnico", no la etiqueta en español de ROLE_OPTIONS) — necesario para poder "traducirlo"
// de vuelta a un entero al quitar una asignación específica (el endpoint lo pide por query).
private val ROLE_NAME_TO_VALUE = mapOf(
    "SysAdmin" to 1,
    "AdminEmpresa" to 2,
    "AdminDocumentos" to 3,
    "ValidadorDocumentos" to 4,
    "Tecnico" to 5,
    "VisualizadorDocumento" to 6
)

@Composable
fun AdminScreen(
    viewModel: AdminViewModel,
    drawerState: DrawerState
) {
    val c = signageTokens()
    val coroutineScope = rememberCoroutineScope()

    val empresas by viewModel.empresas.collectAsState()
    val faenas by viewModel.faenas.collectAsState()
    val usuarios by viewModel.usuarios.collectAsState()
    val selectedEmpresaId by viewModel.selectedEmpresaId.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val actionError by viewModel.actionError.collectAsState()
    val isSubmittingAction by viewModel.isSubmittingAction.collectAsState()
    val currentUser by SessionManager.instance.currentUser.collectAsState()
    val isSysAdmin = currentUser?.hasRole("SysAdmin") == true

    // "Empresas" solo lo ve SysAdmin — AdminEmpresa puede crear/editar Faenas y Usuarios de su
    // propia empresa, pero no gestionar empresas (eso es exclusivo de SysAdmin, tanto acá como
    // en el backend: EmpresasController es [Authorize(Roles="SysAdmin")]).
    val tabTitles = if (isSysAdmin) listOf("Empresas", "Faenas", "Usuarios") else listOf("Faenas", "Usuarios")
    var activeTab by remember { mutableStateOf(0) }
    LaunchedEffect(isSysAdmin) {
        if (activeTab >= tabTitles.size) activeTab = 0
    }
    val activeTabTitle = tabTitles.getOrElse(activeTab) { tabTitles.first() }

    var showAddDialog by remember { mutableStateOf(false) }
    var editingEmpresa by remember { mutableStateOf<Empresa?>(null) }
    var editingFaena by remember { mutableStateOf<Faena?>(null) }
    var editingUsuario by remember { mutableStateOf<AdminUser?>(null) }
    var disableConfirm by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }

    val selectedEmpresa = empresas.firstOrNull { it.id == selectedEmpresaId }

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
                    SignageLabel(
                        text = when (activeTabTitle) {
                            "Empresas" -> "Empresas del sistema"
                            else -> selectedEmpresa?.name ?: "Selecciona una empresa"
                        },
                        color = c.signal,
                        fontSize = 9.sp,
                        lineHeight = 11.sp
                    )
                    Text(
                        text = "Administración",
                        color = c.ink,
                        fontFamily = ArchivoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        lineHeight = 19.sp,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                val canAdd = when (activeTabTitle) {
                    "Empresas" -> true
                    "Faenas" -> selectedEmpresaId != null
                    else -> selectedEmpresaId != null && faenas.isNotEmpty()
                }
                if (canAdd) {
                    Text(
                        text = when (activeTabTitle) {
                            "Empresas" -> "+ EMPRESA"
                            "Faenas" -> "+ FAENA"
                            else -> "+ USUARIO"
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
                tabTitles.forEachIndexed { index, title ->
                    val count = when (title) {
                        "Empresas" -> empresas.size
                        "Faenas" -> faenas.size
                        else -> usuarios.size
                    }
                    MaintainerTab(label = title, count = count, active = activeTab == index, onClick = { activeTab = index }, modifier = Modifier.weight(1f))
                }
            }
        }

        // SELECTOR DE EMPRESA (solo SysAdmin, solo en Faenas/Usuarios — AdminEmpresa queda
        // fijo en la suya, no necesita elegir)
        if (isSysAdmin && activeTabTitle != "Empresas") {
            var showEmpresaMenu by remember { mutableStateOf(false) }
            Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                SignageFilterChip(
                    label = "Empresa",
                    value = selectedEmpresa?.name,
                    placeholder = "Selecciona una empresa",
                    onClick = { showEmpresaMenu = true },
                    minHeight = 52.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    DropdownMenu(expanded = showEmpresaMenu, onDismissRequest = { showEmpresaMenu = false }, modifier = Modifier.background(c.panel)) {
                        empresas.forEach { emp ->
                            DropdownMenuItem(
                                text = { Text(emp.name, color = c.ink, fontFamily = PlexSansFontFamily) },
                                onClick = { viewModel.selectEmpresa(emp.id); showEmpresaMenu = false }
                            )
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
                when (activeTabTitle) {
                    "Empresas" -> {
                        if (empresas.isEmpty()) {
                            item { AdminEmptyStateText("No hay empresas registradas.") }
                        }
                        items(empresas) { item ->
                            MaintainerRecordCard(
                                code = null,
                                title = item.name,
                                extra = "RUT: ${item.rut}",
                                statLeft = "${item.siteCount} faena(s) · ${item.userCount} usuario(s)",
                                statRight = null,
                                isActive = item.isActive,
                                canManage = true,
                                onEdit = { editingEmpresa = item },
                                onDisable = { disableConfirm = "la empresa \"${item.name}\"" to { viewModel.deactivateEmpresa(item.id) } },
                                onEnable = { viewModel.activateEmpresa(item.id) }
                            )
                        }
                    }
                    "Faenas" -> {
                        if (selectedEmpresaId == null) {
                            item { AdminEmptyStateText("Selecciona una empresa para ver sus faenas.") }
                        } else if (faenas.isEmpty()) {
                            item { AdminEmptyStateText("Esta empresa no tiene faenas registradas.") }
                        }
                        items(faenas) { item ->
                            MaintainerRecordCard(
                                code = null,
                                title = item.name,
                                extra = item.location.ifBlank { "Sin ubicación" },
                                statLeft = "${item.equipmentCount} equipo(s) · ${item.documentCount} documento(s)",
                                statRight = null,
                                isActive = item.isActive,
                                canManage = true,
                                onEdit = { editingFaena = item },
                                onDisable = { disableConfirm = "la faena \"${item.name}\"" to { viewModel.deactivateFaena(item.id) } },
                                onEnable = { viewModel.activateFaena(item.id) }
                            )
                        }
                    }
                    else -> {
                        if (selectedEmpresaId == null) {
                            item { AdminEmptyStateText("Selecciona una empresa para ver sus usuarios.") }
                        } else if (usuarios.isEmpty()) {
                            item { AdminEmptyStateText("Esta empresa no tiene usuarios registrados.") }
                        }
                        items(usuarios) { item ->
                            AdminUsuarioCard(
                                item = item,
                                onEdit = { editingUsuario = item },
                                onDisable = { disableConfirm = "el usuario \"${item.fullName}\"" to { viewModel.deactivateUsuario(item.id) } },
                                onEnable = { viewModel.activateUsuario(item.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    // DIÁLOGOS DE AGREGAR
    if (showAddDialog) {
        when (activeTabTitle) {
            "Empresas" -> EmpresaFormDialog(
                existing = null,
                onDismiss = { showAddDialog = false },
                onSave = { name, rut ->
                    viewModel.createEmpresa(name, rut, onSuccess = { showAddDialog = false })
                }
            )
            "Faenas" -> FaenaFormDialog(
                existing = null,
                onDismiss = { showAddDialog = false },
                onSave = { name, location ->
                    viewModel.createFaena(name, location, onSuccess = { showAddDialog = false })
                }
            )
            else -> InvitarUsuarioDialog(
                faenas = faenas,
                onDismiss = { showAddDialog = false },
                onInvite = { email, fullName, faenaId, roles, onError ->
                    viewModel.invitarUsuario(
                        email = email,
                        fullName = fullName,
                        faenaId = faenaId,
                        roles = roles,
                        onComplete = { showAddDialog = false },
                        onError = onError
                    )
                }
            )
        }
    }

    // DIÁLOGOS DE EDITAR
    editingEmpresa?.let { emp ->
        EmpresaFormDialog(
            existing = emp,
            onDismiss = { editingEmpresa = null },
            onSave = { name, rut ->
                viewModel.updateEmpresa(emp.id, name, rut, onSuccess = { editingEmpresa = null })
            }
        )
    }
    editingFaena?.let { faena ->
        FaenaFormDialog(
            existing = faena,
            onDismiss = { editingFaena = null },
            onSave = { name, location ->
                viewModel.updateFaena(faena.id, name, location, onSuccess = { editingFaena = null })
            }
        )
    }
    editingUsuario?.let { snapshot ->
        // Se refresca contra la lista viva (no el snapshot original) para que el diálogo
        // muestre de inmediato el efecto de cada acción sin tener que cerrarlo y reabrirlo.
        val liveUsuario = usuarios.firstOrNull { it.id == snapshot.id } ?: snapshot
        EditarUsuarioDialog(
            usuario = liveUsuario,
            faenas = faenas,
            onDismiss = { editingUsuario = null },
            onAssignFaena = { faenaId, role, onError ->
                viewModel.assignFaenaToUsuario(liveUsuario.id, faenaId, role, onError)
            },
            onRemoveFaena = { faenaId, roleName ->
                ROLE_NAME_TO_VALUE[roleName]?.let { roleValue ->
                    viewModel.removeFaenaFromUsuario(liveUsuario.id, faenaId, roleValue)
                }
            },
            onChangeRole = { role, onError ->
                viewModel.changeCompanyRole(liveUsuario.id, role, onError)
            }
        )
    }

    // CONFIRMAR DESHABILITAR
    disableConfirm?.let { (label, onConfirmAction) ->
        ConfirmDisableDialog(
            itemLabel = label,
            onConfirm = {
                onConfirmAction()
                disableConfirm = null
            },
            onDismiss = { disableConfirm = null }
        )
    }

    // LOADING — mismo criterio que MaintainersScreen/SignageValidationsScreen: cualquier
    // alta/edición/baja/reactivación de Empresa, Faena o Usuario bloquea con esto hasta
    // terminar, para que la lista de atrás nunca cambie "de golpe" sin avisar.
    if (isSubmittingAction) {
        SignageLoadingDialog(title = "Guardando", subtitle = "Un momento...")
    }
}

@Composable
private fun AdminEmptyStateText(text: String) {
    val c = signageTokens()
    Box(
        modifier = Modifier.fillMaxWidth().padding(top = 40.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text = text, color = c.ink3, fontFamily = PlexSansFontFamily, fontSize = 13.sp, textAlign = TextAlign.Center)
    }
}

// Misma forma que MaintainerRecordCard (código/título/extra/footer editar-deshabilitar) pero
// con contenido propio en el cuerpo: badge de rol de empresa + lista de faenas asignadas, en
// vez de 1-2 stats — no encaja en el shape genérico de esa tarjeta.
@Composable
private fun AdminUsuarioCard(
    item: AdminUser,
    onEdit: () -> Unit,
    onDisable: () -> Unit,
    onEnable: () -> Unit
) {
    val c = signageTokens()
    val accent = if (item.isActive) c.ok else c.ink3

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(3.dp))
            .background(c.panel)
            .border(1.dp, c.line2, RoundedCornerShape(3.dp))
    ) {
        Column(modifier = Modifier.padding(13.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.fullName,
                        color = c.ink,
                        fontFamily = ArchivoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        lineHeight = 20.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = item.email,
                        color = c.ink2,
                        fontFamily = PlexSansFontFamily,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (item.isActive) {
                        Box(modifier = Modifier.size(8.dp).background(c.ok))
                    } else {
                        Box(modifier = Modifier.size(8.dp).border(2.dp, c.ink3))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    SignageLabel(text = if (item.isActive) "Activo" else "De baja", color = accent, fontSize = 9.sp, lineHeight = 11.sp)
                }
            }
            Box(
                modifier = Modifier
                    .padding(top = 10.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(c.signalSoft)
                    .border(1.dp, c.signal, RoundedCornerShape(2.dp))
                    .padding(horizontal = 6.dp, vertical = 3.dp)
            ) {
                SignageLabel(text = item.companyRole, color = c.signal, fontSize = 9.sp, lineHeight = 11.sp)
            }
            if (item.sites.isEmpty()) {
                Text(
                    text = "Sin faenas asignadas.",
                    color = c.ink3,
                    fontFamily = PlexSansFontFamily,
                    fontSize = 11.5.sp,
                    modifier = Modifier.padding(top = 8.dp)
                )
            } else {
                Column(modifier = Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    item.sites.forEach { site ->
                        Text(
                            text = "• ${site.faenaName} — ${site.role}",
                            color = c.ink2,
                            fontFamily = PlexSansFontFamily,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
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
                text = if (item.isActive) "DESHABILITAR" else "REACTIVAR",
                color = if (item.isActive) c.ink2 else c.ok,
                fontFamily = PlexMonoFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                letterSpacing = 0.6.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable(onClick = if (item.isActive) onDisable else onEnable)
                    .padding(vertical = 13.dp)
            )
        }
    }
}

// --- DIÁLOGOS DE ALTA/EDICIÓN ---

@Composable
fun EmpresaFormDialog(
    existing: Empresa?,
    onDismiss: () -> Unit,
    onSave: (name: String, rut: String) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var rut by remember { mutableStateOf(existing?.rut ?: "") }
    val isValid = name.isNotBlank() && rut.isNotBlank()

    SignageFormDialogContainer(onDismissRequest = onDismiss) {
        MaintainerFormTitle(if (existing == null) "Registrar nueva empresa" else "Editar empresa")

        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            SignageTextField(value = name, onValueChange = { name = it }, label = "Nombre", placeholder = "ej: Minera Andina")
            SignageTextField(value = rut, onValueChange = { rut = it }, label = "RUT", placeholder = "ej: 76.123.456-7")
        }

        MaintainerFormButtons(
            confirmText = if (existing == null) "Registrar" else "Guardar",
            isValid = isValid,
            onDismiss = onDismiss,
            onConfirm = { onSave(name, rut) }
        )
    }
}

@Composable
fun FaenaFormDialog(
    existing: Faena?,
    onDismiss: () -> Unit,
    onSave: (name: String, location: String?) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var location by remember { mutableStateOf(existing?.location ?: "") }
    val isValid = name.isNotBlank()

    SignageFormDialogContainer(onDismissRequest = onDismiss) {
        MaintainerFormTitle(if (existing == null) "Registrar nueva faena" else "Editar faena")

        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            SignageTextField(value = name, onValueChange = { name = it }, label = "Nombre", placeholder = "ej: Faena Norte")
            SignageTextField(value = location, onValueChange = { location = it }, label = "Ubicación (opcional)", placeholder = "ej: Región de Antofagasta")
        }

        MaintainerFormButtons(
            confirmText = if (existing == null) "Registrar" else "Guardar",
            isValid = isValid,
            onDismiss = onDismiss,
            onConfirm = { onSave(name, location.ifBlank { null }) }
        )
    }
}

@Composable
fun InvitarUsuarioDialog(
    faenas: List<Faena>,
    onDismiss: () -> Unit,
    onInvite: (email: String, fullName: String, faenaId: String, roles: List<Int>, onError: (String) -> Unit) -> Unit
) {
    val c = signageTokens()
    var email by remember { mutableStateOf("") }
    var fullName by remember { mutableStateOf("") }
    var selectedFaena by remember { mutableStateOf<Faena?>(faenas.firstOrNull()) }
    // Multi-selección: el usuario puede quedar con más de un rol en la misma faena (ej.
    // AdminDocumentos + ValidadorDocumentos a la vez), no solo uno.
    var selectedRoles by remember { mutableStateOf(setOf(ROLE_OPTIONS.first().second)) }
    var showFaenaMenu by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val isValid = email.isNotBlank() && fullName.isNotBlank() && selectedFaena != null && selectedRoles.isNotEmpty()

    SignageFormDialogContainer(onDismissRequest = onDismiss) {
        MaintainerFormTitle("Invitar usuario")

        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            SignageTextField(value = email, onValueChange = { email = it }, label = "Email", placeholder = "ej: usuario@empresa.com")
            SignageTextField(value = fullName, onValueChange = { fullName = it }, label = "Nombre completo", placeholder = "ej: Juan Pérez")

            Column {
                SignageLabel(text = "Faena")
                Spacer(modifier = Modifier.height(8.dp))
                SignageFilterChip(
                    label = "",
                    value = selectedFaena?.name,
                    placeholder = "Selecciona una faena",
                    onClick = { showFaenaMenu = true },
                    minHeight = 64.dp,
                    valueFontSize = 15.sp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    DropdownMenu(expanded = showFaenaMenu, onDismissRequest = { showFaenaMenu = false }, modifier = Modifier.background(c.panel)) {
                        faenas.forEach { faena ->
                            DropdownMenuItem(
                                text = { Text(faena.name, color = c.ink, fontFamily = PlexSansFontFamily) },
                                onClick = { selectedFaena = faena; showFaenaMenu = false }
                            )
                        }
                    }
                }
            }

            Column {
                SignageLabel(text = "Rol(es) en esa faena")
                Text(
                    text = "Puedes marcar más de uno.",
                    color = c.ink3,
                    fontFamily = PlexSansFontFamily,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)
                )
                ROLE_OPTIONS.forEach { option ->
                    val checked = selectedRoles.contains(option.second)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedRoles = if (checked) selectedRoles - option.second else selectedRoles + option.second
                            }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (checked) {
                            Box(modifier = Modifier.size(22.dp).background(c.signal), contentAlignment = Alignment.Center) {
                                Box(modifier = Modifier.size(9.dp).background(c.signalInk))
                            }
                        } else {
                            Box(modifier = Modifier.size(22.dp).border(2.dp, c.line2))
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(option.first, color = c.ink, fontFamily = PlexSansFontFamily, fontSize = 13.sp)
                    }
                }
            }
        }

        errorMessage?.let {
            Spacer(modifier = Modifier.height(8.dp))
            Text(it, color = c.bad, fontFamily = PlexSansFontFamily, fontSize = 12.sp)
        }

        MaintainerFormButtons(
            confirmText = "Invitar",
            isValid = isValid,
            onDismiss = onDismiss,
            onConfirm = {
                val faena = selectedFaena ?: return@MaintainerFormButtons
                errorMessage = null
                onInvite(email, fullName, faena.id, selectedRoles.toList()) { errorMessage = it }
            }
        )
    }
}

@Composable
fun EditarUsuarioDialog(
    usuario: AdminUser,
    faenas: List<Faena>,
    onDismiss: () -> Unit,
    onAssignFaena: (faenaId: String, role: Int, onError: (String) -> Unit) -> Unit,
    onRemoveFaena: (faenaId: String, roleName: String) -> Unit,
    onChangeRole: (role: Int, onError: (String) -> Unit) -> Unit
) {
    val c = signageTokens()
    var selectedRole by remember(usuario.id) {
        mutableStateOf(ROLE_OPTIONS.firstOrNull { it.second == ROLE_NAME_TO_VALUE[usuario.companyRole] } ?: ROLE_OPTIONS.first())
    }
    var showRoleMenu by remember { mutableStateOf(false) }
    var roleError by remember { mutableStateOf<String?>(null) }

    var selectedFaena by remember { mutableStateOf<Faena?>(null) }
    var selectedNewRole by remember { mutableStateOf(ROLE_OPTIONS.first()) }
    var showFaenaMenu by remember { mutableStateOf(false) }
    var showNewRoleMenu by remember { mutableStateOf(false) }
    var assignError by remember { mutableStateOf<String?>(null) }

    SignageFormDialogContainer(onDismissRequest = onDismiss, modifier = Modifier.heightIn(max = 640.dp)) {
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            Text(
                text = "Editar usuario",
                color = c.ink,
                fontFamily = ArchivoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 19.sp
            )
            Text(
                text = usuario.fullName,
                color = c.ink2,
                fontFamily = PlexSansFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 4.dp)
            )
            Text(usuario.email, color = c.ink3, fontFamily = PlexSansFontFamily, fontSize = 12.sp)
            Spacer(modifier = Modifier.height(20.dp))

            SignageLabel(text = "Rol de empresa")
            Spacer(modifier = Modifier.height(8.dp))
            SignageFilterChip(
                label = "",
                value = selectedRole.first,
                placeholder = "Selecciona un rol",
                onClick = { showRoleMenu = true },
                minHeight = 56.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                DropdownMenu(expanded = showRoleMenu, onDismissRequest = { showRoleMenu = false }, modifier = Modifier.background(c.panel)) {
                    ROLE_OPTIONS.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.first, color = c.ink, fontFamily = PlexSansFontFamily) },
                            onClick = {
                                selectedRole = option
                                showRoleMenu = false
                                roleError = null
                                onChangeRole(option.second) { roleError = it }
                            }
                        )
                    }
                }
            }
            roleError?.let {
                Spacer(modifier = Modifier.height(4.dp))
                Text(it, color = c.bad, fontFamily = PlexSansFontFamily, fontSize = 11.sp)
            }

            Spacer(modifier = Modifier.height(20.dp))
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.line))
            Spacer(modifier = Modifier.height(16.dp))

            SignageLabel(text = "Faenas asignadas")
            Spacer(modifier = Modifier.height(8.dp))
            if (usuario.sites.isEmpty()) {
                Text(text = "Sin asignaciones de faena todavía.", color = c.ink3, fontFamily = PlexSansFontFamily, fontSize = 12.sp)
            } else {
                usuario.sites.forEach { site ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(site.faenaName, color = c.ink, fontFamily = PlexSansFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text(site.role, color = c.ink2, fontFamily = PlexSansFontFamily, fontSize = 11.sp)
                        }
                        IconButton(onClick = { onRemoveFaena(site.faenaId, site.role) }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Quitar asignación", tint = c.bad, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            SignageLabel(text = "Agregar asignación")
            Spacer(modifier = Modifier.height(8.dp))

            SignageFilterChip(
                label = "",
                value = selectedFaena?.name,
                placeholder = "Selecciona una faena",
                onClick = { showFaenaMenu = true },
                minHeight = 56.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                DropdownMenu(expanded = showFaenaMenu, onDismissRequest = { showFaenaMenu = false }, modifier = Modifier.background(c.panel)) {
                    faenas.forEach { faena ->
                        DropdownMenuItem(
                            text = { Text(faena.name, color = c.ink, fontFamily = PlexSansFontFamily) },
                            onClick = { selectedFaena = faena; showFaenaMenu = false }
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            SignageFilterChip(
                label = "",
                value = selectedNewRole.first,
                placeholder = "Selecciona un rol",
                onClick = { showNewRoleMenu = true },
                minHeight = 56.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                DropdownMenu(expanded = showNewRoleMenu, onDismissRequest = { showNewRoleMenu = false }, modifier = Modifier.background(c.panel)) {
                    ROLE_OPTIONS.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.first, color = c.ink, fontFamily = PlexSansFontFamily) },
                            onClick = { selectedNewRole = option; showNewRoleMenu = false }
                        )
                    }
                }
            }
            assignError?.let {
                Spacer(modifier = Modifier.height(4.dp))
                Text(it, color = c.bad, fontFamily = PlexSansFontFamily, fontSize = 11.sp)
            }
            Spacer(modifier = Modifier.height(12.dp))
            SignageButton(
                text = "Agregar",
                onClick = {
                    selectedFaena?.let { faena ->
                        assignError = null
                        onAssignFaena(faena.id, selectedNewRole.second) { assignError = it }
                        selectedFaena = null
                    }
                },
                enabled = selectedFaena != null,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
            )

            Spacer(modifier = Modifier.height(20.dp))
            SignageButton(
                text = "Cerrar",
                onClick = onDismiss,
                variant = SignageButtonVariant.Secondary,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
            )
        }
    }
}
