package com.example.ui.screens

import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.models.AdminDocument
import com.example.models.Category
import com.example.models.Component
import com.example.models.Equipment
import com.example.ui.theme.*
import com.example.viewmodels.DocumentManagementViewModel
import com.example.viewmodels.LibraryViewModel
import com.example.viewmodels.SessionManager

// Migración a "Señalética Industrial" (Fase 9) — el prototipo no tiene una pantalla dedicada a
// "documento nuevo" (solo un formulario modal de "subir nueva versión" para uno ya existente,
// FrenteAI.dc.html líneas 1178-1198), así que esta pantalla real ahora sirve DOS modos:
// - Documento nuevo (targetDocument == null): título/categoría/equipo/componente + archivo.
// - Nueva versión (targetDocument != null): calco de esVersion del prototipo — solo archivo,
//   el documento existente se muestra de forma no editable. Sin campo de "notas de la versión"
//   (el prototipo lo tiene, pero DocumentVersion no tiene ningún campo real para eso — NotasValidacion
//   es exclusivamente la nota de aprobar/rechazar del validador, no se completa al subir).
@Composable
fun UploadDocumentScreen(
    viewModel: LibraryViewModel,
    documentManagementViewModel: DocumentManagementViewModel,
    navController: NavController,
    targetDocument: AdminDocument? = null
) {
    val c = signageTokens()
    val isOnline by SessionManager.instance.isOnline.collectAsState()
    val isNewVersion = targetDocument != null

    var title by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<Category?>(null) }
    var selectedEquipment by remember { mutableStateOf<Equipment?>(null) }
    var selectedComponent by remember { mutableStateOf<Component?>(null) }
    var selectedFileName by remember { mutableStateOf("") }
    var selectedFileUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var isUploading by remember { mutableStateOf(false) }
    var uploadError by remember { mutableStateOf<String?>(null) }
    var showCategoryMenu by remember { mutableStateOf(false) }
    var showEquipmentMenu by remember { mutableStateOf(false) }
    var showComponentMenu by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val categories by viewModel.categories.collectAsState()
    val equipments by viewModel.equipments.collectAsState()
    val components by viewModel.components.collectAsState()

    LaunchedEffect(Unit) {
        if (!isNewVersion) viewModel.loadEquipmentsForUpload()
    }
    LaunchedEffect(selectedEquipment) {
        if (!isNewVersion) {
            selectedComponent = null
            viewModel.loadComponentsForEquipment(selectedEquipment?.id)
        }
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: android.net.Uri? ->
        uri?.let {
            selectedFileUri = it
            context.contentResolver.query(it, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (cursor.moveToFirst() && nameIndex >= 0) selectedFileName = cursor.getString(nameIndex)
            }
        }
    }

    val isFormValid = if (isNewVersion) {
        selectedFileUri != null
    } else {
        title.isNotBlank() && selectedCategory != null && selectedEquipment != null && selectedFileUri != null
    }

    fun goBack() {
        documentManagementViewModel.selectDocumentForNewVersion(null)
        navController.popBackStack()
    }

    fun submit() {
        val uri = selectedFileUri ?: return
        isUploading = true
        uploadError = null
        if (isNewVersion) {
            documentManagementViewModel.uploadNewVersion(
                doc = targetDocument!!,
                fileUri = uri.toString(),
                onComplete = { isUploading = false; goBack() },
                onError = { message -> isUploading = false; uploadError = message }
            )
        } else {
            viewModel.uploadDocument(
                title = title,
                categoryId = selectedCategory!!.id,
                equipmentId = selectedEquipment!!.id,
                componentId = selectedComponent?.id,
                fileUri = uri.toString(),
                onComplete = { isUploading = false; navController.popBackStack() },
                onError = { message -> isUploading = false; uploadError = message }
            )
        }
    }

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
            IconButton(onClick = { goBack() }, modifier = Modifier.size(52.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = c.ink)
            }
            Column(modifier = Modifier.padding(start = 4.dp)) {
                SignageLabel(text = "Gestor de carga técnica", color = c.signal, fontSize = 9.sp, lineHeight = 11.sp)
                Text(
                    text = if (isNewVersion) "Subir nueva versión" else "Subir documento",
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (!isOnline) {
                Row(
                    modifier = Modifier.fillMaxWidth().background(c.warn.copy(alpha = 0.12f)).border(1.dp, c.warn.copy(alpha = 0.4f)).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.WifiOff, contentDescription = null, tint = c.warn, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text("Modo fuera de línea", color = c.ink, fontFamily = PlexSansFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("Se requiere conexión a internet para subir el manual al servidor.", color = c.ink2, fontFamily = PlexSansFontFamily, fontSize = 11.sp, lineHeight = 15.sp)
                    }
                }
            }

            if (uploadError != null) {
                Row(
                    modifier = Modifier.fillMaxWidth().background(c.bad.copy(alpha = 0.12f)).border(1.dp, c.bad.copy(alpha = 0.4f)).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = c.bad, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = uploadError ?: "", color = c.ink, fontFamily = PlexSansFontFamily, fontSize = 12.sp, modifier = Modifier.weight(1f))
                }
            }

            if (isNewVersion) {
                Column(modifier = Modifier.fillMaxWidth().background(c.panel).border(1.dp, c.line2).padding(13.dp)) {
                    SignageLabel(text = "Documento", fontSize = 9.sp)
                    Text(
                        text = targetDocument!!.title,
                        color = c.ink,
                        fontFamily = ArchivoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        lineHeight = 21.sp,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    Text(
                        text = "${targetDocument.equipmentName} · v${targetDocument.versionNumber} actual",
                        color = c.ink2,
                        fontFamily = PlexSansFontFamily,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            } else {
                SignageTextField(value = title, onValueChange = { title = it }, label = "Título del documento", placeholder = "ej: Manual de operación 930E")

                Column {
                    SignageLabel(text = "Categoría")
                    Spacer(modifier = Modifier.height(8.dp))
                    SignageFilterChip(
                        label = "",
                        value = selectedCategory?.name,
                        placeholder = "Selecciona una categoría",
                        onClick = { showCategoryMenu = true },
                        minHeight = 64.dp,
                        valueFontSize = 17.sp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        DropdownMenu(expanded = showCategoryMenu, onDismissRequest = { showCategoryMenu = false }, modifier = Modifier.background(c.panel)) {
                            categories.forEach { cat ->
                                DropdownMenuItem(
                                    text = { Text(cat.name, color = c.ink, fontFamily = PlexSansFontFamily) },
                                    onClick = { selectedCategory = cat; showCategoryMenu = false }
                                )
                            }
                        }
                    }
                }

                Column {
                    SignageLabel(text = "Equipo")
                    Spacer(modifier = Modifier.height(8.dp))
                    SignageFilterChip(
                        label = "",
                        value = selectedEquipment?.name,
                        placeholder = "Selecciona un equipo",
                        onClick = { showEquipmentMenu = true },
                        minHeight = 64.dp,
                        valueFontSize = 17.sp,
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

                Column {
                    SignageLabel(text = "Componente")
                    Spacer(modifier = Modifier.height(8.dp))
                    SignageFilterChip(
                        label = "",
                        value = selectedComponent?.name,
                        placeholder = "Opcional",
                        onClick = { showComponentMenu = true },
                        minHeight = 64.dp,
                        valueFontSize = 17.sp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        DropdownMenu(expanded = showComponentMenu, onDismissRequest = { showComponentMenu = false }, modifier = Modifier.background(c.panel)) {
                            DropdownMenuItem(
                                text = { Text("Ninguno", color = c.ink2, fontFamily = PlexSansFontFamily) },
                                onClick = { selectedComponent = null; showComponentMenu = false }
                            )
                            components.forEach { comp ->
                                DropdownMenuItem(
                                    text = { Text(comp.name, color = c.ink, fontFamily = PlexSansFontFamily) },
                                    onClick = { selectedComponent = comp; showComponentMenu = false }
                                )
                            }
                        }
                    }
                }
            }

            Column {
                SignageLabel(text = "Archivo PDF", fontSize = 9.sp, modifier = Modifier.padding(bottom = 6.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 96.dp)
                        .border(2.dp, c.line2, RoundedCornerShape(2.dp))
                        .background(c.bg)
                        .clickable { filePickerLauncher.launch("application/pdf") }
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = c.ink3, modifier = Modifier.size(26.dp))
                    Spacer(modifier = Modifier.height(7.dp))
                    Text(
                        text = selectedFileName.ifBlank { "SELECCIONAR PDF" },
                        color = if (selectedFileName.isBlank()) c.ink2 else c.ink,
                        fontFamily = PlexMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        letterSpacing = 0.6.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                    if (selectedFileName.isBlank()) {
                        Text(text = "MÁX. 60 MB", color = c.ink3, fontFamily = PlexMonoFontFamily, fontSize = 10.sp, modifier = Modifier.padding(top = 2.dp))
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().background(c.panel2).padding(11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.width(3.dp).height(20.dp).background(c.warn))
                Text(
                    text = "Queda en estado pendiente. No llega a terreno ni la IA la cita hasta que un validador la apruebe.",
                    color = c.ink2,
                    fontFamily = PlexSansFontFamily,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(start = 10.dp)
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.panel)
                .border(1.dp, c.line2)
                .padding(12.dp, 12.dp, 12.dp, 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SignageButton(text = "Cancelar", onClick = { goBack() }, variant = SignageButtonVariant.Secondary, modifier = Modifier.weight(1f))
            SignageButton(
                text = if (isNewVersion) "Subir" else "Guardar",
                onClick = { submit() },
                enabled = isFormValid && !isUploading && isOnline,
                isLoading = isUploading,
                modifier = Modifier.weight(1.3f)
            )
        }
    }

    if (isUploading) {
        SignageLoadingDialog(
            title = if (isNewVersion) "Subiendo nueva versión" else "Subiendo documento",
            subtitle = "Un momento, no cierres la aplicación..."
        )
    }
}
