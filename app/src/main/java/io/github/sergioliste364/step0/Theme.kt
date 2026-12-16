package io.github.sergioliste364.step0

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

// Un solo acento (verde pino, calma y foco) sobre neutros cálidos.
private val Light = lightColorScheme(
    primary = Color(0xFF1F6B52),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD3EBDF),
    onPrimaryContainer = Color(0xFF0B3527),
    background = Color(0xFFFAF8F5),
    onBackground = Color(0xFF1C1B19),
    surface = Color(0xFFFAF8F5),
    onSurface = Color(0xFF1C1B19),
    surfaceContainer = Color(0xFFF0EDE8),
    surfaceContainerHigh = Color(0xFFEAE6E0),
    surfaceContainerHighest = Color(0xFFE4E0D9),
    surfaceContainerLow = Color(0xFFF5F2EE),
    surfaceVariant = Color(0xFFE4E0D9),
    secondaryContainer = Color(0xFFD3EBDF),
    onSecondaryContainer = Color(0xFF0B3527),
    outline = Color(0xFF85817A),
    onSurfaceVariant = Color(0xFF55524D),
    outlineVariant = Color(0x1F1C1B19),
    error = Color(0xFFB3261E),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
)

// Modo oscuro: superficies más claras para dar profundidad, sin sombras.
private val Dark = darkColorScheme(
    primary = Color(0xFF8FD3B6),
    onPrimary = Color(0xFF003826),
    primaryContainer = Color(0xFF145440),
    onPrimaryContainer = Color(0xFFD3EBDF),
    background = Color(0xFF151413),
    onBackground = Color(0xFFE8E4DE),
    surface = Color(0xFF151413),
    onSurface = Color(0xFFE8E4DE),
    surfaceContainer = Color(0xFF211F1D),
    surfaceContainerHigh = Color(0xFF2B2926),
    surfaceContainerHighest = Color(0xFF363330),
    surfaceContainerLow = Color(0xFF1C1B19),
    surfaceVariant = Color(0xFF363330),
    secondaryContainer = Color(0xFF145440),
    onSecondaryContainer = Color(0xFFD3EBDF),
    outline = Color(0xFF8F8A83),
    onSurfaceVariant = Color(0xFFB9B4AC),
    outlineVariant = Color(0x29E8E4DE),
    error = Color(0xFFF2B8B5),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC),
)

/** Un solo radio en toda la app. */
private val shape = RoundedCornerShape(16.dp)

@Composable
fun Step0Theme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) Dark else Light,
        shapes = Shapes(small = shape, medium = shape, large = shape, extraLarge = shape),
        content = content,
    )
}
