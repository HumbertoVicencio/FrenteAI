package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SignalCellular4Bar
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.ChatSessionEntity
import com.example.models.Document
import com.example.ui.theme.*
import com.example.viewmodels.SessionManager

// ---------------------------------------------------------------------------
// Sistema visual "Señalética Industrial" (Fase 1 del rediseño): equivalentes
// conceptuales 1:1 a GlassComponents.kt para que migrar pantallas futuras sea
// mecánico. Bordes de 1px, esquinas casi rectas, sin blur/sombra. Cada
// componente replica el mismo patrón de detección de tema que usa Glass hoy
// (`MaterialTheme.colorScheme.surface == DarkSurface`, no isSystemInDarkTheme(),
// para respetar el toggle manual de tema de la app) y resuelve sus colores
// desde SignageLight/SignageDark (ver Color.kt).
// ---------------------------------------------------------------------------

@Composable
internal fun signageTokens(): SignageColorTokens {
    val isDark = MaterialTheme.colorScheme.surface == DarkSurface
    return if (isDark) SignageDark else SignageLight
}

/** Texto pequeño IBM Plex Mono en mayúsculas con letter-spacing — etiquetas de
 * campo, eyebrows, timestamps. Equivalente al estilo que Glass repite a mano. */
@Composable
fun SignageLabel(
    text: String,
    modifier: Modifier = Modifier,
    color: Color? = null,
    fontSize: TextUnit = 10.sp,
    fontWeight: FontWeight = FontWeight.SemiBold,
    lineHeight: TextUnit = TextUnit.Unspecified
) {
    val c = signageTokens()
    Text(
        text = text.uppercase(),
        modifier = modifier,
        color = color ?: c.ink3,
        fontFamily = PlexMonoFontFamily,
        fontWeight = fontWeight,
        fontSize = fontSize,
        letterSpacing = 1.4.sp,
        lineHeight = lineHeight
    )
}

/** Franja diagonal tipo cinta de seguridad (repeating-linear-gradient del
 * prototipo) — motivo de señalética industrial. Se usa como remate superior de
 * pantalla (Login) o como acento lateral en tarjetas destacadas. */
@Composable
fun SignageHazardStripe(
    color: Color,
    modifier: Modifier = Modifier,
    stripeWidth: Dp = 9.dp
) {
    Box(
        modifier = modifier.drawWithCache {
            val stripePx = stripeWidth.toPx()
            val brush = Brush.linearGradient(
                colorStops = arrayOf(
                    0f to color,
                    0.5f to color,
                    0.5f to Color.Transparent,
                    1f to Color.Transparent
                ),
                start = Offset(0f, 0f),
                end = Offset(stripePx, stripePx),
                tileMode = TileMode.Repeated
            )
            onDrawBehind { drawRect(brush) }
        }
    )
}

/** Equivalente simple de GlassGradientBackground: fondo plano, sin gradiente ni blur. */
@Composable
fun SignageBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val c = signageTokens()
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(c.bg),
        content = content
    )
}

/** Panel plano con borde de 1px y radio casi recto. Barra de acento de color
 * opcional en el borde izquierdo (usada para estado ok/warn/ai/signal). */
@Composable
fun SignageCard(
    modifier: Modifier = Modifier,
    accentColor: Color? = null,
    cornerRadius: Dp = 3.dp,
    contentPadding: Dp = 16.dp,
    backgroundColor: Color? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = signageTokens()
    Row(
        modifier = modifier
            .height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(cornerRadius))
            .background(backgroundColor ?: c.panel)
            .border(1.dp, c.line, RoundedCornerShape(cornerRadius))
    ) {
        if (accentColor != null) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .background(accentColor)
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(contentPadding),
            content = content
        )
    }
}

/**
 * Contenedor tipo "lista agrupada" (calco del prototipo): un solo panel con borde y esquinas
 * redondeadas que envuelve varias filas, separadas entre sí por una línea de 1px en vez de
 * cada una siendo su propia card independiente con espacio alrededor. Nacido en el Dashboard
 * del técnico (Fase 1), ahora también lo usa el panel de historial del Chat (Fase 2).
 */
@Composable
fun SignageGroupedCard(itemCount: Int, content: @Composable (Int) -> Unit) {
    val c = signageTokens()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(3.dp))
            .background(c.panel)
            .border(1.dp, c.line, RoundedCornerShape(3.dp))
    ) {
        for (index in 0 until itemCount) {
            content(index)
            if (index < itemCount - 1) {
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.line))
            }
        }
    }
}

/** Punto de color + etiqueta IBM Plex Mono mayúscula sobre fondo suave —
 * estados tipo "EN EL TELÉFONO"/"PENDIENTE"/conexión. */
@Composable
fun SignageStatusChip(
    text: String,
    color: Color,
    softColor: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(2.dp))
            .background(softColor)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .background(color)
        )
        Spacer(modifier = Modifier.width(6.dp))
        SignageLabel(text = text, color = color, fontSize = 10.sp)
    }
}

/** Chip disparador de un selector (DropdownMenu) — patrón "EQUIPO"/"COMPONENTE" del Chat,
 * ahora también usado por el selector de categoría de Biblioteca (evita el scroll horizontal
 * de una fila de chips cuando hay muchas categorías). `value` nulo muestra el placeholder en
 * estilo neutro; no-nulo muestra la etiqueta + valor en estilo activo (fondo/borde/texto de
 * acento) — para selectores que siempre tienen algo elegido (p.ej. "Todas" por defecto), pasar
 * siempre un `value` no nulo. El contenido del `DropdownMenu` lo arma el llamador. */
@Composable
fun SignageFilterChip(
    label: String,
    value: String?,
    placeholder: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    minHeight: Dp = 40.dp,
    labelFontSize: TextUnit = 9.sp,
    valueFontSize: TextUnit = 12.sp,
    iconSize: Dp = 16.dp,
    dropdownContent: @Composable () -> Unit
) {
    val c = signageTokens()
    Box {
        Row(
            modifier = modifier
                .heightIn(min = minHeight)
                .clip(RoundedCornerShape(2.dp))
                .background(if (value != null) c.signalSoft else c.panel)
                .border(1.dp, if (value != null) c.signal else c.line2, RoundedCornerShape(2.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            // SpaceBetween en vez de weight(): weight() exige que el Row tenga un ancho acotado,
            // y este mismo componente lo usa el Chat dentro de una fila con scroll horizontal
            // (ancho no acotado) — SpaceBetween no tiene ese requisito: si no sobra espacio
            // (caso compacto del Chat) se comporta igual que Start, y si el Row se estira con
            // fillMaxWidth() (caso Biblioteca) empuja la flecha al borde derecho.
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (value != null) {
                    SignageLabel(text = label, color = c.signal, fontSize = labelFontSize)
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = value ?: placeholder,
                    color = if (value != null) c.ink else c.ink3,
                    fontFamily = PlexSansFontFamily,
                    fontSize = valueFontSize,
                    fontWeight = if (value != null) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                Icons.Default.ArrowDropDown,
                contentDescription = null,
                tint = if (value != null) c.signal else c.ink3,
                modifier = Modifier.padding(start = 4.dp).size(iconSize)
            )
        }
        dropdownContent()
    }
}

/** Campo con borde plano y SignageLabel encima (patrón "CORREO ELECTRÓNICO"
 * del prototipo) — reemplazo de GlassTextField. */
@Composable
fun SignageTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    leadingIcon: ImageVector? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    trailingContent: @Composable (() -> Unit)? = null,
    showLabel: Boolean = true,
    keyboardActions: KeyboardActions = KeyboardActions.Default
) {
    val c = signageTokens()
    Column(modifier = modifier) {
        if (showLabel) {
            SignageLabel(text = label)
            Spacer(modifier = Modifier.height(8.dp))
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            textStyle = TextStyle(
                fontFamily = PlexSansFontFamily,
                fontSize = 17.sp,
                color = c.ink
            ),
            cursorBrush = SolidColor(c.signal),
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .border(1.dp, c.line2, RoundedCornerShape(3.dp))
                .background(c.panel, RoundedCornerShape(3.dp))
                .padding(horizontal = 16.dp),
            decorationBox = { innerTextField ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (leadingIcon != null) {
                        Icon(
                            imageVector = leadingIcon,
                            contentDescription = null,
                            tint = c.ink3,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        if (value.isEmpty() && placeholder.isNotEmpty()) {
                            Text(
                                text = placeholder,
                                color = c.ink3,
                                fontFamily = PlexSansFontFamily,
                                fontSize = 17.sp
                            )
                        }
                        innerTextField()
                    }
                    trailingContent?.invoke()
                }
            }
        )
    }
}

enum class SignageButtonVariant { Primary, Secondary, Ai, Destructive, Ok }

/** Botón mayúsculas Archivo 700, alto mínimo 64dp (targets grandes para
 * terreno). Reemplazo de GlassButton/GlassOutlinedButton. */
@Composable
fun SignageButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: SignageButtonVariant = SignageButtonVariant.Primary,
    enabled: Boolean = true,
    isLoading: Boolean = false
) {
    val c = signageTokens()
    val (bg, border, contentColor) = when (variant) {
        SignageButtonVariant.Primary -> Triple(c.signal, null, c.signalInk)
        SignageButtonVariant.Secondary -> Triple(Color.Transparent, c.line2, c.ink)
        SignageButtonVariant.Ai -> Triple(c.aiSoft, c.ai, c.ai)
        SignageButtonVariant.Destructive -> Triple(Color.Transparent, c.bad, c.bad)
        SignageButtonVariant.Ok -> Triple(c.ok, null, c.okInk)
    }
    Row(
        modifier = modifier
            .heightIn(min = 64.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(if (enabled) bg else c.panel2)
            .then(if (border != null) Modifier.border(1.dp, border, RoundedCornerShape(3.dp)) else Modifier)
            .clickable(enabled = enabled && !isLoading, onClick = onClick)
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = if (enabled) contentColor else c.ink3
            )
        } else {
            Text(
                text = text.uppercase(),
                color = if (enabled) contentColor else c.ink3,
                fontFamily = ArchivoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                letterSpacing = 1.sp
            )
        }
    }
}

/** Panel plano con barra superior de 4px de color de acento, sin blur.
 * Reemplazo minimalista de GlassAlertDialog para esta fase (sin variantes de
 * ícono/spinner dedicado todavía — no hay consumidor en Login/Dashboard). */
@Composable
fun SignageAlertDialog(
    title: String,
    message: String,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color? = null,
    confirmText: String? = null,
    onConfirm: (() -> Unit)? = null,
    dismissText: String? = null
) {
    val c = signageTokens()
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismissRequest,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(c.panel)
                .border(1.dp, c.line2, RoundedCornerShape(3.dp))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(accentColor ?: c.signal)
            )
            Column(modifier = Modifier.padding(20.dp, 20.dp, 20.dp, 16.dp)) {
                Text(
                    text = title,
                    color = c.ink,
                    fontFamily = ArchivoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = message,
                    color = c.ink2,
                    fontFamily = PlexSansFontFamily,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
                if (confirmText != null || dismissText != null) {
                    Spacer(modifier = Modifier.height(20.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (dismissText != null) {
                            SignageButton(
                                text = dismissText,
                                onClick = onDismissRequest,
                                variant = SignageButtonVariant.Secondary,
                                modifier = Modifier.weight(1f).heightIn(min = 52.dp)
                            )
                        }
                        if (confirmText != null && onConfirm != null) {
                            SignageButton(
                                text = confirmText,
                                onClick = onConfirm,
                                modifier = Modifier.weight(1f).heightIn(min = 52.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Contenedor de formulario modal plano (alta/edición de Equipo/Componente/Categoría, etc.):
 * barra superior de 4px de acento + Column con padding para título/campos/botones — mismo
 * lenguaje visual que SignageAlertDialog pero sin título/mensaje fijos, para formularios con
 * varios campos armados por el llamador. Reemplazo de GlassDialogContainer para esta fase. */
@Composable
fun SignageFormDialogContainer(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = signageTokens()
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismissRequest,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 480.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(c.panel)
                .border(1.dp, c.line2, RoundedCornerShape(3.dp))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(accentColor ?: c.signal)
            )
            Column(modifier = Modifier.padding(20.dp), content = content)
        }
    }
}

/** Diálogo de carga estándar de toda la app (Señalética Industrial): anillo de progreso con
 * la marca "Perno" al centro (mismo logo que el ícono de la app), + título/subtítulo. Antes
 * cada pantalla armaba su propio diálogo de "cargando" a mano (algunas con logo — las Glass,
 * vía GlassLogoSpinner —, otras sin nada, solo texto) — este es el único que debería usarse
 * de acá en adelante para cualquier acción bloqueante (abrir un PDF, guardar un formulario,
 * elegir una faena), para que la marca aparezca siempre igual en toda la app.
 * `onCancel` es opcional: solo lo usan los flujos que de verdad permiten cancelar (ej.
 * descarga de PDF en el chat); si no se pasa, el diálogo no se puede cerrar tocando afuera. */
@Composable
fun SignageLoadingDialog(
    title: String,
    subtitle: String,
    onCancel: (() -> Unit)? = null,
    cancelText: String = "Cancelar"
) {
    val c = signageTokens()
    androidx.compose.ui.window.Dialog(onDismissRequest = { onCancel?.invoke() }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(3.dp))
                .background(c.panel)
                .border(1.dp, c.line2, RoundedCornerShape(3.dp)),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(modifier = Modifier.fillMaxWidth().height(4.dp).background(c.signal))
            Column(modifier = Modifier.padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(modifier = Modifier.size(64.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(modifier = Modifier.fillMaxSize(), color = c.signal, strokeWidth = 2.5.dp)
                    Image(
                        painter = painterResource(R.drawable.ic_logo_frenteai),
                        contentDescription = null,
                        modifier = Modifier.size(32.dp)
                    )
                }
                Spacer(modifier = Modifier.height(18.dp))
                Text(text = title, color = c.ink, fontFamily = ArchivoFontFamily, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = subtitle,
                    color = c.ink2,
                    fontFamily = PlexSansFontFamily,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
                if (onCancel != null) {
                    Spacer(modifier = Modifier.height(18.dp))
                    Text(
                        text = cancelText.uppercase(),
                        color = c.ink3,
                        fontFamily = PlexMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        letterSpacing = 1.sp,
                        modifier = Modifier.clickable(onClick = onCancel).padding(8.dp)
                    )
                }
            }
        }
    }
}

/** Ícono de menú hamburguesa de 3 barras (la última más corta y en color de acento) —
 * lenguaje visual propio de Señalética Industrial en vez del ícono Material genérico.
 * Compartido por todas las pantallas con drawer (antes cada una lo dibujaba a mano o usaba
 * Icons.Default.Menu, dando un ícono inconsistente entre pantallas). */
@Composable
fun SignageMenuIcon(modifier: Modifier = Modifier) {
    val c = signageTokens()
    Column(
        verticalArrangement = Arrangement.SpaceBetween,
        modifier = modifier.size(20.dp)
    ) {
        Box(Modifier.fillMaxWidth().height(2.dp).background(c.ink))
        Box(Modifier.fillMaxWidth().height(2.dp).background(c.ink))
        Box(Modifier.fillMaxWidth(0.65f).height(2.dp).background(c.signal))
    }
}

/** Barra superior rectangular (no píldora): menú a la izquierda, wordmark centrado
 * y chip de iniciales del usuario a la derecha (calco del prototipo) — reemplazo
 * del header dock compartido admin/técnico, ahora exclusivo del Dashboard operativo
 * del técnico. El toggle de tema y el indicador de conexión que tenía antes esta
 * barra se sacaron de acá: el primero vive en Mi Perfil (ThemeToggle ya se usa ahí),
 * el segundo ya se muestra de forma más prominente en la card de estado de sync del
 * propio Dashboard — tocar el chip de iniciales lleva a Mi Perfil. */
@Composable
fun SignageHeaderDock(
    onMenuClick: () -> Unit,
    onProfileClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = signageTokens()
    val currentUser by SessionManager.instance.currentUser.collectAsState()
    val initials = remember(currentUser) {
        (currentUser?.name.orEmpty())
            .split(" ")
            .filter { it.isNotEmpty() }
            .take(2)
            .map { it.first().uppercase() }
            .joinToString("")
            .ifEmpty { "?" }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(c.panel)
            .drawBehind {
                drawLine(
                    color = c.line,
                    start = Offset(0f, size.height),
                    end = Offset(size.width, size.height),
                    strokeWidth = 1.dp.toPx()
                )
            }
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        IconButton(onClick = onMenuClick, modifier = Modifier.align(Alignment.CenterStart)) {
            SignageMenuIcon()
        }
        Row(
            modifier = Modifier.align(Alignment.Center),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_logo_frenteai_signage),
                contentDescription = null,
                tint = c.signal,
                modifier = Modifier.width(17.dp).height(22.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "PULSO",
                color = c.signal,
                fontFamily = ArchivoFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 18.sp
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .size(40.dp)
                .clip(RoundedCornerShape(2.dp))
                .border(1.dp, c.line2, RoundedCornerShape(2.dp))
                .clickable(onClick = onProfileClick),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initials,
                color = c.ink,
                fontFamily = ArchivoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
            )
        }
    }
}

data class SignageBottomNavItem(
    val label: String,
    val icon: ImageVector,
    val route: String,
    val badgeCount: Int? = null
)

/** Barra de navegación inferior plana (calco del prototipo): reemplaza la píldora
 * flotante Glass, global para toda la app (Scaffold.bottomBar en MainActivity.kt) —
 * tab activo con indicador de 3dp arriba en color de acción y texto/ícono en ese
 * mismo color; inactivos en gris neutro. */
@Composable
fun SignageBottomNav(
    items: List<SignageBottomNavItem>,
    currentRoute: String?,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = signageTokens()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(c.panel)
            .drawBehind {
                drawLine(
                    color = c.line2,
                    start = Offset(0f, 0f),
                    end = Offset(size.width, 0f),
                    strokeWidth = 1.dp.toPx()
                )
            }
            .navigationBarsPadding()
            .height(72.dp)
    ) {
        items.forEach { item ->
            val isActive = item.route == currentRoute
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { if (!isActive) onNavigate(item.route) }
                    )
            ) {
                if (isActive) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(c.signal)
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Top
                ) {
                    Box {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.label,
                            tint = if (isActive) c.signal else c.ink3,
                            modifier = Modifier.size(22.dp)
                        )
                        if ((item.badgeCount ?: 0) > 0) {
                            // Pegado a la esquina del ícono (no flotando encima con espacio de
                            // sobra) y cuadrado en vez de círculo, acorde al lenguaje de esquinas
                            // rectas de Señalética Industrial en vez de una píldora tipo Material.
                            // size() fijo (no defaultMinSize): el line-height por defecto de
                            // PlexMonoFontFamily a 8sp es más alto que ancho, así que un tamaño
                            // "mínimo" dejaba que el texto estirara la caja en un rectángulo
                            // vertical en vez de un cuadrado — con size() fijo + lineHeight igual
                            // al fontSize el texto queda centrado sin poder crecer la caja.
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = 6.dp, y = (-4).dp)
                                    .size(13.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(c.signal),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = item.badgeCount.toString(),
                                    color = c.signalInk,
                                    fontFamily = PlexMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 8.sp,
                                    lineHeight = 8.sp
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = item.label,
                        color = if (isActive) c.signal else c.ink3,
                        fontFamily = PlexSansFontFamily,
                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}

/** Fila de documento con código + título + equipo y acceso directo al chat, para usar dentro de
 * SignageGroupedCard (lista compacta con filas separadas por línea de 1px en vez de cada una con
 * su propio margen y card independiente) — mismo patrón que ya usan "Últimos manuales abiertos"/
 * "Conversaciones recientes". */
@Composable
fun SignageDocRowCompact(
    doc: Document,
    onChatClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = signageTokens()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onChatClick)
            .padding(13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            SignageLabel(text = doc.code, color = c.signal)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = doc.title,
                color = c.ink,
                fontFamily = PlexSansFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = doc.equipment,
                color = c.ink2,
                fontFamily = PlexSansFontFamily,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(c.aiSoft),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Chat, contentDescription = "Preguntar", tint = c.ai, modifier = Modifier.size(16.dp))
        }
    }
}

/**
 * Panel lateral de historial de conversaciones (calco del prototipo): lista de sesiones
 * guardadas + botón "Nueva consulta". Se dispara desde el header del Chat y desde
 * "Conversaciones recientes" en el Dashboard del técnico — promovido a componente compartido acá
 * (antes vivía privado en SignageChatScreen.kt) porque ahora tiene un segundo consumidor real.
 * Se renderiza en MainActivity.kt como overlay del árbol raíz (no dentro del Scaffold) para que
 * ocupe el 100% del alto de la pantalla y se sobreponga al footer de navegación, tal como en el
 * prototipo — si se renderizara dentro de una pantalla normal, quedaría acotado al área de
 * contenido que el Scaffold ya le resta para la barra inferior.
 */
@Composable
fun SignageChatHistoryPanel(
    visible: Boolean,
    sessions: List<ChatSessionEntity>,
    activeSessionId: String?,
    onSelect: (String) -> Unit,
    onDelete: (String) -> Unit,
    onNewSession: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = signageTokens()
    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
            )
        }
        AnimatedVisibility(
            visible = visible,
            enter = slideInHorizontally(initialOffsetX = { it }),
            exit = slideOutHorizontally(targetOffsetX = { it }),
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            Column(
                modifier = Modifier
                    .width(330.dp)
                    .fillMaxHeight()
                    .background(c.panel)
                    .drawBehind {
                        drawLine(color = c.line2, start = Offset(0f, 0f), end = Offset(0f, size.height), strokeWidth = 1.dp.toPx())
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .statusBarsPadding()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawBehind {
                            drawLine(color = c.line, start = Offset(0f, size.height), end = Offset(size.width, size.height), strokeWidth = 1.dp.toPx())
                        }
                        .padding(start = 20.dp, top = 20.dp, end = 16.dp, bottom = 14.dp)
                ) {
                    Text(
                        text = "Conversaciones",
                        color = c.ink,
                        fontFamily = ArchivoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 19.sp
                    )
                    Spacer(modifier = Modifier.height(5.dp))
                    SignageLabel(text = "Guardadas en el teléfono", fontSize = 10.sp)
                }

                if (sessions.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No tienes consultas guardadas.",
                            color = c.ink3,
                            fontFamily = PlexSansFontFamily,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        itemsIndexed(sessions, key = { _, session -> session.id }) { index, session ->
                            SignageChatHistoryRow(
                                session = session,
                                isActive = session.id == activeSessionId,
                                onClick = { onSelect(session.id) },
                                onDelete = { onDelete(session.id) }
                            )
                            if (index < sessions.lastIndex) {
                                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.line))
                            }
                        }
                    }
                }

                SignageButton(
                    text = "Nueva consulta",
                    onClick = onNewSession,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun SignageChatHistoryRow(
    session: ChatSessionEntity,
    isActive: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val c = signageTokens()
    val dateStr = remember(session.timestamp) {
        java.text.SimpleDateFormat("dd/MM/yyyy HH:mm", java.util.Locale.getDefault())
            .format(java.util.Date(session.timestamp))
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .background(if (isActive) c.signalSoft else c.panel)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = session.title,
                color = c.ink,
                fontFamily = PlexSansFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                lineHeight = 19.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(5.dp))
            SignageLabel(text = dateStr, fontSize = 10.sp)
        }
        // Botón de eliminar sesión sacado de acá a pedido — queda pendiente decidir dónde
        // vivirá esa acción (long-press, swipe, otro lugar); onDelete se mantiene en la
        // firma para que sea un cambio de una línea volver a exponerlo.
    }
}
