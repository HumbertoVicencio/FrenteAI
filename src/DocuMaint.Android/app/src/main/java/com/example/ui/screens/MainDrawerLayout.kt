package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.example.ui.theme.*
import com.example.viewmodels.SessionManager
import kotlinx.coroutines.launch

// Screen Route Constants
const val ROUTE_DASHBOARD = "dashboard"
const val ROUTE_LIBRARY = "library"
const val ROUTE_CHAT = "chat"
const val ROUTE_PROFILE = "profile"
const val ROUTE_VALIDATIONS = "validations"
const val ROUTE_UPLOAD_DOC = "upload_doc"
const val ROUTE_MANAGE_DOCS = "manage_docs"
const val ROUTE_EQUIPMENT_MAINT = "equipment_maint"
const val ROUTE_COMPONENTS_MAINT = "components_maint"
const val ROUTE_CATEGORIES_MAINT = "categories_maint"
const val ROUTE_ADMIN = "admin"
const val ROUTE_VALIDATION_REVIEW = "validation_review"
const val ROUTE_SELECT_FAENA = "select_faena"

data class DrawerMenuItem(
    val title: String,
    val route: String
)

// Migración a "Señalética Industrial" (Fase 6) — calco del drawer del prototipo
// (FrenteAI.dc.html líneas 294-321): avatar cuadrado, tarjeta "FAENA ACTIVA", lista
// plana sin iconos ni resaltado de pantalla activa, sección "GESTIÓN DOCUMENTAL" con
// el mismo mensaje de rol oculto que el prototipo cuando no hay ítems admin visibles.
@Composable
fun MainDrawerLayout(
    navController: NavController,
    drawerState: DrawerState,
    onLogout: () -> Unit,
    content: @Composable () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_DASHBOARD
    val currentUser by SessionManager.instance.currentUser.collectAsState()
    val c = signageTokens()
    var showLogoutDialog by remember { mutableStateOf(false) }

    fun navigate(route: String) {
        coroutineScope.launch { drawerState.close() }
        navController.navigate(route) {
            popUpTo(ROUTE_DASHBOARD) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    val principalItems = listOf(
        DrawerMenuItem("Inicio", ROUTE_DASHBOARD),
        DrawerMenuItem("Chat con la IA", ROUTE_CHAT),
        DrawerMenuItem("Biblioteca técnica", ROUTE_LIBRARY),
        DrawerMenuItem("Perfil y configuración", ROUTE_PROFILE)
    )

    // Antes solo "Gestión de Documentos" y "Administración" se ocultaban según el rol —
    // "Validaciones", "Subir Documento" y los 3 Mantenedores quedaban visibles para
    // cualquier rol (ej. un Técnico veía y podía entrar a todos), aunque el backend los
    // rechazara con 403 (o, en el caso de Equipos/Componentes, ni siquiera los rechazaba).
    // Mismo criterio en los 6 casos: ocultar del drawer en vez de dejar que reciba un error
    // recién al intentar usarlo.
    val canValidate = currentUser?.hasRole("ValidadorDocumentos") == true
    val canManageDocuments = currentUser?.hasRole("AdminDocumentos") == true
    val canManageTenant = currentUser?.hasRole("SysAdmin") == true || currentUser?.hasRole("AdminEmpresa") == true

    val adminItems = listOf(
        DrawerMenuItem("Validaciones", ROUTE_VALIDATIONS),
        DrawerMenuItem("Subir Documento", ROUTE_UPLOAD_DOC),
        DrawerMenuItem("Gestión de Documentos", ROUTE_MANAGE_DOCS),
        DrawerMenuItem("Mantenedor de Equipos", ROUTE_EQUIPMENT_MAINT),
        DrawerMenuItem("Mantenedor de Componentes", ROUTE_COMPONENTS_MAINT),
        DrawerMenuItem("Mantenedor de Categorías", ROUTE_CATEGORIES_MAINT),
        DrawerMenuItem("Administración", ROUTE_ADMIN)
    ).filter { it.route != ROUTE_VALIDATIONS || canValidate }
     .filter { it.route != ROUTE_UPLOAD_DOC || canManageDocuments }
     .filter { it.route != ROUTE_MANAGE_DOCS || canManageDocuments }
     .filter { it.route != ROUTE_EQUIPMENT_MAINT || canManageDocuments }
     .filter { it.route != ROUTE_COMPONENTS_MAINT || canManageDocuments }
     .filter { it.route != ROUTE_CATEGORIES_MAINT || canManageDocuments }
     .filter { it.route != ROUTE_ADMIN || canManageTenant }

    val initials = remember(currentUser) {
        (currentUser?.name ?: "")
            .split(" ")
            .filter { it.isNotEmpty() }
            .take(2)
            .map { it.first().uppercase() }
            .joinToString("")
            .ifEmpty { "?" }
    }

    val faenaNombre = currentUser?.sites?.firstOrNull { it.faenaId == currentUser?.faenaActualId }?.nombre
    val rolEnLaApp = remember(currentUser) {
        val raw = currentUser?.sites?.firstOrNull()?.rol ?: currentUser?.role ?: ""
        roleDisplayName(raw)
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = true,
        scrimColor = Color.Black.copy(alpha = 0.55f),
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = c.panel,
                drawerContentColor = c.ink,
                modifier = Modifier
                    .width(322.dp)
                    .fillMaxHeight()
                    .border(width = 1.dp, color = c.line2)
            ) {
                Column(modifier = Modifier.fillMaxSize().systemBarsPadding()) {
                    // HEADER — avatar cuadrado + nombre + rol, calco del prototipo.
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(c.panel2)
                            .padding(18.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(c.ink),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = initials,
                                    color = c.bg,
                                    fontFamily = PlexMonoFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 17.sp
                                )
                            }
                            Column {
                                Text(
                                    text = currentUser?.name ?: "",
                                    color = c.ink,
                                    fontFamily = ArchivoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 19.sp,
                                    lineHeight = 22.sp
                                )
                                Text(
                                    text = rolEnLaApp.uppercase(),
                                    color = c.ink3,
                                    fontFamily = PlexMonoFontFamily,
                                    fontSize = 11.sp,
                                    lineHeight = 13.sp,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                        }

                        // TARJETA FAENA ACTIVA — solo si hay una faena real que mostrar.
                        if (faenaNombre != null) {
                            val sitesCount = currentUser?.sites?.size ?: 0
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min)
                                    .padding(top = 16.dp)
                                    .background(c.panel)
                                    .border(1.dp, c.line2)
                            ) {
                                Box(modifier = Modifier.width(3.dp).fillMaxHeight().background(c.signal))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 9.dp, top = 11.dp, end = 12.dp, bottom = 11.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = "FAENA ACTIVA",
                                            color = c.ink3,
                                            fontFamily = PlexMonoFontFamily,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 9.sp,
                                            lineHeight = 11.sp,
                                            letterSpacing = 1.3.sp
                                        )
                                        Text(
                                            text = faenaNombre,
                                            color = c.ink,
                                            fontFamily = PlexSansFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 15.sp,
                                            lineHeight = 17.sp,
                                            modifier = Modifier.padding(top = 3.dp)
                                        )
                                    }
                                    if (sitesCount > 1) {
                                        Text(
                                            text = "CAMBIAR",
                                            color = c.signal,
                                            fontFamily = PlexMonoFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 10.sp,
                                            lineHeight = 12.sp,
                                            letterSpacing = 1.sp,
                                            modifier = Modifier
                                                .clickable {
                                                    coroutineScope.launch { drawerState.close() }
                                                    navController.navigate(ROUTE_SELECT_FAENA)
                                                }
                                                .padding(8.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // LISTA DE NAVEGACIÓN
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 12.dp)
                    ) {
                        principalItems.forEach { item ->
                            DrawerItemRow(item = item, onClick = { navigate(item.route) })
                        }

                        Column(modifier = Modifier.padding(top = 14.dp, bottom = 10.dp)) {
                            HorizontalDivider(color = c.line)
                            Text(
                                text = "GESTIÓN DOCUMENTAL",
                                color = c.ink3,
                                fontFamily = PlexMonoFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 9.sp,
                                lineHeight = 11.sp,
                                letterSpacing = 1.3.sp,
                                modifier = Modifier.padding(start = 18.dp, top = 14.dp)
                            )
                        }

                        if (adminItems.isNotEmpty()) {
                            adminItems.forEach { item ->
                                DrawerItemRow(item = item, onClick = { navigate(item.route) })
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min)
                                    .padding(horizontal = 18.dp)
                                    .background(c.panel2)
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(modifier = Modifier.width(3.dp).fillMaxHeight().background(c.ink3))
                                Text(
                                    text = "Oculto para tu rol. Validación, subida de documentos y mantenedores son visibles solo para administradores y validadores.",
                                    color = c.ink2,
                                    fontFamily = PlexSansFontFamily,
                                    fontSize = 11.5.sp,
                                    lineHeight = 17.8.sp
                                )
                            }
                        }
                    }

                    // CERRAR SESIÓN — mismo botón y confirmación que Mi Perfil (SignageProfileScreen),
                    // antes era un simple texto clickeable que dejaba casi todo el ancho del
                    // drawer sin usar y cerraba sesión al toque sin confirmar.
                    HorizontalDivider(color = c.line)
                    SignageButton(
                        text = "Cerrar sesión",
                        onClick = { showLogoutDialog = true },
                        variant = SignageButtonVariant.Destructive,
                        modifier = Modifier.fillMaxWidth().padding(18.dp)
                    )
                }
            }
        },
        content = content
    )

    if (showLogoutDialog) {
        SignageAlertDialog(
            title = "¿Cerrar sesión?",
            message = "Vas a salir de tu cuenta en este dispositivo. Vas a necesitar tu correo y contraseña para volver a entrar.",
            onDismissRequest = { showLogoutDialog = false },
            accentColor = c.bad,
            dismissText = "Cancelar",
            confirmText = "Cerrar sesión",
            onConfirm = {
                showLogoutDialog = false
                coroutineScope.launch { drawerState.close() }
                onLogout()
            }
        )
    }
}

@Composable
private fun DrawerItemRow(item: DrawerMenuItem, onClick: () -> Unit) {
    val c = signageTokens()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(modifier = Modifier.size(8.dp).background(c.signal))
        Text(
            text = item.title,
            color = c.ink,
            fontFamily = PlexSansFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 16.sp,
            lineHeight = 19.sp
        )
    }
}
