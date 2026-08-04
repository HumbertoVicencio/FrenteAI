package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material.icons.filled.SignalCellular4Bar
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.DarkMode
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.example.viewmodels.SessionManager
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.ui.theme.*

// 1. RADIAL / LINEAR GRADIENT BACKGROUND CONTAINER
@Composable
fun GlassGradientBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = MaterialTheme.colorScheme.surface == DarkSurface
    val gradientStart = if (isDark) Color(0xFF1A1A2E) else Color(0xFFE2E6F3)
    val gradientCenter = if (isDark) Color(0xFF13131B) else Color(0xFFEDEFF6)
    val gradientEnd = if (isDark) Color(0xFF12121A) else Color(0xFFF5F7FF)

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                val gradient = Brush.linearGradient(
                    colors = listOf(gradientStart, gradientCenter, gradientEnd),
                    start = androidx.compose.ui.geometry.Offset(0f, 0f),
                    end = androidx.compose.ui.geometry.Offset(size.width, size.height)
                )
                drawRect(brush = gradient)
            }
    ) {
        content()
    }
}

// 2. GLASS CARD WITH 1PX BORDER GRADIENT
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    glowColor: Color = GlowingBlue,
    borderAlpha: Float = 0.15f,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = MaterialTheme.colorScheme.surface == DarkSurface
    val glassBorderBrush = Brush.linearGradient(
        colors = if (isDark) {
            listOf(
                Color.White.copy(alpha = borderAlpha),
                Color.White.copy(alpha = 0.02f)
            )
        } else {
            listOf(
                BrandPrimary.copy(alpha = 0.22f),
                BrandPrimary.copy(alpha = 0.04f)
            )
        }
    )

    val containerBg = if (isDark) GlassBackground else Color.White.copy(alpha = 0.88f)

    Column(
        modifier = modifier
            .then(
                if (isDark) Modifier else Modifier.shadow(
                    elevation = 6.dp,
                    shape = RoundedCornerShape(cornerRadius),
                    clip = false,
                    spotColor = Color(0x1F4361EE),
                    ambientColor = Color(0x064361EE)
                )
            )
            .clip(RoundedCornerShape(cornerRadius))
            .background(containerBg)
            .border(
                width = 1.dp,
                brush = glassBorderBrush,
                shape = RoundedCornerShape(cornerRadius)
            )
            .drawBehind {
                if (isDark) {
                    drawRect(
                        color = glowColor.copy(alpha = 0.03f),
                        size = size
                    )
                }
            }
            .padding(24.dp)
    ) {
        content()
    }
}

// 3. PILL-SHAPED GLASS TEXT FIELD
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlassTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholderText: String,
    modifier: Modifier = Modifier,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    singleLine: Boolean = true,
    visualTransformation: androidx.compose.ui.text.input.VisualTransformation = androidx.compose.ui.text.input.VisualTransformation.None
) {
    val isDark = MaterialTheme.colorScheme.surface == DarkSurface
    // Antes el relleno en tema claro era casi invisible (Black@2%) sobre el fondo claro de
    // la app, así que el campo se veía "opaco"/plano en vez de la superficie "glass" que
    // usan las demás tarjetas (GlassCard) — se sube la presencia a un blanco translúcido,
    // igual que hace GlassCard sobre el mismo fondo.
    val glassBorderBrush = Brush.linearGradient(
        colors = if (isDark) {
            listOf(
                Color.White.copy(alpha = 0.22f),
                Color.White.copy(alpha = 0.05f)
            )
        } else {
            listOf(
                BrandPrimary.copy(alpha = 0.20f),
                BrandPrimary.copy(alpha = 0.05f)
            )
        }
    )
    val containerColor = if (isDark) Color.White.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.75f)

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = {
            Text(
                placeholderText,
                color = if (isDark) DarkOnSurfaceVariant.copy(alpha = 0.6f) else LightOnSurfaceVariant.copy(alpha = 0.7f)
            )
        },
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        singleLine = singleLine,
        visualTransformation = visualTransformation,
        shape = RoundedCornerShape(999.dp), // Full radius Pill shape
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = if (isDark) DarkOnSurface else LightOnSurface,
            unfocusedTextColor = if (isDark) DarkOnSurface else LightOnSurface,
            focusedPlaceholderColor = if (isDark) DarkOnSurfaceVariant else LightOnSurfaceVariant,
            unfocusedPlaceholderColor = if (isDark) DarkOnSurfaceVariant else LightOnSurfaceVariant,
            focusedContainerColor = containerColor,
            unfocusedContainerColor = containerColor,
            focusedBorderColor = BrandPrimary,
            unfocusedBorderColor = if (isDark) Color.White.copy(alpha = 0.12f) else BrandPrimary.copy(alpha = 0.15f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isDark) Modifier else Modifier.shadow(
                    elevation = 3.dp,
                    shape = RoundedCornerShape(999.dp),
                    clip = false,
                    spotColor = Color(0x1A4361EE),
                    ambientColor = Color(0x064361EE)
                )
            )
            .border(
                width = 1.dp,
                brush = glassBorderBrush,
                shape = RoundedCornerShape(999.dp)
            )
    )
}

// 4. PILL-SHAPED GLASS BUTTON
@Composable
fun GlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    colors: ButtonColors = ButtonDefaults.buttonColors(
        containerColor = BrandPrimary,
        contentColor = Color.White
    ),
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(999.dp), // Pill shaped geometry
        colors = colors,
        modifier = modifier
            .height(52.dp)
            .drawBehind {
                // Simulated glowing backdrop of 40px radius glow
                if (enabled) {
                    drawCircle(
                        color = BrandPrimary.copy(alpha = 0.15f),
                        radius = size.width * 0.45f
                    )
                }
            },
        content = content
    )
}

// 5. SECONDARY OUTLINED GLASS BUTTON
@Composable
fun GlassOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    val isDark = MaterialTheme.colorScheme.surface == DarkSurface
    val borderBrush = Brush.linearGradient(
        colors = if (isDark) {
            listOf(Color.White.copy(alpha = 0.15f), Color.White.copy(alpha = 0.02f))
        } else {
            listOf(Color.Black.copy(alpha = 0.12f), Color.Black.copy(alpha = 0.03f))
        }
    )

    Button(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (isDark) Color.White.copy(alpha = 0.03f) else Color.Black.copy(alpha = 0.02f),
            contentColor = if (isDark) DarkOnSurface else LightOnSurface
        ),
        modifier = modifier
            .height(52.dp)
            .border(1.dp, borderBrush, RoundedCornerShape(999.dp)),
        content = content
    )
}

// 5b. GLASS DIALOG CONTAINER — chrome reutilizable para Dialog/AlertDialog.
// Antes cada diálogo de la app reimplementaba a mano Dialog{Card(containerColor=Color(0xFF131324)...)},
// hardcodeado solo para tema oscuro (se veía mal en tema claro) y sin el resto de las
// convenciones de GlassCard (borde-gradiente, sombra). Este container generaliza eso y le
// suma más elevación/glow que GlassCard, apropiado para algo que flota sobre toda la pantalla.
@Composable
fun GlassDialogContainer(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    dismissOnBackPress: Boolean = true,
    dismissOnClickOutside: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = MaterialTheme.colorScheme.surface == DarkSurface
    val borderBrush = Brush.linearGradient(
        colors = if (isDark) {
            listOf(Color.White.copy(alpha = 0.18f), Color.White.copy(alpha = 0.03f))
        } else {
            listOf(BrandPrimary.copy(alpha = 0.28f), BrandPrimary.copy(alpha = 0.05f))
        }
    )
    // Antes esto degradaba de un color casi transparente (GlassBackground, 5% alpha) a uno
    // opaco — dejaba ver el contenido de atrás "filtrándose" a través del modal, sobre todo
    // en la mitad superior (justo lo que se veía en el formulario "Registrar Nuevo Equipo").
    // Un modal flotante necesita superficie sólida de verdad, no transparencia estilo card.
    val backgroundBrush = Brush.linearGradient(
        colors = if (isDark) {
            listOf(Color(0xFF181822), Color(0xFF1E1E2E))
        } else {
            listOf(Color(0xFFFDFDFF), Color(0xFFF4F1FC))
        }
    )
    val spotColor = if (isDark) BrandSecondary.copy(alpha = 0.25f) else BrandPrimary.copy(alpha = 0.30f)
    val ambientColor = if (isDark) BrandPrimary.copy(alpha = 0.18f) else BrandPrimary.copy(alpha = 0.12f)

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = androidx.compose.ui.window.DialogProperties(
            dismissOnBackPress = dismissOnBackPress,
            dismissOnClickOutside = dismissOnClickOutside,
            // Sin esto, Compose reserva un ancho de "diálogo" angosto con margen fijo a los
            // costados aunque el contenido pida fillMaxWidth() — el formulario quedaba más
            // angosto de lo necesario en vez de aprovechar el ancho real de la pantalla.
            usePlatformDefaultWidth = false
        )
    ) {
        Column(
            modifier = modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 480.dp)
                .shadow(
                    elevation = 24.dp,
                    shape = RoundedCornerShape(24.dp),
                    clip = false,
                    spotColor = spotColor,
                    ambientColor = ambientColor
                )
                .clip(RoundedCornerShape(24.dp))
                .background(backgroundBrush)
                .border(width = 1.dp, brush = borderBrush, shape = RoundedCornerShape(24.dp))
                .padding(28.dp)
        ) {
            content()
        }
    }
}

// 5c. GLASS DIALOG ICON — insignia circular con glow detrás, para la cabecera de un alert.
@Composable
fun GlassDialogIcon(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    tint: Color = BrandPrimary,
    size: Dp = 64.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(tint.copy(alpha = 0.28f), Color.Transparent)
                    ),
                    radius = this.size.width * 0.75f
                )
            }
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.14f))
            .border(1.5.dp, tint.copy(alpha = 0.45f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(size * 0.44f)
        )
    }
}

// 5c-bis. GLASS LOGO SPINNER — anillo de progreso con la marca "Frente de Señal" en el
// centro, en vez del spinner de Material genérico. Usado por GlassAlertDialog(isLoading=true),
// así que un solo cambio acá branda todos los diálogos de carga/descarga de la app
// (Chat, Biblioteca, Mantenedores).
@Composable
fun GlassLogoSpinner(modifier: Modifier = Modifier, ringColor: Color = BrandPrimary) {
    Box(modifier = modifier.size(64.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            modifier = Modifier.fillMaxSize(),
            color = ringColor,
            strokeWidth = 3.dp
        )
        Image(
            painter = painterResource(R.drawable.ic_logo_frenteai),
            contentDescription = null,
            modifier = Modifier.size(32.dp)
        )
    }
}

// 5d. GLASS ALERT DIALOG — ícono/spinner + título + mensaje + hasta 2 botones. Reemplaza los
// AlertDialog de Material3 por defecto que usaban las pantallas para descargas/errores/confirmaciones.
@Composable
fun GlassAlertDialog(
    title: String,
    message: String,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconTint: Color = BrandPrimary,
    isLoading: Boolean = false,
    dismissOnBackPress: Boolean = true,
    dismissOnClickOutside: Boolean = true,
    confirmText: String? = null,
    onConfirm: (() -> Unit)? = null,
    confirmContainerColor: Color = BrandPrimary,
    dismissText: String? = null,
    onDismissClick: (() -> Unit)? = null
) {
    val isDark = MaterialTheme.colorScheme.surface == DarkSurface
    val textColor = if (isDark) Color.White else LightOnSurface
    val subtextColor = if (isDark) DarkOnSurfaceVariant else LightOnSurfaceVariant

    GlassDialogContainer(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        dismissOnBackPress = dismissOnBackPress,
        dismissOnClickOutside = dismissOnClickOutside
    ) {
        if (isLoading) {
            GlassLogoSpinner(ringColor = iconTint)
        } else if (icon != null) {
            GlassDialogIcon(icon = icon, tint = iconTint)
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            color = textColor,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = message,
            color = subtextColor,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        if (confirmText != null || dismissText != null) {
            Spacer(modifier = Modifier.height(24.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (dismissText != null) {
                    // GlassOutlinedButton fuerza 52dp de alto internamente (mismo estándar
                    // que el resto de la app) — no hace falta pasar height acá.
                    GlassOutlinedButton(
                        onClick = onDismissClick ?: onDismissRequest,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(dismissText, fontWeight = FontWeight.Bold)
                    }
                }
                if (confirmText != null && onConfirm != null) {
                    GlassButton(
                        onClick = onConfirm,
                        colors = ButtonDefaults.buttonColors(containerColor = confirmContainerColor, contentColor = Color.White),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(confirmText, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

// 6. CHIP / TAG GLASS COMPONENT
@Composable
fun GlassChip(
    text: String,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    colorAccent: Color = BrandSecondary
) {
    val isDark = MaterialTheme.colorScheme.surface == DarkSurface
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(
                if (active) {
                    colorAccent.copy(alpha = 0.2f)
                } else {
                    if (isDark) Color.White.copy(alpha = 0.05f) else Color.Black.copy(alpha = 0.05f)
                }
            )
            .border(
                width = 1.dp,
                color = if (active) {
                    colorAccent
                } else {
                    if (isDark) Color.White.copy(alpha = 0.1f) else Color.Black.copy(alpha = 0.12f)
                },
                shape = RoundedCornerShape(999.dp)
            )
            .then(
                if (onClick != null) Modifier.clickable(
                    onClick = onClick,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = LocalIndication.current
                ) else Modifier
            )
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        Text(
            text = text,
            color = if (active) {
                if (isDark) DarkOnSurface else LightOnSurface
            } else {
                if (isDark) DarkOnSurfaceVariant else LightOnSurfaceVariant
            },
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun ThemeToggle(
    modifier: Modifier = Modifier
) {
    val isDarkSystem = androidx.compose.foundation.isSystemInDarkTheme()
    val userProfileViewModel: com.example.viewmodels.UserProfileViewModel = viewModel()
    val appTheme by com.example.viewmodels.SessionManager.instance.appTheme.collectAsState()

    val isDarkThemeActive = when (appTheme) {
        "Mine-Dark" -> true
        "Daylight" -> false
        "Oscuro" -> true
        "Claro" -> false
        "Automático (Sistema)" -> isDarkSystem
        else -> true
    }

    val iconColor = if (isDarkThemeActive) Color(0xFFFFA500) else Color(0xFF4361EE)
    val buttonBgColor = if (isDarkThemeActive) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f)
    val buttonBorderColor = if (isDarkThemeActive) Color.White.copy(alpha = 0.15f) else Color.Black.copy(alpha = 0.10f)

    IconButton(
        onClick = {
            val nextTheme = if (isDarkThemeActive) "Daylight" else "Mine-Dark"
            userProfileViewModel.setAppTheme(nextTheme)
        },
        modifier = modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(buttonBgColor)
            .border(
                width = 1.dp,
                color = buttonBorderColor,
                shape = CircleShape
            )
    ) {
        Icon(
            imageVector = if (isDarkThemeActive) Icons.Default.LightMode else Icons.Default.DarkMode,
            contentDescription = if (isDarkThemeActive) "Modo Claro" else "Modo Oscuro",
            tint = iconColor,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
fun ConnectionStatusIndicator(
    modifier: Modifier = Modifier
) {
    val coroutineScope = rememberCoroutineScope()
    val isOnline by SessionManager.instance.isOnline.collectAsState()
    val isWifi by SessionManager.instance.isWifi.collectAsState()
    val pendingCount by SessionManager.instance.pendingChangesCount.collectAsState()
    val isSyncing by SessionManager.instance.isSyncing.collectAsState()

    val isDark = MaterialTheme.colorScheme.surface == DarkSurface

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
    ) {
        // Theme Toggle Button
        ThemeToggle()

        Spacer(modifier = Modifier.width(10.dp))

        // Connection Status Pill — solo lectura de la conectividad real del dispositivo.
        // Clickeable únicamente para forzar "sincronizar ahora" la cola administrativa
        // pendiente (Maintainers) cuando ya hay conexión; ya no permite forzar el modo.
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(
                    when {
                        isSyncing -> BrandPrimary.copy(alpha = 0.15f)
                        isOnline -> if (isDark) Color(0x1A4CAF50) else Color(0x1F2E7D32)
                        else -> if (isDark) Color(0x26FFB300) else Color(0x1FFF8F00)
                    }
                )
                .border(
                    width = 1.dp,
                    color = when {
                        isSyncing -> BrandPrimary
                        isOnline -> if (isDark) Color(0x664CAF50) else Color(0x992E7D32)
                        else -> if (isDark) Color(0x66FFB300) else Color(0x99FF8F00)
                    },
                    shape = RoundedCornerShape(999.dp)
                )
                .then(
                    if (isOnline && pendingCount > 0 && !isSyncing) {
                        Modifier.clickable {
                            coroutineScope.launch { SessionManager.instance.syncPendingChanges() }
                        }
                    } else Modifier
                )
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isSyncing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(12.dp),
                    strokeWidth = 1.5.dp,
                    color = BrandPrimary
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Sincronizando...",
                    color = BrandPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            } else {
                val onlineColor = if (isDark) Color(0xFF4CAF50) else Color(0xFF2E7D32)
                val offlineColor = if (isDark) Color(0xFFFFB300) else Color(0xFFE65100)

                Icon(
                    imageVector = when {
                        !isOnline -> Icons.Default.WifiOff
                        isWifi -> Icons.Default.Wifi
                        else -> Icons.Default.SignalCellular4Bar
                    },
                    contentDescription = when {
                        !isOnline -> "Sin conexión"
                        isWifi -> "Conectado por Wi-Fi"
                        else -> "Conectado por datos móviles"
                    },
                    tint = if (isOnline) onlineColor else offlineColor,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = when {
                        !isOnline -> "Sin señal"
                        isWifi -> "Wifi"
                        else -> "Datos"
                    },
                    color = if (isOnline) {
                        if (isDark) Color(0xFF81C784) else Color(0xFF1B5E20)
                    } else {
                        if (isDark) Color(0xFFFFD54F) else Color(0xFFD84315)
                    },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )

                if (pendingCount > 0) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFE53935))
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "($pendingCount)",
                        color = Color(0xFFEF5350),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

// Modern, unified header action button
@Composable
fun HeaderActionButton(
    imageVector: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Color.Unspecified
) {
    val isDark = MaterialTheme.colorScheme.surface == DarkSurface
    val btnBgColor = if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.04f)
    val btnBorderColor = if (isDark) Color.White.copy(alpha = 0.12f) else BrandPrimary.copy(alpha = 0.15f)
    val defaultTint = if (isDark) Color.White else LightOnSurface
    val iconTint = if (tint == Color.Unspecified) defaultTint else tint

    IconButton(
        onClick = onClick,
        modifier = modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(btnBgColor)
            .border(1.dp, btnBorderColor, CircleShape)
    ) {
        Icon(
            imageVector = imageVector,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(18.dp)
        )
    }
}

// 8. SKELETON / SHIMMER LOADING PLACEHOLDERS — reemplazan al CircularProgressIndicator
// genérico que usaban las pantallas mientras cargan su primer listado, para que el estado
// de carga ya insinúe la forma real del contenido (tarjetas/listas) en vez de una pantalla
// en blanco con un spinner centrado.
@Composable
private fun rememberShimmerBrush(): Brush {
    val isDark = MaterialTheme.colorScheme.surface == DarkSurface
    val baseColor = if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.04f)
    val highlightColor = if (isDark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.10f)
    val transition = rememberInfiniteTransition(label = "shimmer")
    val translateAnim by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerTranslate"
    )
    return Brush.linearGradient(
        colors = listOf(baseColor, highlightColor, baseColor),
        start = Offset(translateAnim - 400f, 0f),
        end = Offset(translateAnim, 0f)
    )
}

/** Bloque rectangular con efecto shimmer — la unidad básica de todos los skeletons de esta pantalla. */
@Composable
fun GlassSkeletonBlock(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 6.dp
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(rememberShimmerBrush())
    )
}

/**
 * Skeleton de una tarjeta de ítem de lista (equipo, componente, usuario, documento, etc.) —
 * aproxima la forma común a esas tarjetas: ícono + 2 líneas de texto + badge, con una fila
 * opcional de botones de acción abajo.
 */
@Composable
fun GlassItemCardSkeleton(
    modifier: Modifier = Modifier,
    actionButtonCount: Int = 2,
    trailingBadge: Boolean = true
) {
    val isDark = MaterialTheme.colorScheme.surface == DarkSurface
    // Antes usaba un color sólido (0xFF13131F) hardcodeado del tema Glass antiguo, que
    // desentonaba (tono azul/púrpura) contra el fondo neutro de Señalética Industrial —
    // GlassBackground es el mismo overlay translúcido que ya usa GlassCard, así que se
    // mezcla con el fondo real de la pantalla en vez de imponer un color propio.
    val cardBg = if (isDark) GlassBackground else Color.White
    val cardBorder = if (isDark) Color.White.copy(alpha = 0.08f) else BrandPrimary.copy(alpha = 0.18f)
    val dividerColor = if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.06f)

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(1.dp, cardBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(modifier = Modifier.weight(1f)) {
                    GlassSkeletonBlock(modifier = Modifier.size(38.dp), cornerRadius = 10.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f).padding(top = 2.dp)) {
                        GlassSkeletonBlock(modifier = Modifier.fillMaxWidth(0.7f).height(14.dp))
                        Spacer(modifier = Modifier.height(8.dp))
                        GlassSkeletonBlock(modifier = Modifier.fillMaxWidth(0.4f).height(10.dp))
                    }
                }
                if (trailingBadge) {
                    Spacer(modifier = Modifier.width(8.dp))
                    GlassSkeletonBlock(modifier = Modifier.width(64.dp).height(20.dp), cornerRadius = 999.dp)
                }
            }
            if (actionButtonCount > 0) {
                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = dividerColor)
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    repeat(actionButtonCount) {
                        GlassSkeletonBlock(modifier = Modifier.weight(1f).height(36.dp), cornerRadius = 10.dp)
                    }
                }
            }
        }
    }
}

/** Lista de [GlassItemCardSkeleton] — para reemplazar el estado "Loading" de pantallas de listado. */
@Composable
fun GlassListSkeleton(
    modifier: Modifier = Modifier,
    itemCount: Int = 4,
    actionButtonCount: Int = 2,
    trailingBadge: Boolean = true
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        repeat(itemCount) {
            GlassItemCardSkeleton(actionButtonCount = actionButtonCount, trailingBadge = trailingBadge)
        }
    }
}

/** Skeleton de una tarjeta de métrica del Dashboard (GlassMetricCard/GlassMetricCardFull). */
@Composable
fun GlassMetricCardSkeleton(modifier: Modifier = Modifier) {
    GlassCard(modifier = modifier) {
        GlassSkeletonBlock(modifier = Modifier.fillMaxWidth(0.5f).height(11.dp))
        Spacer(modifier = Modifier.height(14.dp))
        GlassSkeletonBlock(modifier = Modifier.fillMaxWidth(0.3f).height(30.dp))
        Spacer(modifier = Modifier.height(10.dp))
        GlassSkeletonBlock(modifier = Modifier.fillMaxWidth(0.6f).height(11.dp))
    }
}

