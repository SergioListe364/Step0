package io.github.sergioliste364.step0

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.sergioliste364.step0.limits.BLOCKED
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class Filter(val label: String) { ALL("Todas"), LIMITED("Con límite"), BLOCKED("Bloqueadas") }

/** Elegir por app: sin límite, bloqueada o límite diario. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val apps by produceState<List<AppInfo>?>(null) {
        value = withContext(Dispatchers.IO) { launchableApps(context) }
    }
    val rules by remember { Settings.rules(context) }.collectAsState(initial = emptyMap())
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(Filter.ALL) }
    var editing by remember { mutableStateOf<AppInfo?>(null) }
    val colors = MaterialTheme.colorScheme

    val shown = apps.orEmpty().filter { app ->
        app.label.contains(query.trim(), ignoreCase = true) && when (filter) {
            Filter.ALL -> true
            Filter.LIMITED -> (rules[app.pkg] ?: -1) > 0
            Filter.BLOCKED -> rules[app.pkg] == BLOCKED
        }
    }

    Column(Modifier.fillMaxSize().background(colors.background).statusBarsPadding()) {
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Spacer(Modifier.height(8.dp))
            IconButton(Glyph.BACK, "Volver", onBack)
            Column(Modifier.padding(horizontal = 4.dp)) {
                Text("Tus apps", style = MaterialTheme.typography.headlineLarge, color = colors.onBackground)
                Text(
                    "Toca una app para bloquearla o darle un tiempo al día.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
            }
            SearchField(query, { query = it })
            FilterTabs(filter, { filter = it }, rules)
        }
        Spacer(Modifier.height(8.dp))
        AnimatedContent(apps == null, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "carga") { loading ->
            when {
                loading -> LoadingList()
                shown.isEmpty() -> EmptyList(query, filter)
                else -> LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                ) {
                    items(shown, key = { it.pkg }) { app ->
                        AppRow(app, rules[app.pkg], onClick = { editing = app }, modifier = Modifier.animateItem())
                    }
                    item { Spacer(Modifier.windowInsetsPadding(WindowInsets.navigationBars)) }
                }
            }
        }
    }

    editing?.let { app ->
        val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { editing = null },
            sheetState = sheet,
            containerColor = colors.surfaceContainerLow,
            shape = RoundedCornerShape(topStart = Radius + 8.dp, topEnd = Radius + 8.dp),
        ) {
            RuleSheet(app, rules[app.pkg]) { rule ->
                scope.launch {
                    Settings.setRule(context, app.pkg, rule)
                    sheet.hide()
                    editing = null
                }
            }
        }
    }
}

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(CardShape)
            .background(colors.surfaceContainer)
            .border(1.dp, colors.outlineVariant, CardShape)
            .padding(start = 16.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlyphIcon(Glyph.SEARCH, colors.onSurfaceVariant, size = 20.dp)
        Spacer(Modifier.width(12.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text("Buscar una app", style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
            }
            BasicTextField(
                value = query,
                onValueChange = onChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
                cursorBrush = SolidColor(colors.primary),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        AnimatedVisibility(query.isNotEmpty(), enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut()) {
            Box(
                Modifier.size(40.dp).pressable(CircleShape) { onChange("") },
                contentAlignment = Alignment.Center,
            ) { GlyphIcon(Glyph.CLOSE, colors.onSurfaceVariant, size = 16.dp, description = "Borrar búsqueda") }
        }
    }
}

/** Pestañas con un indicador que se desliza. */
@Composable
private fun FilterTabs(selected: Filter, onSelect: (Filter) -> Unit, rules: Map<String, Int>) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val counts = mapOf(
        Filter.ALL to null,
        Filter.LIMITED to rules.values.count { it > 0 },
        Filter.BLOCKED to rules.values.count { it == BLOCKED },
    )
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(CardShape)
            .background(colors.surfaceContainerHigh)
            .padding(4.dp),
    ) {
        val tab = maxWidth / Filter.entries.size
        val x by animateDpAsState(tab * selected.ordinal, softSpring(), label = "indicador")
        Box(
            Modifier
                .offset(x = x)
                .width(tab)
                .fillMaxHeight()
                .clip(RoundedCornerShape(Radius - 4.dp))
                .background(colors.surfaceContainerLowest),
        )
        Row(Modifier.fillMaxSize()) {
            Filter.entries.forEach { f ->
                val color by animateColorAsState(if (f == selected) colors.onSurface else colors.onSurfaceVariant, label = "color")
                Row(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .pressable(RoundedCornerShape(Radius - 4.dp), role = Role.Tab) {
                            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            onSelect(f)
                        },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(f.label, style = MaterialTheme.typography.labelMedium, color = color)
                    counts[f]?.takeIf { it > 0 }?.let {
                        Text(" $it", style = MaterialTheme.typography.labelMedium, color = colors.primary)
                    }
                }
            }
        }
    }
}

@Composable
private fun AppRow(app: AppInfo, rule: Int?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier
            .fillMaxWidth()
            .pressable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(app.pkg, app.label, 44.dp)
        Spacer(Modifier.width(16.dp))
        Text(
            app.label,
            Modifier.weight(1f),
            style = MaterialTheme.typography.titleSmall,
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        AnimatedContent(rule, transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.8f)) togetherWith fadeOut() }, label = "regla") {
            RuleBadge(it)
        }
    }
}

@Composable
private fun RuleBadge(rule: Int?) {
    val colors = MaterialTheme.colorScheme
    when (rule) {
        null -> GlyphIcon(Glyph.ARROW, colors.outline, size = 16.dp)
        BLOCKED -> Badge("Bloqueada", Glyph.LOCK, colors.onSurface, colors.surface)
        else -> Badge("$rule min", Glyph.TIMER, colors.primaryContainer, colors.onPrimaryContainer)
    }
}

@Composable
private fun Badge(text: String, glyph: Glyph, bg: Color, fg: Color) {
    Row(
        Modifier.clip(CircleShape).background(bg).padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        GlyphIcon(glyph, fg, size = 12.dp)
        Text(text, style = MaterialTheme.typography.labelMedium, color = fg)
    }
}

/** Filas grises que laten mientras se cargan las apps. */
@Composable
private fun LoadingList() {
    val t = rememberInfiniteTransition(label = "carga")
    val a by t.animateFloat(0.35f, 0.8f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "alfa")
    val c = MaterialTheme.colorScheme.surfaceContainerHigh
    Column(Modifier.padding(horizontal = 24.dp, vertical = 16.dp).graphicsLayer { alpha = a }, verticalArrangement = Arrangement.spacedBy(20.dp)) {
        repeat(8) { i ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(CircleShape).background(c))
                Spacer(Modifier.width(16.dp))
                Box(Modifier.width((120 + (i * 37) % 90).dp).height(14.dp).clip(CircleShape).background(c))
            }
        }
    }
}

@Composable
private fun EmptyList(query: String, filter: Filter) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().padding(48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(64.dp).clip(CircleShape).background(colors.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) { GlyphIcon(if (query.isNotBlank()) Glyph.SEARCH else Glyph.APPS, colors.onSurfaceVariant) }
        Text(
            when {
                query.isNotBlank() -> "Ninguna app se llama \"$query\""
                filter == Filter.LIMITED -> "Aún no hay apps con límite"
                filter == Filter.BLOCKED -> "Aún no hay apps bloqueadas"
                else -> "No hay apps"
            },
            style = MaterialTheme.typography.titleSmall,
            color = colors.onSurface,
        )
    }
}

// ---------- Hoja para elegir la regla ----------

private enum class Mode(val label: String, val glyph: Glyph) { FREE("Libre", Glyph.LEAF), LIMIT("Límite", Glyph.TIMER), BLOCK("Bloquear", Glyph.LOCK) }

private val presets = listOf(5, 15, 30, 60, 120)

@Composable
private fun RuleSheet(app: AppInfo, current: Int?, onSave: (Int?) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    var mode by remember {
        mutableStateOf(
            when (current) {
                null -> Mode.FREE
                BLOCKED -> Mode.BLOCK
                else -> Mode.LIMIT
            },
        )
    }
    var minutes by remember { mutableIntStateOf(current?.takeIf { it > 0 } ?: 30) }

    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIcon(app.pkg, app.label, 52.dp)
            Spacer(Modifier.width(16.dp))
            Column {
                Text(app.label, style = MaterialTheme.typography.titleLarge, color = colors.onSurface)
                Text("¿Cómo quieres usarla?", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Mode.entries.forEach { m ->
                val on = m == mode
                val bg by animateColorAsState(if (on) colors.primary else colors.surfaceContainerHigh, label = "fondo")
                val fg by animateColorAsState(if (on) colors.onPrimary else colors.onSurface, label = "texto")
                Column(
                    Modifier
                        .weight(1f)
                        .pressable(role = Role.RadioButton) {
                            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            mode = m
                        }
                        .background(bg)
                        .padding(vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GlyphIcon(m.glyph, fg, size = 22.dp)
                    Text(m.label, style = MaterialTheme.typography.labelMedium, color = fg)
                }
            }
        }

        AnimatedContent(
            mode,
            transitionSpec = {
                val down = targetState.ordinal > initialState.ordinal
                (fadeIn(tween(220)) + slideInVertically { if (down) it / 6 else -it / 6 }) togetherWith
                    (fadeOut(tween(120)) + slideOutVertically { if (down) -it / 6 else it / 6 })
            },
            label = "modo",
        ) { m ->
            when (m) {
                Mode.FREE -> Explain("Sin límites. Step0 no la toca.")
                Mode.BLOCK -> Explain("Se cerrará cada vez que la abras, hasta que cambies esto.")
                Mode.LIMIT -> MinutesPicker(minutes) { minutes = it }
            }
        }

        PrimaryButton(
            "Guardar",
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                onSave(
                    when (mode) {
                        Mode.FREE -> null
                        Mode.BLOCK -> BLOCKED
                        Mode.LIMIT -> minutes
                    },
                )
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun Explain(text: String) {
    Text(
        text,
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Minutos al día: número grande que rueda, botones de -/+ y atajos. */
@Composable
private fun MinutesPicker(minutes: Int, onChange: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    fun step(up: Boolean) {
        val delta = if ((up && minutes < 10) || (!up && minutes <= 10)) 1 else 5
        onChange((minutes + if (up) delta else -delta).coerceIn(1, 720))
        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
    }
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Panel(color = colors.surfaceContainer) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StepButton(false, "Menos") { step(false) }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    RollingNumber(minutes, MaterialTheme.typography.displayMedium, colors.onSurface)
                    Text("minutos al día", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
                StepButton(true, "Más") { step(true) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            presets.forEach { p ->
                val on = p == minutes
                val bg by animateColorAsState(if (on) colors.primaryContainer else colors.surfaceContainerHigh, label = "atajo")
                val fg by animateColorAsState(if (on) colors.onPrimaryContainer else colors.onSurfaceVariant, label = "atajoTexto")
                Box(
                    Modifier
                        .weight(1f)
                        .height(40.dp)
                        .pressable(CircleShape) { onChange(p) }
                        .background(bg),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(if (p < 60) "$p" else "${p / 60} h", style = MaterialTheme.typography.labelMedium, color = fg)
                }
            }
        }
    }
}

@Composable
private fun StepButton(plus: Boolean, description: String, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier
            .size(52.dp)
            .pressable(CircleShape, onClick = onClick)
            .background(colors.surfaceContainerHigh)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        if (plus) GlyphIcon(Glyph.PLUS, colors.onSurface, size = 20.dp)
        else Box(Modifier.width(14.dp).height(2.dp).clip(CircleShape).background(colors.onSurface))
    }
}
