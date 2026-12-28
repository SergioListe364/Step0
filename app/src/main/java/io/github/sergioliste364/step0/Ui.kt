package io.github.sergioliste364.step0

import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.Density
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.semantics.text
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.layout.layout
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.indication
import androidx.compose.foundation.layout.IntrinsicSize
import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

// ---------- Movimiento ----------

/** Muelle suave para casi todo: rápido al empezar, sin rebotes exagerados. */
fun <T> softSpring() = spring<T>(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)

/** El usuario ha quitado las animaciones en el sistema: sin esperas ni bucles. */
@Composable
fun animationsOff(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember { android.provider.Settings.Global.getFloat(resolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}

/** Letra grande: algunas piezas necesitan otra colocación. */
@Composable
fun largeText(): Boolean = LocalDensity.current.fontScale > 1.3f

/** Título de pantalla o de sección para TalkBack. */
fun Modifier.asHeading(): Modifier = semantics { heading() }

/**
 * El contenido mide lo que necesite para tocarlo (48 dp), pero en la maquetación solo ocupa [visual]:
 * el área táctil crece sin mover nada alrededor. Va antes de `heightIn(min = 48.dp)`.
 */
fun Modifier.slimTarget(visual: Density.() -> Int): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val height = minOf(placeable.height, visual())
    layout(placeable.width, height) { placeable.place(0, (height - placeable.height) / 2) }
}

/** Enlace de texto de una línea con 4 dp arriba y abajo. */
fun Modifier.actionTarget(line: TextUnit): Modifier =
    slimTarget { line.roundToPx() + 8.dp.roundToPx() }.heightIn(min = 48.dp)

/** Entrada escalonada: sube y aparece. `index` marca el orden. */
fun Modifier.enter(index: Int): Modifier = composed {
    if (animationsOff()) return@composed Modifier
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(index * 60L)
        progress.animateTo(1f, spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessLow))
    }
    val shift = with(LocalDensity.current) { 32.dp.toPx() }
    graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * shift
    }
}

/** Pulsable que se encoge un poco al tocarlo. */
fun Modifier.pressable(
    shape: Shape = CardShape,
    enabled: Boolean = true,
    role: Role = Role.Button,
    onClick: () -> Unit,
): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, spring(dampingRatio = 0.6f, stiffness = 700f), label = "escala")
    graphicsLayer { scaleX = scale; scaleY = scale }
        .clip(shape)
        .clickable(source, ripple(), enabled = enabled, role = role, onClick = onClick)
}

// ---------- Superficies ----------

/** Tarjeta: superficie un punto más clara que el fondo y borde con alfa. Sin sombras. */
@Composable
fun Panel(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surfaceContainer,
    padding: Dp = 20.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(color)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CardShape)
            .padding(padding),
        content = content,
    )
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text.uppercase(),
            Modifier.weight(1f).asHeading(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        trailing()
    }
}

// ---------- Botones ----------

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    glyph: Glyph? = null,
    enabled: Boolean = true,
    container: Color = MaterialTheme.colorScheme.primary,
    content: Color = MaterialTheme.colorScheme.onPrimary,
) {
    val alpha by animateFloatAsState(if (enabled) 1f else 0.4f, label = "activo")
    Row(
        modifier
            .heightIn(min = 56.dp)
            .graphicsLayer { this.alpha = alpha }
            .pressable(enabled = enabled, onClick = onClick)
            .background(container)
            .padding(horizontal = 24.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.labelLarge, color = content, textAlign = TextAlign.Center)
        if (glyph != null) GlyphIcon(glyph, content, size = 18.dp)
    }
}

@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) = PrimaryButton(
    text, onClick, modifier,
    container = MaterialTheme.colorScheme.surfaceContainerHigh,
    content = MaterialTheme.colorScheme.onSurface,
)

@Composable
fun QuietButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) = PrimaryButton(
    text, onClick, modifier,
    container = Color.Transparent,
    content = MaterialTheme.colorScheme.onSurfaceVariant,
)

/** Botón redondo con un icono (atrás, cerrar). */
@Composable
fun IconButton(glyph: Glyph, description: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(48.dp)
            .pressable(CircleShape, onClick = onClick)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        GlyphIcon(glyph, MaterialTheme.colorScheme.onSurface, size = 20.dp, description = description)
    }
}

/** Pestañas con un indicador que se desliza. Los contadores a cero no se enseñan. */
@Composable
fun Segmented(
    labels: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    counts: List<Int> = emptyList(),
) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val position by animateFloatAsState(selected.toFloat(), softSpring(), label = "indicador")
    Row(
        modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(CardShape)
            .background(colors.surfaceContainerHigh)
            .padding(horizontal = 4.dp)
            .drawBehind {
                val tab = size.width / labels.size
                val inset = 4.dp.toPx()
                drawRoundRect(
                    colors.surfaceContainerLowest,
                    Offset(position * tab, inset),
                    Size(tab, size.height - 2 * inset),
                    CornerRadius((Radius - 4.dp).toPx()),
                )
            },
    ) {
        labels.forEachIndexed { i, label ->
            val color by animateColorAsState(if (i == selected) colors.onSurface else colors.onSurfaceVariant, label = "color")
            Row(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .heightIn(min = 48.dp)
                    .pressable(RoundedCornerShape(Radius - 4.dp), role = Role.Tab) {
                        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        onSelect(i)
                    }
                    .semantics { this.selected = i == selected }
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(label, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.labelMedium, color = color, textAlign = TextAlign.Center)
                // Con letra grande el contador partiría la palabra.
                counts.getOrNull(i)?.takeIf { it > 0 && !largeText() }?.let {
                    Text(" $it", style = MaterialTheme.typography.labelMedium, color = colors.primary)
                }
            }
        }
    }
}

/** Hoja inferior con los márgenes de la app. [scroll]: false si el contenido ya se desplaza por su cuenta. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BottomSheet(onDismiss: () -> Unit, scroll: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = Radius + 8.dp, topEnd = Radius + 8.dp),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .then(if (scroll) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .padding(horizontal = 24.dp)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            content = content,
        )
    }
}

/** Opción de una lista en la que solo se elige una. */
@Composable
fun OptionRow(title: String, body: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val bg by animateColorAsState(if (selected) colors.primaryContainer else colors.surfaceContainer, label = "fondo")
    Row(
        modifier
            .fillMaxWidth()
            .pressable(role = Role.RadioButton, onClick = onClick)
            .semantics { this.selected = selected }
            .background(bg)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            val content = if (selected) colors.onPrimaryContainer else colors.onSurface
            Text(title, style = MaterialTheme.typography.titleSmall, color = content)
            Text(
                body,
                style = MaterialTheme.typography.bodySmall,
                color = if (selected) content.copy(alpha = 0.8f) else colors.onSurfaceVariant,
            )
        }
        if (selected) GlyphIcon(Glyph.CHECK, colors.onPrimaryContainer, size = 20.dp)
    }
}

// ---------- Interruptor ----------

/** Interruptor propio: pastilla con muelle y vibración corta. [label]: lo que lee TalkBack. */
@Composable
fun Toggle(checked: Boolean, label: String, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    val colors = MaterialTheme.colorScheme
    val track by animateColorAsState(if (checked) colors.primary else colors.surfaceContainerHighest, label = "pista")
    val thumb by animateColorAsState(if (checked) colors.onPrimary else colors.outline, label = "botón")
    val x by animateDpAsState(if (checked) 20.dp else 0.dp, spring(dampingRatio = 0.6f, stiffness = 500f), label = "posición")
    val grow by animateDpAsState(if (checked) 24.dp else 18.dp, softSpring(), label = "tamaño")
    val source = remember { MutableInteractionSource() }
    Box(
        modifier
            .slimTarget { 32.dp.roundToPx() }
            .size(width = 52.dp, height = 48.dp)
            .semantics { contentDescription = label }
            .toggleable(checked, source, indication = null, role = Role.Switch) {
                haptics.performHapticFeedback(if (it) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
                onCheckedChange(it)
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(width = 52.dp, height = 32.dp)
                .clip(CircleShape)
                .background(track)
                .indication(source, ripple())
                .padding(4.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                Modifier
                    .offset(x = x + (24.dp - grow) / 2)
                    .size(grow)
                    .clip(CircleShape)
                    .background(thumb),
            )
        }
    }
}

// ---------- Números animados ----------

/**
 * Número con dígitos que ruedan como un cuentakilómetros. Al aparecer, sube desde 0.
 */
@Composable
fun RollingNumber(
    value: Int,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val still = animationsOff()
    var shown by remember { mutableIntStateOf(if (still) value else 0) }
    LaunchedEffect(value) {
        if (!still) delay(120)
        shown = value
    }
    val text = shown.toString()
    // Un solo valor para TalkBack, no dígito a dígito.
    Row(modifier.clearAndSetSemantics { this.text = AnnotatedString(value.toString()) }) {
        text.forEachIndexed { i, ch ->
            // Clave por posición desde la derecha: unidades con unidades, decenas con decenas.
            key(text.length - i) {
                AnimatedContent(
                    targetState = ch,
                    transitionSpec = {
                        val up = targetState > initialState
                        val spec = spring<IntOffset>(dampingRatio = 0.8f, stiffness = 300f)
                        (slideInVertically(spec) { if (up) it else -it } + fadeIn(tween(220))) togetherWith
                            (slideOutVertically(spec) { if (up) -it else it } + fadeOut(tween(160))) using
                            SizeTransform(clip = true)
                    },
                    label = "dígito",
                ) { digit ->
                    Text(digit.toString(), style = style, color = color)
                }
            }
        }
    }
}

// ---------- Anillos de progreso ----------

/**
 * Anillos concéntricos, de fuera a dentro. Cada valor va de 0 a 1 (más de 1 se dibuja lleno
 * con [overColor]). Se dibujan con un barrido al aparecer y al cambiar.
 */
@Composable
fun ProgressRings(
    values: List<Float>,
    colors: List<Color>,
    track: Color,
    modifier: Modifier = Modifier,
    stroke: Dp = 14.dp,
    gap: Dp = 6.dp,
    overColor: Color = MaterialTheme.colorScheme.error,
) {
    val still = animationsOff()
    val animated = values.mapIndexed { i, target ->
        key(i) {
            val anim = remember { Animatable(0f) }
            LaunchedEffect(target) {
                if (!still) delay(150L + i * 120L)
                anim.animateTo(target.coerceAtLeast(0f), tween(1100, easing = FastOutSlowInEasing))
            }
            anim.value
        }
    }
    Canvas(modifier) {
        val w = stroke.toPx()
        val step = w + gap.toPx()
        animated.forEachIndexed { i, p ->
            val inset = w / 2 + i * step
            val box = Size(size.minDimension - inset * 2, size.minDimension - inset * 2)
            if (box.width <= 0) return@forEachIndexed
            val topLeft = Offset((size.width - box.width) / 2, (size.height - box.height) / 2)
            val ringStroke = Stroke(width = w, cap = StrokeCap.Round)
            drawArc(track, 0f, 360f, false, topLeft, box, style = Stroke(width = w))
            val color = if (p > 1f) overColor else colors[i % colors.size]
            if (p > 0.001f) drawArc(color, -90f, 360f * p.coerceAtMost(1f), false, topLeft, box, style = ringStroke)
        }
    }
}

/** Barra de progreso fina con barrido animado. */
@Composable
fun ProgressBar(value: Float, color: Color, track: Color, modifier: Modifier = Modifier) {
    val anim = remember { Animatable(0f) }
    val still = animationsOff()
    LaunchedEffect(value) {
        if (!still) delay(200)
        anim.animateTo(value.coerceIn(0f, 1f), tween(900, easing = FastOutSlowInEasing))
    }
    Canvas(modifier.fillMaxWidth().height(6.dp)) {
        val h = size.height
        drawRoundRect(track, cornerRadius = CornerRadius(h / 2))
        if (anim.value > 0f) {
            drawRoundRect(
                color,
                size = Size((size.width * anim.value).coerceAtLeast(h), h),
                cornerRadius = CornerRadius(h / 2),
            )
        }
    }
}

/** Punto que late: el servicio está vivo. */
@Composable
fun PulseDot(color: Color, active: Boolean, modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "latido")
    val p by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart), label = "onda")
    Canvas(modifier.size(10.dp)) {
        val r = size.minDimension / 2
        if (active) drawCircle(color.copy(alpha = 0.45f * (1f - p)), r * (1f + 1.4f * p))
        drawCircle(color, r * 0.8f)
    }
}

// ---------- Iconos de apps ----------

private object IconCache : LruCache<String, ImageBitmap>(96)

private fun loadIcon(context: Context, pkg: String, px: Int): ImageBitmap? = runCatching {
    val d = context.packageManager.getApplicationIcon(pkg)
    val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bmp)
    d.setBounds(0, 0, px, px)
    d.draw(canvas)
    bmp.asImageBitmap()
}.getOrNull()

/** Icono real de la app instalada, con un círculo con la inicial mientras carga o si no existe. */
@Composable
fun AppIcon(pkg: String, label: String, size: Dp = 40.dp, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val px = with(LocalDensity.current) { size.roundToPx() }
    val icon by produceState<ImageBitmap?>(IconCache.get(pkg), pkg) {
        if (value == null) {
            value = withContext(Dispatchers.IO) { loadIcon(context, pkg, px) }?.also { IconCache.put(pkg, it) }
        }
    }
    Crossfade(icon, modifier.size(size), label = "icono") { bmp ->
        if (bmp != null) {
            Image(bmp, contentDescription = null, modifier = Modifier.size(size))
        } else {
            Box(
                Modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label.take(1).uppercase(),
                    Modifier.clearAndSetSemantics {},
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

// ---------- Iconos de línea ----------

enum class Glyph { LEAF, LOCK, EYE, BOLT, CHECK, SHIELD, TIMER, PHONE, ARROW, BACK, SEARCH, CLOSE, PLUS, ALERT, APPS, BELL }

/** Icono de línea dibujado a mano sobre una rejilla de 24: mismo grosor en todos, un solo color. */
@Composable
fun GlyphIcon(glyph: Glyph, tint: Color, modifier: Modifier = Modifier, size: Dp = 24.dp, description: String? = null) {
    val a11y = if (description != null) Modifier.semantics { contentDescription = description } else Modifier
    Canvas(modifier.size(size).then(a11y)) { drawGlyph(glyph, tint) }
}

fun DrawScope.drawGlyph(glyph: Glyph, color: Color) {
    val u = size.minDimension / 24f
    val stroke = Stroke(width = 2f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
    fun path(vararg pts: Float, close: Boolean = false) {
        val p = Path()
        p.moveTo(pts[0] * u, pts[1] * u)
        var i = 2
        while (i < pts.size) { p.lineTo(pts[i] * u, pts[i + 1] * u); i += 2 }
        if (close) p.close()
        drawPath(p, color, style = stroke)
    }
    fun circle(cx: Float, cy: Float, r: Float) = drawCircle(color, r * u, Offset(cx * u, cy * u), style = stroke)
    fun arc(l: Float, t: Float, w: Float, h: Float, start: Float, sweep: Float) =
        drawArc(color, start, sweep, false, Offset(l * u, t * u), Size(w * u, h * u), style = stroke)
    fun rrect(l: Float, t: Float, w: Float, h: Float, r: Float) = drawRoundRect(
        color, Offset(l * u, t * u), Size(w * u, h * u),
        CornerRadius(r * u), style = stroke,
    )
    when (glyph) {
        Glyph.LEAF -> {
            val p = Path().apply {
                moveTo(5f * u, 19f * u)
                cubicTo(5f * u, 10f * u, 10f * u, 5f * u, 20f * u, 4f * u)
                cubicTo(19f * u, 14f * u, 14f * u, 19f * u, 5f * u, 19f * u)
            }
            drawPath(p, color, style = stroke)
            path(4f, 20f, 13f, 11f)
        }
        Glyph.LOCK -> {
            rrect(5f, 10.5f, 14f, 10f, 3f)
            arc(8f, 3.5f, 8f, 13f, 180f, 180f)
            path(12f, 14.5f, 12f, 16.5f)
        }
        Glyph.EYE -> {
            val p = Path().apply {
                moveTo(2.5f * u, 12f * u)
                quadraticTo(12f * u, 2f * u, 21.5f * u, 12f * u)
                quadraticTo(12f * u, 22f * u, 2.5f * u, 12f * u)
            }
            drawPath(p, color, style = stroke)
            circle(12f, 12f, 3f)
        }
        Glyph.BOLT -> path(13f, 3f, 5f, 13.5f, 11.5f, 13.5f, 10.5f, 21f, 19f, 10.5f, 12.5f, 10.5f, close = true)
        Glyph.CHECK -> path(5f, 12.5f, 10f, 17.5f, 19.5f, 7f)
        Glyph.SHIELD -> {
            path(12f, 3f, 19.5f, 6f, 19.5f, 11.5f)
            val p = Path().apply {
                moveTo(19.5f * u, 11.5f * u)
                cubicTo(19.5f * u, 16f * u, 16f * u, 19.5f * u, 12f * u, 21f * u)
                cubicTo(8f * u, 19.5f * u, 4.5f * u, 16f * u, 4.5f * u, 11.5f * u)
            }
            drawPath(p, color, style = stroke)
            path(4.5f, 11.5f, 4.5f, 6f, 12f, 3f)
            path(8.5f, 12f, 11f, 14.5f, 15.5f, 9.5f)
        }
        Glyph.TIMER -> {
            circle(12f, 13.5f, 7.5f)
            path(12f, 13.5f, 12f, 9.5f)
            path(10f, 2.5f, 14f, 2.5f)
        }
        Glyph.PHONE -> {
            rrect(6f, 2.5f, 12f, 19f, 3f)
            path(10.5f, 9f, 14.5f, 12f, 10.5f, 15f, close = true)
        }
        Glyph.ARROW -> {
            path(5f, 12f, 19f, 12f)
            path(13f, 6f, 19f, 12f, 13f, 18f)
        }
        Glyph.BACK -> {
            path(19f, 12f, 5f, 12f)
            path(11f, 6f, 5f, 12f, 11f, 18f)
        }
        Glyph.SEARCH -> {
            circle(11f, 11f, 6.5f)
            path(16f, 16f, 20.5f, 20.5f)
        }
        Glyph.CLOSE -> {
            path(6f, 6f, 18f, 18f)
            path(18f, 6f, 6f, 18f)
        }
        Glyph.PLUS -> {
            path(12f, 5f, 12f, 19f)
            path(5f, 12f, 19f, 12f)
        }
        Glyph.ALERT -> {
            path(12f, 3.5f, 21.5f, 20f, 2.5f, 20f, close = true)
            path(12f, 10f, 12f, 13.5f)
            drawCircle(color, 1.2f * u, Offset(12f * u, 16.8f * u))
        }
        Glyph.BELL -> {
            val p = Path().apply {
                moveTo(5f * u, 17f * u)
                lineTo(19f * u, 17f * u)
                cubicTo(17.5f * u, 15.5f * u, 17.5f * u, 14f * u, 17.5f * u, 10.5f * u)
                cubicTo(17.5f * u, 7f * u, 15f * u, 4.5f * u, 12f * u, 4.5f * u)
                cubicTo(9f * u, 4.5f * u, 6.5f * u, 7f * u, 6.5f * u, 10.5f * u)
                cubicTo(6.5f * u, 14f * u, 6.5f * u, 15.5f * u, 5f * u, 17f * u)
                close()
            }
            drawPath(p, color, style = stroke)
            path(10f, 20.5f, 14f, 20.5f)
        }
        Glyph.APPS -> {
            rrect(4f, 4f, 6.5f, 6.5f, 2f)
            rrect(13.5f, 4f, 6.5f, 6.5f, 2f)
            rrect(4f, 13.5f, 6.5f, 6.5f, 2f)
            rrect(13.5f, 13.5f, 6.5f, 6.5f, 2f)
        }
    }
}

/** Saludo según la hora. */
@StringRes
fun greeting(hour: Int): Int = when (hour) {
    in 6..13 -> R.string.ui_good_morning
    in 14..20 -> R.string.ui_good_afternoon
    else -> R.string.ui_good_evening
}
