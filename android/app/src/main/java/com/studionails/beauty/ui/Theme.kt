package com.studionails.beauty.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.studionails.beauty.R

val Paper = Color(0xFF070B24)
val PaperDeep = Color(0xFF10153A)
val Card = Color(0xCC141A3E)
val Ink = Color(0xFFF4F6FF)
val Soft = Color(0xFFB7C0E8)
val Faint = Color(0xFF8A93C0)
val Line = Color(0xFF3D4B9A)
val Accent = Color(0xFF5B8CFF)
val AccentDeep = Color(0xFF3A5FE0)
val Peach = Color(0xFF2A3158)
val Champagne = Color(0xFF9B8CFF)
val Sage = Color(0xFF5EE7C4)
val OnAccent = Color(0xFFF8FAFF)
val Terracota = Color(0xFF5B8CFF)
val RosaVino = Color(0xFFB45CFF)
val Borgoña = Color(0xFF6B4CFF)
val Dorado = Color(0xFF5EE7C4)
val GlassTop = Color(0x55FFFFFF)
val GlassBottom = Color(0x18FFFFFF)
val NeonCyan = Color(0xFF5EE7FF)
val NeonPink = Color(0xFFFF6BCB)
val NeonBlue = Color(0xFF5B8CFF)

val Display = FontFamily(Font(R.font.fraunces))
val Sans = FontFamily(Font(R.font.sourcesans3))

data class FontOption(val id: String, val label: String, val subtitle: String)

val FontCatalog = listOf(
    FontOption("default", "Estudio", "Por defecto de la app"),
    FontOption("sora", "Sora", "Sans serif · Geométrica"),
    FontOption("space_grotesk", "Space Grotesk", "Sans serif · Grotesca"),
    FontOption("manrope", "Manrope", "Sans serif · Moderna"),
    FontOption("outfit", "Outfit", "Sans serif · Geométrica"),
    FontOption("syne", "Syne", "Sans serif · Display"),
    FontOption("unbounded", "Unbounded", "Sans serif · Expandida"),
    FontOption("audiowide", "Audiowide", "Display · Tecnológica"),
    FontOption("michroma", "Michroma", "Display · Tecnológica"),
    FontOption("cinzel", "Cinzel", "Serif · Clásica"),
    FontOption("marcellus", "Marcellus", "Serif · Elegante"),
    FontOption("dancing_script", "Dancing Script", "Script · Manuscrita"),
    FontOption("sacramento", "Sacramento", "Script · Caligráfica"),
)

fun fontFamilyFor(id: String): FontFamily = when (id) {
    "sora" -> FontFamily(Font(R.font.sora))
    "space_grotesk" -> FontFamily(Font(R.font.space_grotesk))
    "manrope" -> FontFamily(Font(R.font.manrope))
    "outfit" -> FontFamily(Font(R.font.outfit))
    "syne" -> FontFamily(Font(R.font.syne))
    "unbounded" -> FontFamily(Font(R.font.unbounded))
    "audiowide" -> FontFamily(Font(R.font.audiowide))
    "michroma" -> FontFamily(Font(R.font.michroma))
    "cinzel" -> FontFamily(Font(R.font.cinzel))
    "marcellus" -> FontFamily(Font(R.font.marcellus))
    "dancing_script" -> FontFamily(Font(R.font.dancing_script))
    "sacramento" -> FontFamily(Font(R.font.sacramento))
    else -> Sans
}

fun parseUserColor(hex: String, fallback: Color = Ink): Color {
    if (hex.isBlank()) return fallback
    return runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(fallback)
}

fun softFromInk(ink: Color): Color = ink.copy(alpha = 0.72f)

val LocalAppInk = staticCompositionLocalOf { Ink }
val LocalAppSoft = staticCompositionLocalOf { Soft }
val LocalAppFont = staticCompositionLocalOf { Sans }

private fun baseScheme(ink: Color, soft: Color) = darkColorScheme(
    primary = Accent,
    onPrimary = OnAccent,
    primaryContainer = Peach,
    onPrimaryContainer = ink,
    secondary = Champagne,
    onSecondary = OnAccent,
    secondaryContainer = Color(0xFF252B55),
    onSecondaryContainer = ink,
    tertiary = Sage,
    onTertiary = OnAccent,
    background = Paper,
    onBackground = ink,
    surface = Card,
    onSurface = ink,
    surfaceVariant = PaperDeep,
    onSurfaceVariant = soft,
    outline = Line,
    outlineVariant = Color(0xFF2A3366),
)

private fun typeFor(family: FontFamily, ink: Color, soft: Color) = Typography(
    displayLarge = TextStyle(fontFamily = family, fontWeight = FontWeight.Medium, fontSize = 48.sp, color = ink),
    headlineLarge = TextStyle(fontFamily = family, fontWeight = FontWeight.Medium, fontSize = 36.sp, color = ink),
    headlineMedium = TextStyle(fontFamily = family, fontWeight = FontWeight.Medium, fontSize = 28.sp, color = ink),
    titleLarge = TextStyle(fontFamily = family, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = ink),
    bodyLarge = TextStyle(fontFamily = family, fontWeight = FontWeight.Normal, fontSize = 18.sp, color = ink),
    bodyMedium = TextStyle(fontFamily = family, fontWeight = FontWeight.Normal, fontSize = 16.sp, color = soft),
    labelLarge = TextStyle(fontFamily = family, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = soft),
)

@Composable
fun StudioTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = baseScheme(Ink, Soft),
        typography = typeFor(Sans, Ink, Soft),
        content = content,
    )
}

@Composable
fun StudioThemePrefs(textColorHex: String, fontId: String, content: @Composable () -> Unit) {
    val ink = parseUserColor(textColorHex, Ink)
    val soft = softFromInk(ink)
    val family = fontFamilyFor(fontId)
    CompositionLocalProvider(
        LocalAppInk provides ink,
        LocalAppSoft provides soft,
        LocalAppFont provides family,
    ) {
        MaterialTheme(
            colorScheme = baseScheme(ink, soft),
            typography = typeFor(family, ink, soft),
            content = content,
        )
    }
}
