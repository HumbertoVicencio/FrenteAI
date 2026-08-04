package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Lumina 2026 - Enterprise Mining Aesthetic Colors
val BrandPrimary = Color(0xFF4361EE) // Neon Blue
val BrandSecondary = Color(0xFF5BD5FC) // Cyan Blue
val BrandTertiary = Color(0xFFFFA500) // Mining Amber / Gold

// Dark Scheme Theme
val DarkBackground = Color(0xFF13131B) // Deep space background canvas
val DarkSurface = Color(0xFF13131B)
val DarkSurfaceDim = Color(0xFF13131B)
val DarkSurfaceBright = Color(0xFF393841)

val DarkSurfaceContainerLowest = Color(0xFF0D0D15)
val DarkSurfaceContainerLow = Color(0xFF1B1B23)
val DarkSurfaceContainer = Color(0xFF1F1F27)
val DarkSurfaceContainerHigh = Color(0xFF292932)
val DarkSurfaceContainerHighest = Color(0xFF34343D)

val DarkOnSurface = Color(0xFFE4E1ED)
val DarkOnSurfaceVariant = Color(0xFFC4C5D7)
val DarkOutline = Color(0xFF8E8FA1)
val DarkOutlineVariant = Color(0xFF444655)

val DarkPrimary = Color(0xFFBAC3FF)
val DarkOnPrimary = Color(0xFF00218D)
val DarkPrimaryContainer = Color(0xFF4361EE)
val DarkOnPrimaryContainer = Color(0xFFF4F2FF)

val DarkSecondary = Color(0xFF5BD5FC)
val DarkOnSecondary = Color(0xFF003543)
val DarkSecondaryContainer = Color(0xFF00A3C8)
val DarkOnSecondaryContainer = Color(0xFF003341)

// Gradient Helpers
val GradientStart = Color(0xFF1A1A2E) // Deep Space blue-grey
val GradientEnd = Color(0xFF12121A) // Almost pure black

// Glassmorphism border and glows
val GlassBorderTopLeft = Color(0x26FFFFFF) // White 15%
val GlassBorderBottomRight = Color(0x05FFFFFF) // White 2%
val GlassBackground = Color(0x0EFFFFFF) // White 5%
val GlowingBlue = Color(0x334361EE) // Blue 20%
val ActivePillBg = Color(0x1B4361EE) // Semi-transparent blue for active list item

// Light Scheme Theme (Fallback/Contrasting light theme)
val LightBackground = Color(0xFFF6F6FA)
val LightSurface = Color(0xFFFFFFFF)
val LightOnSurface = Color(0xFF1A1A22)
val LightOnSurfaceVariant = Color(0xFF4A4A58)
val LightPrimary = Color(0xFF4361EE)
val LightOnPrimary = Color(0xFFFFFFFF)
val LightPrimaryContainer = Color(0xFFDEE1FF)
val LightOnPrimaryContainer = Color(0xFF001159)
val LightOutline = Color(0xFF757585)
val LightOutlineVariant = Color(0xFFC5C5D5)
val LightSecondary = Color(0xFF006680)
val LightOnSecondary = Color(0xFFFFFFFF)

// ---- Sistema "Señalética Industrial" (Fase 1 del rediseño) ----
// Tokens exactos del prototipo de Claude Design. NO se mapean a
// darkColorScheme()/lightColorScheme() de Theme.kt ni a MaterialTheme.typography:
// los componentes nuevos (SignageComponents.kt) los leen directamente, con el mismo
// patrón `val isDark = MaterialTheme.colorScheme.surface == DarkSurface` que ya usa
// todo GlassComponents.kt, para respetar el toggle de tema manual de la app.
// data class (no dos `object` separados) a propósito: permite escribir
// `val c = if (isDark) SignageDark else SignageLight` una sola vez por componente
// en vez de repetir el condicional para cada campo individual.
data class SignageColorTokens(
    val bg: Color,
    val panel: Color,
    val panel2: Color,
    val ink: Color,
    val ink2: Color,
    val ink3: Color,
    val line: Color, // línea 1px
    val line2: Color, // borde más marcado
    val signal: Color,
    val signalInk: Color,
    val signalSoft: Color,
    val ai: Color,
    val aiSoft: Color,
    val ok: Color,
    val okSoft: Color,
    val okInk: Color,
    val warn: Color,
    val bad: Color,
    val badInk: Color,
    val paper: Color,
    val paperInk: Color,
    val paper2: Color
)

val SignageLight = SignageColorTokens(
    bg = Color(0xFFF2F0EB),
    panel = Color(0xFFFFFFFF),
    panel2 = Color(0xFFE7E3DB),
    ink = Color(0xFF141210),
    ink2 = Color(0xFF57514A),
    ink3 = Color(0xFF66605A),
    line = Color(0x21141210), // 13%
    line2 = Color(0x47141210), // 28%
    signal = Color(0xFFA94F00),
    signalInk = Color(0xFFFFFFFF),
    signalSoft = Color(0x1AA94F00),
    ai = Color(0xFF1C5C7A),
    aiSoft = Color(0x1A1C5C7A),
    ok = Color(0xFF1E6B45),
    okSoft = Color(0x1A1E6B45),
    okInk = Color(0xFFFFFFFF),
    warn = Color(0xFF8A5A00),
    bad = Color(0xFFA32D1F),
    badInk = Color(0xFFFFFFFF),
    paper = Color(0xFFFFFFFF),
    paperInk = Color(0xFF141210),
    paper2 = Color(0xFFEFEDE8)
)

val SignageDark = SignageColorTokens(
    bg = Color(0xFF141312),
    panel = Color(0xFF1C1B19),
    panel2 = Color(0xFF262421),
    ink = Color(0xFFF4F1EB),
    ink2 = Color(0xFFADA69D),
    ink3 = Color(0xFF938C82),
    line = Color(0x24F4F1EB), // 14%
    line2 = Color(0x4DF4F1EB), // 30%
    signal = Color(0xFFFF9524),
    signalInk = Color(0xFF1A1408),
    signalSoft = Color(0x24FF9524),
    ai = Color(0xFF77C4E4),
    aiSoft = Color(0x2477C4E4),
    ok = Color(0xFF5CC98F),
    okSoft = Color(0x245CC98F),
    okInk = Color(0xFF0C1A13),
    warn = Color(0xFFE3AC42),
    bad = Color(0xFFFF8574),
    badInk = Color(0xFF2A0C06),
    paper = Color(0xFF191A1C),
    paperInk = Color(0xFFE9E7E3),
    paper2 = Color(0xFF232527)
)
