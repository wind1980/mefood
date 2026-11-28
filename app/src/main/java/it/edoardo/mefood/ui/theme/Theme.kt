package it.edoardo.mefood.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Palette MeFood: tonalità di verde su bianco. */
object Green {
    val Deep = Color(0xFF0B4D2C)
    val Forest = Color(0xFF136F3E)
    val Leaf = Color(0xFF1E9E57)
    val Fresh = Color(0xFF4CC17A)
    val Lime = Color(0xFF9BD770)
    val Mint = Color(0xFFBEEBCF)
    val Mist = Color(0xFFEAF7EF)
    val Ink = Color(0xFF14231A)
    val Muted = Color(0xFF5C7466)

    // Colori dei nutrienti, tutti nella famiglia del verde ma distinguibili.
    val Protein = Color(0xFF136F3E)
    val Carbs = Color(0xFF7CC242)
    val Fat = Color(0xFF2BB3A0)
    val Fiber = Color(0xFF4CC17A)

    // Eccedenza e differenza rispetto all'obiettivo: l'unico colore caldo dell'app, solo per segnalare.
    val Over = Color(0xFFE08A00)
    val OverBg = Color(0xFFFFF3E0)
    val Under = Color(0xFF136F3E)
    val UnderBg = Color(0xFFE6F4EA)

    val headerBrush = Brush.linearGradient(listOf(Color(0xFF0E6B3B), Color(0xFF1E9E57), Color(0xFF52C27E)))
}

private val scheme = lightColorScheme(
    primary = Green.Leaf,
    onPrimary = Color.White,
    primaryContainer = Green.Mint,
    onPrimaryContainer = Green.Deep,
    secondary = Green.Forest,
    onSecondary = Color.White,
    secondaryContainer = Green.Mist,
    onSecondaryContainer = Green.Deep,
    tertiary = Green.Lime,
    onTertiary = Green.Deep,
    background = Color.White,
    onBackground = Green.Ink,
    surface = Color.White,
    onSurface = Green.Ink,
    surfaceVariant = Green.Mist,
    onSurfaceVariant = Green.Muted,
    surfaceTint = Green.Leaf,
    outline = Color(0xFFB7CFC0),
    outlineVariant = Color(0xFFDCEBE1),
    surfaceBright = Color.White,
    surfaceDim = Color(0xFFE3EFE7),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF6FBF8),
    surfaceContainer = Color(0xFFF1F8F4),
    surfaceContainerHigh = Color(0xFFEBF5EF),
    surfaceContainerHighest = Color(0xFFE4F1E9),
    error = Color(0xFFC62828),
)

private val base = Typography()
private val typography = Typography(
    displaySmall = base.displaySmall.copy(fontWeight = FontWeight.Bold),
    headlineLarge = base.headlineLarge.copy(fontWeight = FontWeight.Bold),
    headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.Bold),
    headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
)

private val shapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
)

val NumberStyle = TextStyle(fontSize = 40.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1).sp)

@Composable
fun MeFoodTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, typography = typography, shapes = shapes, content = content)
}
