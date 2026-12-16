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
 * - Un solo acento: lima (foco, energía tranquila). Verde oliva oscuro en modo claro para el contraste.
 * - Neutros ligeramente verdosos, para que el acento se integre.
 * - Modo oscuro: profundidad con superficies más claras y bordes con alfa, no con sombras.
 * - Un solo radio (24 dp); en elementos anidados, radio interior = exterior - margen.
 * - Escala de espaciado de 4 dp: 4, 8, 12, 16, 24, 32, 48.
 */

/** Lima del acento. También se usa en la tarjeta principal, que es oscura en ambos modos. */
val Lime = Color(0xFFC6F16D)

/** Tarjeta "tinta": la pieza protagonista del panel, oscura en los dos modos (como una tarjeta bancaria). */
object Ink {
    val surface = Color(0xFF111412)
    val raised = Color(0xFF1C211E)
    val content = Color(0xFFF1F4EE)
    val muted = Color(0xFF98A29A)
    val line = Color(0x1AFFFFFF)
}

private val Light = lightColorScheme(
    primary = Color(0xFF3D5F10),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDDF5AE),
    onPrimaryContainer = Color(0xFF172503),
    secondary = Color(0xFF3D5F10),
    secondaryContainer = Color(0xFFE6EDDC),
    onSecondaryContainer = Color(0xFF1A2316),
    background = Color(0xFFF2F3EE),
    onBackground = Color(0xFF111412),
    surface = Color(0xFFF2F3EE),
    onSurface = Color(0xFF111412),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFAFBF7),
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFE9EBE4),
    surfaceContainerHighest = Color(0xFFDFE2DA),
    surfaceVariant = Color(0xFFDFE2DA),
    onSurfaceVariant = Color(0xFF59625B),
    outline = Color(0xFF7D867F),
    outlineVariant = Color(0x14111412),
    error = Color(0xFFB4321F),
    onError = Color.White,
    errorContainer = Color(0xFFFCE3DD),
    onErrorContainer = Color(0xFF4A0F06),
)

private val Dark = darkColorScheme(
    primary = Lime,
    onPrimary = Color(0xFF172503),
    primaryContainer = Color(0xFF2B3B12),
    onPrimaryContainer = Color(0xFFDDF5AE),
    secondary = Lime,
    secondaryContainer = Color(0xFF232A20),
    onSecondaryContainer = Color(0xFFDCE5D4),
    background = Color(0xFF0B0D0C),
    onBackground = Color(0xFFEEF1EB),
    surface = Color(0xFF0B0D0C),
    onSurface = Color(0xFFEEF1EB),
    surfaceContainerLowest = Color(0xFF080A09),
    surfaceContainerLow = Color(0xFF121513),
    surfaceContainer = Color(0xFF161A18),
    surfaceContainerHigh = Color(0xFF1F2421),
    surfaceContainerHighest = Color(0xFF29302B),
    surfaceVariant = Color(0xFF29302B),
    onSurfaceVariant = Color(0xFF9AA39C),
    outline = Color(0xFF6F7871),
    outlineVariant = Color(0x17FFFFFF),
    error = Color(0xFFFF8F7C),
    onError = Color(0xFF3A0B04),
    errorContainer = Color(0xFF3B1711),
    onErrorContainer = Color(0xFFFFDAD2),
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
