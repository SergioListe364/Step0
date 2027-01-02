package io.github.sergioliste364.step0

import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.sergioliste364.step0.limits.BLOCKED
import io.github.sergioliste364.step0.limits.loosens
import io.github.sergioliste364.step0.limits.ruleOn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class Filter(@StringRes val label: Int) { ALL(R.string.apps_filter_all), LIMITED(R.string.apps_filter_limited), BLOCKED(R.string.apps_filter_blocked) }

/** Elegir por app: sin límite, bloqueada o límite diario. */
@Composable
fun AppsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val apps by produceState<List<AppInfo>?>(null) {
        value = withContext(Dispatchers.IO) { launchableApps(context) }
    }
    val rules by remember { Settings.rules(context) }.collectAsState(initial = emptyMap())
    val weekend by remember { Settings.weekend(context) }.collectAsState(initial = emptyMap())
    val paused by remember { Settings.paused(context) }.collectAsState(initial = emptySet())
    val maxOpens by remember { Settings.maxOpens(context) }.collectAsState(initial = emptyMap())
    val gate = strictGate()
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(Filter.ALL) }
    var editing by remember { mutableStateOf<AppInfo?>(null) }
    val colors = MaterialTheme.colorScheme

    fun limited(app: AppInfo) = (rules[app.pkg] ?: 0) > 0 || app.pkg in maxOpens
    val shown = apps.orEmpty().filter { app ->
        matches(app.label, query) && when (filter) {
            Filter.ALL -> true
            Filter.LIMITED -> limited(app)
            Filter.BLOCKED -> rules[app.pkg] == BLOCKED
        }
    }

    Column(Modifier.fillMaxSize().background(colors.background).statusBarsPadding().imePadding()) {
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Spacer(Modifier.height(8.dp))
            IconButton(Glyph.BACK, stringResource(R.string.apps_back), onBack)
            Column(Modifier.padding(horizontal = 4.dp)) {
                Text(stringResource(R.string.apps_title), Modifier.asHeading(), style = MaterialTheme.typography.headlineLarge, color = colors.onBackground)
                Text(
                    stringResource(R.string.apps_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
            }
            SearchField(query, { query = it })
            Segmented(
                Filter.entries.map { stringResource(it.label) },
                filter.ordinal,
                { filter = Filter.entries[it] },
                counts = listOf(0, apps.orEmpty().count(::limited), apps.orEmpty().count { rules[it.pkg] == BLOCKED }),
            )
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
                        AppRow(app, AppRule(rules[app.pkg], app.pkg in paused, maxOpens[app.pkg], weekend[app.pkg]), onClick = { editing = app }, modifier = Modifier.animateItem())
                    }
                    item { Spacer(Modifier.windowInsetsPadding(WindowInsets.navigationBars)) }
                }
            }
        }
    }

    editing?.let { app ->
        BottomSheet(onDismiss = { editing = null }) {
            val old = AppRule(rules[app.pkg], app.pkg in paused, maxOpens[app.pkg], weekend[app.pkg])
            RuleSheet(app, old) { new ->
                editing = null
                gate(loosens(old.minutes, new.minutes) || loosens(old.weekend ?: old.minutes, new.weekend ?: new.minutes) || old.pause && !new.pause || loosens(old.opens, new.opens)) {
                    scope.launch {
                        Settings.setRule(context, app.pkg, new.minutes, new.weekend)
                        Settings.setPaused(context, app.pkg, new.pause)
                        Settings.setMaxOpens(context, app.pkg, new.opens)
                    }
                }
            }
        }
    }
}

/** Todo lo que se puede poner a una app. [minutes]: 0 = bloqueada. null = sin límite. [weekend]: null = como los demás días. */
private data class AppRule(val minutes: Int?, val pause: Boolean, val opens: Int?, val weekend: Int?)

@Composable
fun SearchField(query: String, onChange: (String) -> Unit, placeholder: String = stringResource(R.string.apps_search), glyph: Glyph = Glyph.SEARCH) {
    val colors = MaterialTheme.colorScheme
    val focus = LocalFocusManager.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(CardShape)
            .background(colors.surfaceContainer)
            .border(1.dp, colors.outlineVariant, CardShape)
            .padding(start = 16.dp, end = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlyphIcon(glyph, colors.onSurfaceVariant, size = 20.dp)
        Spacer(Modifier.width(12.dp))
        Box(Modifier.weight(1f)) {
            BasicTextField(
                value = query,
                onValueChange = onChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
                cursorBrush = SolidColor(colors.primary),
                // Sin corrector: cambiaría los nombres de las apps.
                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions { focus.clearFocus() },
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = placeholder },
                // Toda la franja de 48 dp pone el cursor, no solo la línea de texto.
                decorationBox = { field ->
                    Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
                        }
                        field()
                    }
                },
            )
        }
        AnimatedVisibility(query.isNotEmpty(), enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut()) {
            Box(
                Modifier.size(48.dp).pressable(CircleShape) { onChange("") },
                contentAlignment = Alignment.Center,
            ) { GlyphIcon(Glyph.CLOSE, colors.onSurfaceVariant, size = 16.dp, description = stringResource(R.string.apps_search_clear)) }
        }
    }
}

@Composable
private fun AppRow(app: AppInfo, rule: AppRule, onClick: () -> Unit, modifier: Modifier = Modifier) {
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
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        AnimatedContent(rule, transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.8f)) togetherWith fadeOut() }, label = "regla") {
            RuleBadge(it)
        }
    }
}

@Composable
private fun RuleBadge(rule: AppRule) {
    val colors = MaterialTheme.colorScheme
    when {
        rule.minutes == BLOCKED -> Badge(stringResource(R.string.apps_badge_blocked), Glyph.LOCK, colors.onSurface, colors.surface)
        rule.minutes == null && rule.opens != null ->
            Badge(pluralStringResource(R.plurals.apps_times, rule.opens, rule.opens), Glyph.BOLT, colors.primaryContainer, colors.onPrimaryContainer)
        rule.minutes == null && rule.pause -> Badge(stringResource(R.string.apps_badge_pause), Glyph.LEAF, colors.surfaceContainerHigh, colors.onSurface)
        rule.minutes == null -> GlyphIcon(Glyph.ARROW, colors.outline, size = 16.dp)
        else -> Badge("${ruleOn(rule.minutes, rule.weekend, today())} min", Glyph.TIMER, colors.primaryContainer, colors.onPrimaryContainer)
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
fun LoadingList() {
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
                query.isNotBlank() -> stringResource(R.string.apps_empty_search, query)
                filter == Filter.LIMITED -> stringResource(R.string.apps_empty_limited)
                filter == Filter.BLOCKED -> stringResource(R.string.apps_empty_blocked)
                else -> stringResource(R.string.apps_empty)
            },
            style = MaterialTheme.typography.titleSmall,
            color = colors.onSurface,
        )
    }
}

// ---------- Hoja para elegir la regla ----------

private enum class Mode(@StringRes val label: Int, val glyph: Glyph) { FREE(R.string.apps_mode_free, Glyph.LEAF), LIMIT(R.string.apps_mode_limit, Glyph.TIMER), BLOCK(R.string.apps_mode_block, Glyph.LOCK) }

private val dailyPresets = listOf(5, 15, 30, 60, 120)

@Composable
private fun RuleSheet(app: AppInfo, old: AppRule, onSave: (AppRule) -> Unit) {
    val current = old.minutes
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
    var weekend by remember { mutableStateOf(old.weekend) }
    var pause by remember { mutableStateOf(old.pause) }
    var opens by remember { mutableIntStateOf(old.opens ?: 0) }

    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIcon(app.pkg, app.label, 52.dp)
            Spacer(Modifier.width(16.dp))
            Column {
                Text(app.label, Modifier.asHeading(), style = MaterialTheme.typography.titleLarge, color = colors.onSurface)
                Text(stringResource(R.string.apps_how), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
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
                        .semantics { selected = on }
                        .background(bg)
                        .padding(vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GlyphIcon(m.glyph, fg, size = 22.dp)
                    Text(stringResource(m.label), style = MaterialTheme.typography.labelMedium, color = fg)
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
                Mode.FREE -> Explain(stringResource(R.string.apps_free_explain))
                Mode.BLOCK -> Explain(stringResource(R.string.apps_block_explain))
                Mode.LIMIT -> Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    MinutesPicker(minutes) { minutes = it }
                    WeekendPicker(minutes, weekend) { weekend = it }
                }
            }
        }

        AnimatedVisibility(mode != Mode.BLOCK) {
            Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.apps_opens_title), style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
                    Text(
                        if (opens == 0) stringResource(R.string.apps_opens_any) else pluralStringResource(R.plurals.apps_opens_limit, opens, opens),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(12.dp))
                StepButton(false, stringResource(R.string.apps_opens_less)) { opens = (opens - 1).coerceAtLeast(0) }
                Text(
                    if (opens == 0) "–" else "$opens",
                    Modifier.widthIn(min = 40.dp).semantics { if (opens == 0) hideFromAccessibility() },
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                    textAlign = TextAlign.Center,
                )
                StepButton(true, stringResource(R.string.apps_opens_more)) { opens = (opens + 1).coerceAtMost(50) }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.apps_pause_title), style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
                    Text(
                        stringResource(R.string.apps_pause_explain),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Toggle(pause, stringResource(R.string.apps_pause_title), { pause = it })
            }
            }
        }

        PrimaryButton(
            stringResource(R.string.apps_save),
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                onSave(
                    AppRule(
                        when (mode) {
                            Mode.FREE -> null
                            Mode.BLOCK -> BLOCKED
                            Mode.LIMIT -> minutes
                        },
                        pause,
                        opens.takeIf { it > 0 },
                        weekend.takeIf { mode == Mode.LIMIT },
                    ),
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

/** Otro límite para sábado y domingo. [weekend] null = el mismo que los demás días. */
@Composable
fun WeekendPicker(minutes: Int, weekend: Int?, onChange: (Int?) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.apps_weekend_title), style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
                Text(stringResource(R.string.apps_weekend_explain), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
            Spacer(Modifier.width(12.dp))
            Toggle(weekend != null, stringResource(R.string.apps_weekend_title), { onChange(if (it) minutes else null) })
        }
        if (weekend != null) MinutesPicker(weekend, stringResource(R.string.apps_weekend_caption), onChange = onChange)
    }
}

/** Minutos: número grande que rueda, botones de -/+ y atajos. */
@Composable
fun MinutesPicker(
    minutes: Int,
    caption: String = stringResource(R.string.apps_minutes_per_day),
    presets: List<Int> = dailyPresets,
    onChange: (Int) -> Unit,
) {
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
                StepButton(false, stringResource(R.string.apps_less)) { step(false) }
                Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
                    RollingNumber(minutes, if (largeText()) MaterialTheme.typography.displaySmall else MaterialTheme.typography.displayMedium, colors.onSurface)
                    Text(caption, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
                StepButton(true, stringResource(R.string.apps_more)) { step(true) }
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
                        .slimTarget { 40.dp.roundToPx() }
                        .heightIn(min = 48.dp)
                        .pressable(CircleShape, role = Role.RadioButton) { onChange(p) }
                        .semantics { selected = on },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.fillMaxWidth().heightIn(min = 40.dp).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
                        Text(if (p < 60) "$p" else "${p / 60} h", style = MaterialTheme.typography.labelMedium, color = fg)
                    }
                }
            }
        }
    }
}

@Composable
fun StepButton(plus: Boolean, description: String, onClick: () -> Unit) {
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
