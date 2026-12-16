package io.github.sergioliste364.step0.onboarding

import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.sergioliste364.step0.AppsActivity

/**
 * Asistente de primer inicio. Enseña el primer paso pendiente; al volver de Ajustes,
 * el estado se recalcula y avanza solo.
 */
@Composable
fun OnboardingScreen(
    state: PermState,
    onWelcomeSeen: () -> Unit,
    onRestrictedConfirmed: () -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val step = firstPending(state)

    Scaffold { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(24.dp)) {
            Progress(visibleSteps(state), step)
            AnimatedContent(
                targetState = step,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                modifier = Modifier.weight(1f),
                label = "paso",
            ) { current ->
                when (current) {
                    Step.WELCOME -> Page(
                        glyph = Glyph.LEAF,
                        title = "Recupera tu tiempo",
                        body = "Step0 te saca de Reels, Shorts y TikTok sin bloquear el resto de la app, " +
                            "y te deja bloquear apps o ponerles un tiempo al día.\n\n" +
                            "Todo se queda en tu móvil: Step0 no tiene acceso a Internet y no recoge ningún dato.",
                        action = "Empezar",
                        onAction = onWelcomeSeen,
                    )
                    Step.RESTRICTED -> Page(
                        glyph = Glyph.LOCK,
                        title = "Permite los ajustes restringidos",
                        body = "Como Step0 no viene de Google Play, Android protege el permiso de accesibilidad.\n\n" +
                            "1. Pulsa \"Abrir ajustes de Step0\".\n" +
                            "2. Toca el menú ⋮ de arriba a la derecha.\n" +
                            "3. Elige \"Permitir ajustes restringidos\" y confirma.\n" +
                            "4. Vuelve aquí.\n\n" +
                            "Si no ves esa opción, intenta antes el siguiente paso: Android la enseña al bloquearlo.",
                        action = "Abrir ajustes de Step0",
                        onAction = { Permissions.openAppDetails(context) },
                        secondary = "Ya lo he hecho",
                        onSecondary = onRestrictedConfirmed,
                        onLater = onClose,
                    )
                    Step.ACCESSIBILITY -> Page(
                        glyph = Glyph.EYE,
                        title = "Activa la accesibilidad",
                        body = "Es lo que permite a Step0 saber qué app tienes abierta y salir de Reels o Shorts por ti.\n\n" +
                            "En la lista, toca \"Step0\" (a veces está en \"Apps instaladas\" o \"Servicios descargados\") " +
                            "y activa el interruptor.\n\n" +
                            "Step0 no lee tus mensajes ni guarda lo que hay en pantalla.",
                        action = "Abrir accesibilidad",
                        onAction = { Permissions.openAccessibility(context) },
                        onLater = onClose,
                    )
                    Step.BATTERY -> Page(
                        glyph = Glyph.BOLT,
                        title = "Que Android no la apague",
                        body = "Para ahorrar batería, Android puede cerrar Step0 y el bloqueo dejaría de funcionar. " +
                            "Step0 casi no gasta: solo actúa cuando abres las apps que eliges." +
                            (Permissions.vendorNote()?.let { "\n\n$it" } ?: ""),
                        action = "Permitir",
                        onAction = { Permissions.requestBatteryUnrestricted(context) },
                        secondary = if (Permissions.vendorNote() != null) "Abrir ajustes de Step0" else null,
                        onSecondary = { Permissions.openAppDetails(context) },
                        onLater = onClose,
                    )
                    Step.DONE -> Page(
                        glyph = Glyph.CHECK,
                        title = "Todo listo",
                        body = "Reels, Shorts, TikTok y Facebook Reels ya están bloqueados. " +
                            "En la pantalla principal puedes elegir cuáles.\n\n" +
                            "¿Quieres además bloquear apps o ponerles un límite diario?",
                        action = "Ir a Step0",
                        onAction = onClose,
                        secondary = "Poner límites a apps",
                        onSecondary = {
                            onClose()
                            context.startActivity(Intent(context, AppsActivity::class.java))
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun Progress(steps: List<Step>, current: Step) {
    val index = steps.indexOf(current)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        steps.forEachIndexed { i, _ ->
            Box(
                Modifier
                    .weight(1f)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(
                        if (i <= index) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceContainerHighest,
                    ),
            )
        }
    }
}

@Composable
private fun Page(
    glyph: Glyph,
    title: String,
    body: String,
    action: String,
    onAction: () -> Unit,
    secondary: String? = null,
    onSecondary: () -> Unit = {},
    onLater: (() -> Unit)? = null,
) {
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 48.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            GlyphBadge(glyph)
            Spacer(Modifier.height(8.dp))
            Text(title, style = MaterialTheme.typography.headlineMedium)
            Text(body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Button(onClick = onAction, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(action) }
        if (secondary != null) {
            TextButton(onClick = onSecondary, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(secondary) }
        }
        if (onLater != null) {
            TextButton(onClick = onLater, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text("Más tarde", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private enum class Glyph { LEAF, LOCK, EYE, BOLT, CHECK }

/** Icono de línea dibujado a mano: mismo grosor en todos, un solo color. */
@Composable
private fun GlyphBadge(glyph: Glyph) {
    val color = MaterialTheme.colorScheme.primary
    Box(
        Modifier.size(72.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(32.dp)) { drawGlyph(glyph, color) }
    }
}

private fun DrawScope.drawGlyph(glyph: Glyph, color: Color) {
    val w = size.width
    val stroke = Stroke(width = w * 0.09f, cap = StrokeCap.Round)
    fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
        drawLine(color, Offset(x1 * w, y1 * w), Offset(x2 * w, y2 * w), stroke.width, StrokeCap.Round)
    when (glyph) {
        Glyph.LEAF -> {
            drawArc(color, 180f, 180f, false, Offset(0.1f * w, 0.1f * w), size * 0.8f, style = stroke)
            line(0.5f, 0.1f, 0.5f, 0.95f)
            line(0.5f, 0.55f, 0.75f, 0.35f)
        }
        Glyph.LOCK -> {
            drawRoundRect(color, Offset(0.15f * w, 0.45f * w), size.copy(0.7f * w, 0.5f * w), style = stroke)
            drawArc(color, 180f, 180f, false, Offset(0.28f * w, 0.1f * w), size.copy(0.44f * w, 0.6f * w), style = stroke)
        }
        Glyph.EYE -> {
            drawOval(color, Offset(0.05f * w, 0.25f * w), size.copy(0.9f * w, 0.5f * w), style = stroke)
            drawCircle(color, 0.12f * w, center, style = stroke)
        }
        Glyph.BOLT -> {
            line(0.6f, 0.05f, 0.3f, 0.55f)
            line(0.3f, 0.55f, 0.7f, 0.45f)
            line(0.7f, 0.45f, 0.4f, 0.95f)
        }
        Glyph.CHECK -> {
            line(0.15f, 0.55f, 0.4f, 0.8f)
            line(0.4f, 0.8f, 0.85f, 0.25f)
        }
    }
}
