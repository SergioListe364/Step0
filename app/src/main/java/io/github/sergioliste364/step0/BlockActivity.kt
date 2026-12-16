package io.github.sergioliste364.step0

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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

/** Pantalla que tapa una app bloqueada o con el límite de hoy agotado. Siempre oscura y tranquila. */
class BlockActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Fondo siempre oscuro: iconos del sistema claros.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        val pkg = intent.getStringExtra(EXTRA_PKG).orEmpty()
        val limitReached = intent.getBooleanExtra(EXTRA_LIMIT_REACHED, false)
        val used = intent.getLongExtra(EXTRA_USED_MS, 0)
        val label = appLabel(this, pkg)

        setContent {
            Step0Theme {
                BackHandler { goHome() }
                BlockScreen(pkg, label, limitReached, used, ::goHome)
            }
        }
    }

    private fun goHome() {
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }

    companion object {
        const val EXTRA_PKG = "pkg"
        const val EXTRA_LIMIT_REACHED = "limit_reached"
        const val EXTRA_USED_MS = "used_ms"
    }
}

/** Ideas para cambiar el gesto de abrir la app por otro. */
private val ideas = listOf(
    "Bebe un vaso de agua.",
    "Levántate y estira la espalda.",
    "Mira por la ventana un minuto.",
    "Escribe a alguien que te importa.",
    "Lee una página de un libro.",
    "Sal a caminar cinco minutos.",
)

/** Una respiración: 4 s inhalar, 4 s exhalar. */
private const val BREATH_MS = 4000

@Composable
private fun BlockScreen(pkg: String, label: String, limitReached: Boolean, usedMs: Long, onHome: () -> Unit) {
    val idea = remember { ideas.random() }
    Column(
        Modifier
            .fillMaxSize()
            .background(Ink.surface)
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
            GlyphIcon(Glyph.SHIELD, Lime, size = 16.dp)
            Text("Step0", style = MaterialTheme.typography.labelMedium, color = Ink.muted)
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
                if (limitReached) "Por hoy, suficiente" else "Esta app está bloqueada",
                style = MaterialTheme.typography.headlineLarge,
                color = Ink.content,
                textAlign = TextAlign.Center,
            )
            Text(
                if (limitReached) "Ya has usado ${formatMinutes(usedMs)} de $label. Vuelve a estar disponible mañana."
                else "Elegiste no abrir $label. Buena decisión.",
                style = MaterialTheme.typography.bodyLarge,
                color = Ink.muted,
                textAlign = TextAlign.Center,
            )
        }

        Spacer(Modifier.weight(1f))

        Row(
            Modifier
                .fillMaxWidth()
                .enter(3)
                .clip(CardShape)
                .background(Ink.raised)
                .border(1.dp, Ink.line, CardShape)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            GlyphIcon(Glyph.LEAF, Lime, size = 20.dp)
            Column {
                Text("En su lugar", style = MaterialTheme.typography.labelSmall, color = Ink.muted)
                Text(idea, style = MaterialTheme.typography.bodyMedium, color = Ink.content)
            }
        }
        Spacer(Modifier.height(16.dp))
        PrimaryButton(
            "Volver al inicio",
            onHome,
            Modifier.fillMaxWidth().enter(4),
            container = Lime,
            content = Color(0xFF172503),
        )
    }
}

/**
 * Círculos que se expanden al inhalar y se recogen al exhalar, con la app en el centro.
 * Invita a parar unos segundos en vez de insistir.
 */
@Composable
private fun Breathing(pkg: String, label: String, modifier: Modifier = Modifier) {
    val breath = remember { Animatable(0f) }
    var inhale by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        while (true) {
            inhale = true
            breath.animateTo(1f, tween(BREATH_MS, easing = FastOutSlowInEasing))
            inhale = false
            breath.animateTo(0f, tween(BREATH_MS, easing = FastOutSlowInEasing))
        }
    }

    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(24.dp)) {
        Box(Modifier.size(260.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val b = breath.value
                val r = size.minDimension / 2
                // Tres capas con distinto retardo aparente: una ola suave.
                for (i in 0..2) {
                    val k = (b - i * 0.12f).coerceIn(0f, 1f)
                    val radius = r * (0.42f + 0.5f * k - i * 0.08f)
                    drawCircle(Lime.copy(alpha = 0.05f + 0.04f * (2 - i)), radius)
                }
                drawCircle(
                    Brush.radialGradient(listOf(Lime.copy(alpha = 0.18f * b), Color.Transparent), center, r),
                    r,
                )
                drawCircle(Lime.copy(alpha = 0.25f + 0.25f * b), r * (0.38f + 0.12f * b), style = Stroke(1.5.dp.toPx()))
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
                    .background(Ink.raised),
                contentAlignment = Alignment.Center,
            ) {
                AppIcon(pkg, label, 56.dp, Modifier.graphicsLayer { alpha = 0.7f })
            }
        }
        AnimatedContent(
            inhale,
            transitionSpec = { fadeIn(tween(900)) togetherWith fadeOut(tween(900)) },
            label = "respira",
        ) {
            Text(
                if (it) "Inhala…" else "Exhala…",
                style = MaterialTheme.typography.titleMedium,
                color = Lime,
            )
        }
    }
}
