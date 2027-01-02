package io.github.sergioliste364.step0

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.sergioliste364.step0.limits.formatMinutes
import kotlinx.coroutines.delay

/** Por qué se enseña la pantalla. */
enum class BlockKind { VERTICAL, BLOCKED, LIMIT, GROUP, OPENS, FOCUS, REST, PAUSE, STRETCH }

/** Lo que hay que esperar en una pausa antes de poder abrir la app. */
private const val PAUSE_SECONDS = 10

/** Una respiración: 4 s inhalar, 4 s exhalar. */
private const val BREATH_MS = 4000

/** [onOpen]: abrir la app de todas formas (en la pausa) o seguir en ella (en el aviso de rato largo). */
@Composable
fun BlockScreen(pkg: String, label: String, kind: BlockKind, usedMs: Long, note: String?, onOpen: () -> Unit, onLeave: () -> Unit) {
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

        BoxWithConstraints(Modifier.weight(1f).enter(1)) {
        val height = maxHeight
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = height),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        ) {
            // En horizontal no cabe: ahí importan el texto y los botones.
            if (height >= 340.dp * LocalDensity.current.fontScale) Breathing(pkg, label, Modifier.padding(bottom = 24.dp))
            Text(
                stringResource(
                    when (kind) {
                        BlockKind.VERTICAL -> R.string.block_title_vertical
                        BlockKind.BLOCKED -> R.string.block_title_blocked
                        BlockKind.LIMIT, BlockKind.GROUP -> R.string.block_title_limit
                        BlockKind.OPENS -> R.string.block_title_opens
                        BlockKind.FOCUS -> R.string.block_title_focus
                        BlockKind.REST -> R.string.block_title_rest
                        BlockKind.PAUSE -> R.string.block_title_pause
                        BlockKind.STRETCH -> R.string.block_title_stretch
                    },
                ),
                style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier.asHeading(),
                color = ink.content,
                textAlign = TextAlign.Center,
            )
            Text(
                when (kind) {
                    BlockKind.VERTICAL -> stringResource(R.string.block_body_vertical)
                    BlockKind.BLOCKED -> stringResource(R.string.block_body_blocked, label)
                    BlockKind.LIMIT -> stringResource(R.string.block_body_limit, formatMinutes(usedMs), label)
                    BlockKind.GROUP -> stringResource(R.string.block_body_group, formatMinutes(usedMs), note.orEmpty())
                    BlockKind.OPENS -> stringResource(R.string.block_body_opens, label, note.orEmpty())
                    BlockKind.FOCUS -> stringResource(R.string.block_body_focus, label, note.orEmpty())
                    BlockKind.REST -> stringResource(R.string.block_body_rest, label, note.orEmpty())
                    BlockKind.PAUSE -> stringResource(R.string.block_body_pause, label)
                    BlockKind.STRETCH -> stringResource(R.string.block_body_stretch, formatMinutes(usedMs), label)
                },
                style = MaterialTheme.typography.bodyLarge,
                color = ink.muted,
                textAlign = TextAlign.Center,
            )
        }
        }

        Spacer(Modifier.height(16.dp))
        PrimaryButton(
            stringResource(
                when (kind) {
                    BlockKind.PAUSE -> R.string.block_dont_open
                    BlockKind.STRETCH -> R.string.block_leave
                    else -> R.string.block_ok
                },
            ),
            onLeave,
            Modifier.fillMaxWidth().enter(4),
            container = ink.accent,
            content = ink.onAccent,
        )
        if (kind == BlockKind.STRETCH) {
            PrimaryButton(
                stringResource(R.string.block_continue),
                onOpen,
                Modifier.fillMaxWidth().padding(top = 8.dp),
                container = Color.Transparent,
                content = ink.muted,
            )
        }
        if (kind == BlockKind.PAUSE) {
            var left by remember { mutableIntStateOf(PAUSE_SECONDS) }
            LaunchedEffect(Unit) {
                while (left > 0) {
                    delay(1_000)
                    left--
                }
            }
            PrimaryButton(
                if (left > 0) stringResource(R.string.block_open_in, left) else stringResource(R.string.block_open_5),
                onOpen,
                Modifier.fillMaxWidth().padding(top = 8.dp),
                enabled = left == 0,
                container = Color.Transparent,
                content = ink.muted,
            )
        }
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
    val still = animationsOff()
    LaunchedEffect(Unit) {
        // Sin animaciones, el bucle parpadearía: se queda quieto a media respiración.
        if (still) breath.snapTo(0.5f)
        while (!still) {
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
