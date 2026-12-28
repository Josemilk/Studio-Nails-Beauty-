package com.studionails.beauty.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.studionails.beauty.R

/**
 * Paleta neón / cristal (referencia UI): fondo noche, acentos azul-violeta,
 * texto claro. Compatible con fondos personalizados.
 */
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

private val Scheme = darkColorScheme(
    primary = Accent,
    onPrimary = OnAccent,
    primaryContainer = Peach,
    onPrimaryContainer = Ink,
    secondary = Champagne,
    onSecondary = OnAccent,
    secondaryContainer = Color(0xFF252B55),
    onSecondaryContainer = Ink,
    tertiary = Sage,
    onTertiary = OnAccent,
    background = Paper,
    onBackground = Ink,
    surface = Card,
    onSurface = Ink,
    surfaceVariant = PaperDeep,
    onSurfaceVariant = Soft,
    outline = Line,
    outlineVariant = Color(0xFF2A3366),
)

private val Type = Typography(
    displayLarge = TextStyle(fontFamily = Display, fontWeight = FontWeight.Medium, fontSize = 48.sp, color = Ink),
    headlineLarge = TextStyle(fontFamily = Display, fontWeight = FontWeight.Medium, fontSize = 36.sp, color = Ink),
    headlineMedium = TextStyle(fontFamily = Display, fontWeight = FontWeight.Medium, fontSize = 28.sp, color = Ink),
    titleLarge = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = Ink),
    bodyLarge = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Normal, fontSize = 18.sp, color = Ink),
    bodyMedium = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Normal, fontSize = 16.sp, color = Soft),
    labelLarge = TextStyle(fontFamily = Sans, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Soft),
)

@Composable
fun StudioTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Scheme, typography = Type, content = content)
}
