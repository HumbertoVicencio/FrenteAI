package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import com.example.viewmodels.LibraryViewModel
import com.example.viewmodels.SessionManager
import com.example.viewmodels.StorageStats
import com.example.viewmodels.UserProfileViewModel
import java.util.Locale

// Migración a "Señalética Industrial" (Fase 5) — fusiona lo que antes eran dos pantallas Glass
// separadas (ProfileScreen.kt + SettingsScreen.kt, rutas ROUTE_PROFILE/ROUTE_SETTINGS) en una
// sola, calco del prototipo (FrenteAI.dc.html líneas 636-697). La ruta ROUTE_SETTINGS y su
// contenido (modelo LLM/idioma/caché/"Acerca de") se eliminaron: no existen en el prototipo y no
// tenían ninguna lógica real detrás. Tampoco hay edición de nombre/cargo ni preferencias de
// notificación (el prototipo no las tiene) — ver UserProfileViewModel para el detalle de qué se
// retiró.

// No-private: reutilizado por MainDrawerLayout.kt (mismo paquete) para el rol mostrado
// en el header del drawer.
fun roleDisplayName(rawRole: String): String = when (rawRole) {
    "Tecnico" -> "Técnico de terreno"
    "AdminDocumentos" -> "Administrador de documentos"
    "ValidadorDocumentos" -> "Validador de documentos"
    "AdminEmpresa" -> "Administrador de empresa"
    "SysAdmin" -> "Administrador del sistema"
    "VisualizadorDocumento" -> "Visualizador de documentos"
    else -> rawRole
}

private fun formatGb(bytes: Long): String =
    String.format(Locale("es", "CL"), "%.2f GB", bytes / 1_000_000_000.0)

private fun formatMb(bytes: Long): String =
    String.format(Locale("es", "CL"), "%.0f MB", bytes / 1_000_000.0)

// Bibliotecas reales de manuales técnicos suelen pesar unos pocos MB en total — mostrarlas
// siempre en GB las redondea a "0,00 GB" y parece que no hay nada descargado.
// internal (no private): SignageValidationsScreen.kt también la usa para el tamaño real del PDF.
internal fun formatStorageAmount(bytes: Long): String =
    if (bytes < 1_000_000_000L) formatMb(bytes) else formatGb(bytes)

@Composable
fun SignageProfileScreen(
    userProfileViewModel: UserProfileViewModel,
    libraryViewModel: LibraryViewModel,
    onBackClick: () -> Unit,
    onLogout: () -> Unit
) {
    val c = signageTokens()
    val currentUser by SessionManager.instance.currentUser.collectAsState()
    val name by userProfileViewModel.name.collectAsState()
    val email by userProfileViewModel.email.collectAsState()
    val cargo by userProfileViewModel.role.collectAsState()
    val appTheme by userProfileViewModel.appTheme.collectAsState()
    val storageStats by libraryViewModel.storageStats.collectAsState()

    val isDarkSelected = appTheme == "Mine-Dark" || appTheme == "Oscuro"

    val initials = remember(name) {
        name.split(" ")
            .filter { it.isNotEmpty() }
            .take(2)
            .map { it.first().uppercase() }
            .joinToString("")
            .ifEmpty { "?" }
    }

    val faenaNombre = currentUser?.sites?.firstOrNull { it.faenaId == currentUser?.faenaActualId }?.nombre ?: "—"
    val rolEnLaApp = remember(currentUser) {
        val raw = currentUser?.sites?.firstOrNull()?.rol ?: currentUser?.role ?: ""
        roleDisplayName(raw)
    }

    var showLiberarDialog by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().background(c.bg).statusBarsPadding()) {
        // HEADER — flecha atrás + título, calco del prototipo (altura ~60dp, sin subtítulo).
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .background(c.panel)
                .drawBehind {
                    drawLine(color = c.line, start = Offset(0f, size.height), end = Offset(size.width, size.height), strokeWidth = 1.dp.toPx())
                }
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBackClick, modifier = Modifier.size(52.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = c.ink)
            }
            Text(
                text = "Perfil y configuración",
                color = c.ink,
                fontFamily = ArchivoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // AVATAR + NOMBRE + EMAIL
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(c.ink),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = initials,
                        color = c.bg,
                        fontFamily = PlexMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 21.sp
                    )
                }
                Column {
                    Text(
                        text = name,
                        color = c.ink,
                        fontFamily = ArchivoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 23.sp
                    )
                    Text(
                        text = email,
                        color = c.ink2,
                        fontFamily = PlexSansFontFamily,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 5.dp)
                    )
                }
            }

            // DATOS
            Column {
                SignageLabel(text = "Datos", modifier = Modifier.padding(bottom = 9.dp))
                SignageGroupedCard(itemCount = 3) { index ->
                    val (label, value) = when (index) {
                        0 -> "Cargo" to cargo
                        1 -> "Faena" to faenaNombre
                        else -> "Rol en la app" to rolEnLaApp
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = label, color = c.ink2, fontFamily = PlexSansFontFamily, fontSize = 13.sp)
                        Text(text = value, color = c.ink, fontFamily = PlexSansFontFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                    }
                }
            }

            // TEMA
            Column {
                SignageLabel(text = "Tema", modifier = Modifier.padding(bottom = 9.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ThemeChoiceButton(
                        label = "Claro",
                        active = !isDarkSelected,
                        onClick = { userProfileViewModel.setAppTheme("Claro") },
                        modifier = Modifier.weight(1f)
                    )
                    ThemeChoiceButton(
                        label = "Oscuro",
                        active = isDarkSelected,
                        onClick = { userProfileViewModel.setAppTheme("Oscuro") },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // ALMACENAMIENTO OFFLINE
            Column {
                SignageLabel(text = "Almacenamiento offline", modifier = Modifier.padding(bottom = 9.dp))
                val stats = storageStats
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(c.panel)
                        .border(1.dp, c.line)
                        .padding(15.dp, 15.dp, 15.dp, 15.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = formatStorageAmount(stats?.usedBytes ?: 0L),
                            color = c.ink,
                            fontFamily = PlexMonoFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 22.sp
                        )
                        Text(
                            text = "DE ${formatGb(stats?.deviceTotalBytes ?: 0L)}".uppercase(),
                            color = c.ink3,
                            fontFamily = PlexMonoFontFamily,
                            fontSize = 11.sp
                        )
                    }
                    val fraction = if (stats != null && stats.deviceTotalBytes > 0) {
                        (stats.usedBytes.toFloat() / stats.deviceTotalBytes.toFloat()).coerceIn(0f, 1f)
                    } else 0f
                    Box(modifier = Modifier.fillMaxWidth().height(10.dp).background(c.panel2)) {
                        Box(modifier = Modifier.fillMaxWidth(fraction).height(10.dp).background(c.signal))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(modifier = Modifier.size(8.dp).background(c.signal))
                            Text(
                                text = "${stats?.manualsCount ?: 0} MANUALES",
                                color = c.ink3,
                                fontFamily = PlexMonoFontFamily,
                                fontSize = 10.sp
                            )
                        }
                    }
                    SignageButton(
                        text = "Liberar no usados · ${formatMb(stats?.unusedBytes ?: 0L)}",
                        onClick = { showLiberarDialog = true },
                        variant = SignageButtonVariant.Secondary,
                        enabled = (stats?.unusedCount ?: 0) > 0,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                    )
                }
            }

            SignageButton(
                text = "Cerrar sesión",
                onClick = { showLogoutDialog = true },
                variant = SignageButtonVariant.Destructive,
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = "PULSO V2.6.0",
                color = c.ink3,
                fontFamily = PlexMonoFontFamily,
                fontSize = 10.sp,
                letterSpacing = 1.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    if (showLiberarDialog) {
        val unusedCount = storageStats?.unusedCount ?: 0
        val unusedMb = formatMb(storageStats?.unusedBytes ?: 0L)
        SignageAlertDialog(
            title = "¿Liberar $unusedMb?",
            message = "Se borran del teléfono $unusedCount manual(es) descargados que nunca has abierto. Puedes volver a descargarlos en Wi-Fi.",
            onDismissRequest = { showLiberarDialog = false },
            dismissText = "Cancelar",
            confirmText = "Liberar",
            onConfirm = {
                libraryViewModel.deleteUnusedDownloads()
                showLiberarDialog = false
            }
        )
    }

    if (showLogoutDialog) {
        SignageAlertDialog(
            title = "¿Cerrar sesión?",
            message = "Vas a salir de tu cuenta en este dispositivo. Vas a necesitar tu correo y contraseña para volver a entrar.",
            onDismissRequest = { showLogoutDialog = false },
            accentColor = signageTokens().bad,
            dismissText = "Cancelar",
            confirmText = "Cerrar sesión",
            onConfirm = {
                showLogoutDialog = false
                onLogout()
            }
        )
    }
}

/** Botón de 2 opciones para el selector de TEMA (Claro/Oscuro) — calco del prototipo: activo
 * muestra un cuadrado relleno de acento + label en ese color; inactivo, un cuadrado outline +
 * label neutro. Un solo consumidor (esta pantalla), se queda privado. */
@Composable
private fun ThemeChoiceButton(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = signageTokens()
    Column(
        modifier = modifier
            .heightIn(min = 64.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(c.panel)
            .border(1.dp, c.line2, RoundedCornerShape(3.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        if (active) {
            Box(modifier = Modifier.size(22.dp).background(c.signal))
        } else {
            Box(modifier = Modifier.size(22.dp).border(2.dp, c.ink3))
        }
        Text(
            text = label,
            color = if (active) c.signal else c.ink2,
            fontFamily = PlexSansFontFamily,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
            fontSize = 12.sp
        )
    }
}
