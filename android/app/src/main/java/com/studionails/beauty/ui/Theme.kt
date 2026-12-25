package com.studionails.beauty.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.studionails.beauty.R

/**
 * Paleta de estudio: terracota como acento, marfil cálido de fondo,
 * espresso para contraste y champagne como tono secundario.
 */
val Paper = Color(0xFFF5EBE1)
val PaperDeep = Color(0xFFE5D3C2)
val Card = Color(0xFFFFFCF9)
val Ink = Color(0xFF2B1812)
val Soft = Color(0xFF5C4036)
val Faint = Color(0xFF7A5C50)
val Line = Color(0xFFD9C5B5)
val Accent = Color(0xFFC45C3A)
val AccentDeep = Color(0xFF9E4A2F)
val Peach = Color(0xFFEDCDB8)
val Champagne = Color(0xFFB8956A)
val Sage = Color(0xFF7A8B73)
val OnAccent = Color(0xFFFFF9F5)
val Terracota = Color(0xFFE4572E)
val RosaVino = Color(0xFFC73E54)
val Borgoña = Color(0xFF8E2A4A)
val Dorado = Color(0xFFD98E32)
val GlassTop = Color(0x66FFFFFF)
val GlassBottom = Color(0x33FFFFFF)


val Display = FontFamily(Font(R.font.fraunces))
val Sans = FontFamily(Font(R.font.sourcesans3))

private val Scheme = lightColorScheme(
    primary = Accent,
    onPrimary = OnAccent,
    primaryContainer = Peach,
    onPrimaryContainer = Ink,
    secondary = Champagne,
    onSecondary = OnAccent,
    secondaryContainer = Color(0xFFF0E4D0),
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
    outlineVariant = Color(0xFFE8D8CA),
)

private val Type = Typography(
    displayLarge = TextStyle(fontFamily = Display, fontWeight = FontWeight.Medium, fontSize = 48.sp, color = Ink),
    headlineLarge = TextStyle(fontFamily = Display, fontWeight = FontWeight.Medium, fontSize = 36.sp, color = Ink),
    headlineMedium = TextStyle(fontFamily = Display, fontWeight = FontWeight.Medium, fontSize = 28.sp, color = Ink),
    titleLarge = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = Ink),
    bodyLarge = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Normal, fontSize = 18.sp, color = Ink),
    bodyMedium = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Normal, fontSize = 16.sp, color = Ink),
    labelLarge = TextStyle(fontFamily = Sans, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Ink),
)

@Composable
fun StudioTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Scheme, typography = Type, content = content)
}
