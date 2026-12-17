package io.github.sergioliste364.step0

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/*
 * Sistema de diseño de Step0.
 * - Un solo acento: verde salvia (calma). Fondo crema cálido; melocotón solo como detalle.
 * - Sin negro puro ni colores neón: todo suave y claro.
 * - Modo oscuro: profundidad con superficies más claras y bordes con alfa, no con sombras.
 * - Un solo radio (24 dp); en elementos anidados, radio interior = exterior - margen.
 * - Escala de espaciado de 4 dp: 4, 8, 12, 16, 24, 32, 48.
 */

/** Colores de la tarjeta protagonista y la pantalla de bloqueo: salvia suave en claro, verde bosque apagado en oscuro. */
class HeroColors(
    val surface: Color,
    val raised: Color,
    val content: Color,
    val muted: Color,
    val line: Color,
    val accent: Color,
    val onAccent: Color,
    val warm: Color,
)

private val LightHero = HeroColors(
    surface = Color(0xFFDCE7DA),
    raised = Color(0xFFEDF3EB),
    content = Color(0xFF213A2A),
    muted = Color(0xFF55695A),
    line = Color(0x14213A2A),
    accent = Color(0xFF4E7A5C),
    onAccent = Color.White,
    warm = Color(0xFFF2C9A8),
)

private val DarkHero = HeroColors(
    surface = Color(0xFF2E3A31),
    raised = Color(0xFF38463B),
    content = Color(0xFFE9EFE6),
    muted = Color(0xFFA9B8AB),
    line = Color(0x14FFFFFF),
    accent = Color(0xFFA8CCAF),
    onAccent = Color(0xFF1D3324),
    warm = Color(0xFFD9A98A),
)

val Ink: HeroColors
    @Composable get() = if (isSystemInDarkTheme()) DarkHero else LightHero

// Claro y cálido: crema, salvia y un toque melocotón. Nada de negro puro ni neón.
private val Light = lightColorScheme(
    primary = Color(0xFF4E7A5C),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE7DA),
    onPrimaryContainer = Color(0xFF213A2A),
    secondary = Color(0xFFB9775A),
    secondaryContainer = Color(0xFFF6E2D5),
    onSecondaryContainer = Color(0xFF4A2616),
    background = Color(0xFFF7F3EC),
    onBackground = Color(0xFF2F2B26),
    surface = Color(0xFFF7F3EC),
    onSurface = Color(0xFF2F2B26),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFCFAF6),
    surfaceContainer = Color(0xFFFFFDF9),
    surfaceContainerHigh = Color(0xFFEFE9DF),
    surfaceContainerHighest = Color(0xFFE5DDD0),
    surfaceVariant = Color(0xFFE5DDD0),
    onSurfaceVariant = Color(0xFF736B60),
    outline = Color(0xFF9A9185),
    outlineVariant = Color(0x172F2B26),
    error = Color(0xFFBF5E44),
    onError = Color.White,
    errorContainer = Color(0xFFF8E1D8),
    onErrorContainer = Color(0xFF5A2213),
)

// Oscuro cálido: marrón grisáceo, no negro.
private val Dark = darkColorScheme(
    primary = Color(0xFFA8CCAF),
    onPrimary = Color(0xFF1D3324),
    primaryContainer = Color(0xFF34473A),
    onPrimaryContainer = Color(0xFFDCE7DA),
    secondary = Color(0xFFE3AE8F),
    secondaryContainer = Color(0xFF4A3529),
    onSecondaryContainer = Color(0xFFF6E2D5),
    background = Color(0xFF201E1B),
    onBackground = Color(0xFFEEE8DF),
    surface = Color(0xFF201E1B),
    onSurface = Color(0xFFEEE8DF),
    surfaceContainerLowest = Color(0xFF1A1816),
    surfaceContainerLow = Color(0xFF252320),
    surfaceContainer = Color(0xFF2A2724),
    surfaceContainerHigh = Color(0xFF34302C),
    surfaceContainerHighest = Color(0xFF3E3A35),
    surfaceVariant = Color(0xFF3E3A35),
    onSurfaceVariant = Color(0xFFB8AFA3),
    outline = Color(0xFF8C8378),
    outlineVariant = Color(0x1AFFFFFF),
    error = Color(0xFFEC9A82),
    onError = Color(0xFF4A1A0D),
    errorContainer = Color(0xFF4A2A20),
    onErrorContainer = Color(0xFFF8E1D8),
)

val Manrope = FontFamily(
    Font(R.font.manrope_regular, FontWeight.Normal),
    Font(R.font.manrope_medium, FontWeight.Medium),
    Font(R.font.manrope_semibold, FontWeight.SemiBold),
    Font(R.font.manrope_bold, FontWeight.Bold),
    Font(R.font.manrope_extrabold, FontWeight.ExtraBold),
)

private fun style(size: Int, weight: FontWeight, line: Int, tracking: Double = 0.0) = TextStyle(
    fontFamily = Manrope,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = tracking.sp,
    // Cifras de ancho fijo: los contadores animados no bailan.
    fontFeatureSettings = "tnum",
)

private val Type = Typography(
    displayLarge = style(72, FontWeight.ExtraBold, 76, -3.0),
    displayMedium = style(56, FontWeight.ExtraBold, 60, -2.0),
    displaySmall = style(40, FontWeight.ExtraBold, 44, -1.2),
    headlineLarge = style(32, FontWeight.ExtraBold, 38, -0.8),
    headlineMedium = style(28, FontWeight.Bold, 34, -0.6),
    headlineSmall = style(24, FontWeight.Bold, 30, -0.4),
    titleLarge = style(20, FontWeight.Bold, 26, -0.2),
    titleMedium = style(16, FontWeight.Bold, 22),
    titleSmall = style(14, FontWeight.SemiBold, 20),
    bodyLarge = style(16, FontWeight.Medium, 24),
    bodyMedium = style(14, FontWeight.Medium, 20),
    bodySmall = style(12, FontWeight.Medium, 16),
    labelLarge = style(15, FontWeight.Bold, 20),
    labelMedium = style(12, FontWeight.Bold, 16, 0.2),
    labelSmall = style(11, FontWeight.Bold, 14, 0.6),
)

/** El único radio de la app. */
val Radius = 24.dp
val CardShape = RoundedCornerShape(Radius)

@Composable
fun Step0Theme(content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(Radius)
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) Dark else Light,
        typography = Type,
        shapes = Shapes(small = shape, medium = shape, large = shape, extraLarge = shape),
        content = content,
    )
}
