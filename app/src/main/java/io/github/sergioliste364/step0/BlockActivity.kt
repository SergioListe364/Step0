package io.github.sergioliste364.step0

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.sergioliste364.step0.limits.formatMinutes

/** Pantalla que tapa una app bloqueada o con el límite de hoy agotado. Clara y tranquila. */
class BlockActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val pkg = intent.getStringExtra(EXTRA_PKG).orEmpty()
        val vertical = intent.getBooleanExtra(EXTRA_VERTICAL, false)
        val limitReached = intent.getBooleanExtra(EXTRA_LIMIT_REACHED, false)
        val used = intent.getLongExtra(EXTRA_USED_MS, 0)
        val label = appLabel(this, pkg)
        val kind = when {
            vertical -> Kind.VERTICAL
            limitReached -> Kind.LIMIT
            else -> Kind.BLOCKED
        }
        // En contenido vertical la app sigue permitida: "Vale" te devuelve a ella, ya fuera del vídeo.
        val leave: () -> Unit = if (vertical) ::finishAndRemoveTask else ::goHome

        setContent {
            Step0Theme {
                BackHandler { leave() }
                BlockScreen(pkg, label, kind, used, leave)
            }
        }
    }

    private fun goHome() {
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finishAndRemoveTask()
    }

    /**
     * Fuera de la vista no pinta nada, y si se quedara en recientes alguien podría deslizarla:
     * en muchas marcas eso cierra Step0 a la fuerza y Android le apaga la accesibilidad.
     */
    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) finishAndRemoveTask()
    }

    companion object {
        const val EXTRA_PKG = "pkg"
        const val EXTRA_LIMIT_REACHED = "limit_reached"
        const val EXTRA_USED_MS = "used_ms"
        const val EXTRA_VERTICAL = "vertical"
    }
}

private enum class Kind { VERTICAL, BLOCKED, LIMIT }

/** Una respiración: 4 s inhalar, 4 s exhalar. */
private const val BREATH_MS = 4000

@Composable
private fun BlockScreen(pkg: String, label: String, kind: Kind, usedMs: Long, onLeave: () -> Unit) {
    val ink = Ink
    Column(
        Modifier
            .fillMaxSize()
            .background(ink.surface)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 8.dp).enter(0),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        ) {
            GlyphIcon(Glyph.SHIELD, ink.accent, size = 16.dp)
            Text("Step0", style = MaterialTheme.typography.labelMedium, color = ink.muted)
        }

        Spacer(Modifier.weight(1f))
        Breathing(pkg, label, Modifier.enter(1))
        Spacer(Modifier.height(32.dp))

        Column(
            Modifier.enter(2),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                when (kind) {
                    Kind.VERTICAL -> "Enfócate"
                    Kind.BLOCKED -> "Ahora no es el momento"
                    Kind.LIMIT -> "Se te acabó el tiempo"
                },
                style = MaterialTheme.typography.headlineLarge,
                color = ink.content,
                textAlign = TextAlign.Center,
            )
            Text(
                when (kind) {
                    Kind.VERTICAL -> "Ahora no es el momento para vídeos cortos."
                    Kind.BLOCKED -> "$label está bloqueada."
                    Kind.LIMIT -> "Hoy ya has usado ${formatMinutes(usedMs)} de $label. Mañana más."
                },
                style = MaterialTheme.typography.bodyLarge,
                color = ink.muted,
                textAlign = TextAlign.Center,
            )
        }

        Spacer(Modifier.weight(1f))

        Spacer(Modifier.height(16.dp))
        PrimaryButton(
            if (kind == Kind.VERTICAL) "Vale" else "Volver al inicio",
            onLeave,
            Modifier.fillMaxWidth().enter(4),
            container = ink.accent,
            content = ink.onAccent,
        )
    }
}

/**
 * Círculos que se expanden al inhalar y se recogen al exhalar, con la app en el centro.
 * Invita a parar unos segundos en vez de insistir.
 */
@Composable
private fun Breathing(pkg: String, label: String, modifier: Modifier = Modifier) {
    val ink = Ink
    val breath = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        while (true) {
            breath.animateTo(1f, tween(BREATH_MS, easing = FastOutSlowInEasing))
            breath.animateTo(0f, tween(BREATH_MS, easing = FastOutSlowInEasing))
        }
    }

    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(24.dp)) {
        Box(Modifier.size(220.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val b = breath.value
                val r = size.minDimension / 2
                // Tres capas con distinto retardo aparente: una ola suave.
                for (i in 0..2) {
                    val k = (b - i * 0.12f).coerceIn(0f, 1f)
                    val radius = r * (0.42f + 0.5f * k - i * 0.08f)
                    drawCircle(ink.accent.copy(alpha = 0.05f + 0.04f * (2 - i)), radius)
                }
                drawCircle(
                    Brush.radialGradient(listOf(ink.accent.copy(alpha = 0.18f * b), Color.Transparent), center, r),
                    r,
                )
                drawCircle(ink.accent.copy(alpha = 0.25f + 0.25f * b), r * (0.38f + 0.12f * b), style = Stroke(1.5.dp.toPx()))
            }
            Box(
                Modifier
                    .size(88.dp)
                    .graphicsLayer {
                        val s = 0.94f + 0.06f * breath.value
                        scaleX = s
                        scaleY = s
                    }
                    .clip(CircleShape)
                    .background(ink.raised),
                contentAlignment = Alignment.Center,
            ) {
                AppIcon(pkg, label, 56.dp, Modifier.graphicsLayer { alpha = 0.7f })
            }
        }
    }
}
