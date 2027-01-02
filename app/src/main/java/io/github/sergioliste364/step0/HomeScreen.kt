package io.github.sergioliste364.step0

import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.FlowRow
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.sergioliste364.step0.focus.FocusCard
import io.github.sergioliste364.step0.limits.ruleOn
import io.github.sergioliste364.step0.limits.BLOCKED
import io.github.sergioliste364.step0.limits.DailyUsage
import io.github.sergioliste364.step0.life.weekReport
import io.github.sergioliste364.step0.onboarding.PermState
import io.github.sergioliste364.step0.onboarding.Permissions
import io.github.sergioliste364.step0.onboarding.openPrivacyPolicy
import io.github.sergioliste364.step0.onboarding.missingPermission
import io.github.sergioliste364.step0.vertical.BlockedApp
import io.github.sergioliste364.step0.vertical.Diagnosis
import io.github.sergioliste364.step0.vertical.ReelsMode
import io.github.sergioliste364.step0.vertical.detectors
import kotlinx.coroutines.launch
import java.time.LocalTime

/** Uso de hoy de una app con límite. */
private data class Timer(val pkg: String, val label: String, val usedMin: Int, val limitMin: Int) {
    val fraction get() = usedMin / limitMin.toFloat()
}

@Composable
fun HomeScreen(
    state: PermState,
    onFix: () -> Unit,
    onOpenApps: () -> Unit,
    onOpenFocus: () -> Unit,
    onOpenCalculator: () -> Unit,
    onOpenUsage: () -> Unit,
) {
    val context = LocalContext.current
    val vertical by remember { Settings.verticalBlocked(context) }.collectAsState(initial = null)
    val rules by remember { Settings.rules(context) }.collectAsState(initial = null)
    val weekend by remember { Settings.weekend(context) }.collectAsState(initial = emptyMap())
    val usage by remember { Settings.usage(context) }.collectAsState(initial = DailyUsage(today()))
    val stops by remember { Settings.stops(context) }.collectAsState(initial = emptyMap())
    val dailyScreen by remember { Settings.dailyScreenMinutes(context) }.collectAsState(initial = null)
    val verticalOn = vertical
    // Las apps desinstaladas no se enseñan, pero su regla vuelve si se instalan otra vez.
    val appRules = remember(rules) { rules?.filterKeys { isInstalled(context, it) } }
    if (verticalOn == null || appRules == null) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) // cargando (instantáneo)
        return
    }

    val day = today()
    val timers = remember(appRules, weekend, usage) {
        appRules.filterValues { it > 0 }.map { (pkg, limit) ->
            Timer(pkg, appLabel(context, pkg), (usage.usedMs(pkg, day) / 60_000).toInt(), ruleOn(limit, weekend[pkg], day) ?: limit)
        }.sortedByDescending { it.fraction }
    }
    val blocked = remember(appRules) {
        appRules.filterValues { it == BLOCKED }.keys.map { it to appLabel(context, it) }.sortedBy { it.second.lowercase() }
    }

    // El hueco de abajo crece con el botón fijo (letra grande).
    var actionHeight by remember { mutableIntStateOf(0) }
    val bottomSpace = maxOf(120.dp, with(LocalDensity.current) { actionHeight.toDp() })
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = bottomSpace),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Header(state.accessibilityOn && !state.serviceStuck, Modifier.enter(0))
            AnimatedVisibility(
                visible = missingPermission(state) || state.serviceStuck,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                when {
                    !state.accessibilityOn ->
                        AlertBanner(stringResource(R.string.home_alert_permission_title), stringResource(R.string.home_alert_permission_body), onFix)
                    state.serviceStuck -> AlertBanner(
                        stringResource(R.string.home_alert_stopped_title),
                        stringResource(R.string.home_alert_stopped_body),
                        { Permissions.openAccessibility(context) },
                    )
                    else ->
                        AlertBanner(stringResource(R.string.home_alert_permission_title), stringResource(R.string.home_alert_battery_body), onFix)
                }
            }
            FocusCard(onOpenFocus, Modifier.enter(1))
            HeroCard(timers, verticalOn.size, blocked.size, Modifier.enter(1))
            StatsRow(verticalOn.size, blocked.size, timers.size, Modifier.enter(2))
            Spacer(Modifier.height(4.dp))
            SectionTitle(stringResource(R.string.home_week_title), Modifier.enter(3)) { TextAction(stringResource(R.string.home_week_usage), onOpenUsage) }
            WeekReportPanel(weekReport(stops, day), dailyScreen, onOpenCalculator, Modifier.enter(3))
            Spacer(Modifier.height(4.dp))
            SectionTitle(stringResource(R.string.home_vertical_title), Modifier.enter(3)) { DiagnosisAction() }
            VerticalContentPanel(verticalOn, state.accessibilityOn, Modifier.enter(3))
            Text(
                stringResource(R.string.home_vertical_web),
                Modifier.padding(horizontal = 4.dp).enter(3),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            SectionTitle(stringResource(R.string.home_timers_title), Modifier.enter(4)) {
                if (timers.isNotEmpty()) TextAction(stringResource(R.string.home_edit), onOpenApps)
            }
            TimersPanel(timers, onOpenApps, Modifier.enter(4))
            Spacer(Modifier.height(4.dp))
            GroupsSection(usage, Modifier.enter(4))
            Spacer(Modifier.height(4.dp))
            SectionTitle(stringResource(R.string.home_using_title), Modifier.enter(5))
            WhileUsingPanel(Modifier.enter(5))
            Spacer(Modifier.height(4.dp))
            SectionTitle(stringResource(R.string.home_blocked_title), Modifier.enter(5)) {
                if (blocked.isNotEmpty()) TextAction(stringResource(R.string.home_edit), onOpenApps)
            }
            BlockedPanel(blocked, onOpenApps, Modifier.enter(5))
            Spacer(Modifier.height(4.dp))
            SectionTitle(stringResource(R.string.home_strict_title), Modifier.enter(6))
            StrictPanel(Modifier.enter(6))
            Spacer(Modifier.height(4.dp))
            BackupSection(Modifier.enter(6))
            PrivacyNote(Modifier.enter(6))
            FontLicense(Modifier.enter(6))
        }
        BottomAction(onOpenApps, Modifier.align(Alignment.BottomCenter).onSizeChanged { actionHeight = it.height })
    }
}

@Composable
private fun Header(active: Boolean, modifier: Modifier = Modifier) {
    // Con letra grande la píldora pasa debajo del titular.
    FlowRow(
        modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.align(Alignment.CenterVertically)) {
            Text(
                stringResource(greeting(LocalTime.now().hour)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(stringResource(R.string.home_headline), Modifier.asHeading(), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
        }
        Box(Modifier.align(Alignment.CenterVertically)) { StatusPill(active) }
    }
}

@Composable
private fun StatusPill(active: Boolean) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .clip(CircleShape)
            .background(colors.surfaceContainer)
            .border(1.dp, colors.outlineVariant, CircleShape)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PulseDot(if (active) colors.primary else colors.error, active)
        AnimatedContent(active, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "estado") {
            Text(
                if (it) stringResource(R.string.home_status_protected) else stringResource(R.string.home_status_paused),
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurface,
            )
        }
    }
}

@Composable
private fun AlertBanner(title: String, body: String, onFix: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .pressable(onClick = onFix)
            .background(colors.errorContainer)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        GlyphIcon(Glyph.ALERT, colors.onErrorContainer)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = colors.onErrorContainer)
            Text(
                body,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onErrorContainer.copy(alpha = 0.8f),
            )
        }
        Text(stringResource(R.string.home_alert_fix), style = MaterialTheme.typography.labelLarge, color = colors.onErrorContainer)
        GlyphIcon(Glyph.ARROW, colors.onErrorContainer, size = 16.dp)
    }
}

/**
 * La pieza protagonista: tarjeta oscura con el tiempo de hoy en grande y un anillo por app con límite.
 * Sin límites, enseña las protecciones activas.
 */
@Composable
private fun HeroCard(timers: List<Timer>, filters: Int, blocked: Int, modifier: Modifier = Modifier) {
    val ink = Ink
    val glow = rememberInfiniteTransition(label = "brillo")
    val drift by glow.animateFloat(0f, 1f, infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Reverse), label = "deriva")
    val ringColors = listOf(ink.accent, ink.accent.copy(alpha = 0.62f), ink.accent.copy(alpha = 0.36f))
    val shownTimers = timers.take(3)

    Column(
        modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(ink.surface)
            .drawBehind {
                // Halo de luz que se mueve muy despacio: da vida sin distraer.
                val center = Offset(size.width * (0.65f + 0.25f * drift), size.height * (0.1f + 0.2f * drift))
                drawCircle(
                    Brush.radialGradient(listOf(ink.warm.copy(alpha = 0.45f), Color.Transparent), center, size.width * 0.7f),
                    radius = size.width * 0.7f,
                    center = center,
                )
            }
            .border(1.dp, ink.line, CardShape)
            .padding(24.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
                val total = shownTimers.isNotEmpty()
                Text(
                    if (total) stringResource(R.string.home_used_today) else stringResource(R.string.home_active_protections),
                    style = MaterialTheme.typography.labelMedium,
                    color = ink.muted,
                )
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    RollingNumber(
                        if (total) timers.sumOf { it.usedMin } else filters + blocked,
                        MaterialTheme.typography.displayMedium,
                        ink.content,
                    )
                    if (total) {
                        Text(
                            "min",
                            Modifier.padding(start = 6.dp, bottom = 10.dp),
                            style = MaterialTheme.typography.titleLarge,
                            color = ink.muted,
                        )
                    }
                }
                Text(
                    if (total) stringResource(R.string.home_budget, timers.sumOf { it.limitMin })
                    else stringResource(
                        R.string.home_summary,
                        stringResource(R.string.home_filters, filters, BlockedApp.entries.size),
                        pluralStringResource(R.plurals.home_blocked_apps, blocked, blocked),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = ink.muted,
                )
            }
            // Los anillos solo adornan: con letra grande dejan el sitio al número.
            if (!largeText()) Box(contentAlignment = Alignment.Center) {
                ProgressRings(
                    values = if (shownTimers.isNotEmpty()) shownTimers.map { it.fraction }
                    else listOf(filters / BlockedApp.entries.size.toFloat()),
                    colors = ringColors,
                    track = ink.content.copy(alpha = 0.08f),
                    modifier = Modifier.size(112.dp),
                    stroke = 11.dp,
                    gap = 5.dp,
                    overColor = MaterialTheme.colorScheme.error,
                )
                GlyphIcon(if (shownTimers.isNotEmpty()) Glyph.TIMER else Glyph.SHIELD, ink.content, size = 22.dp)
            }
        }
        if (shownTimers.isNotEmpty()) {
            Spacer(Modifier.height(20.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(ink.line))
            Spacer(Modifier.height(16.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                shownTimers.forEachIndexed { i, t ->
                    Row(Modifier.semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(if (t.fraction > 1f) MaterialTheme.colorScheme.error else ringColors[i]))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            t.label,
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                            color = ink.content,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text("${t.usedMin} / ${t.limitMin} min", style = MaterialTheme.typography.labelMedium, color = ink.muted)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatsRow(filters: Int, blocked: Int, limited: Int, modifier: Modifier = Modifier) {
    val tiles: @Composable (Modifier) -> Unit = { each ->
        StatTile(Glyph.PHONE, filters, stringResource(R.string.home_stat_filters), each)
        StatTile(Glyph.LOCK, blocked, stringResource(R.string.home_stat_blocked), each)
        StatTile(Glyph.TIMER, limited, stringResource(R.string.home_stat_limited), each)
    }
    // Con letra grande las etiquetas no caben en tres columnas.
    if (largeText()) {
        Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) { tiles(Modifier) }
    } else {
        Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) { tiles(Modifier.weight(1f)) }
    }
}

@Composable
private fun StatTile(glyph: Glyph, value: Int, label: String, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Panel(modifier.semantics(mergeDescendants = true) {}, padding = 16.dp) {
        Box(
            Modifier.size(32.dp).clip(CircleShape).background(colors.primaryContainer),
            contentAlignment = Alignment.Center,
        ) { GlyphIcon(glyph, colors.onPrimaryContainer, size = 16.dp) }
        Spacer(Modifier.height(12.dp))
        RollingNumber(value, MaterialTheme.typography.headlineSmall, colors.onSurface)
        Text(label, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
    }
}

/** Paquete instalado de cada filtro (para enseñar su icono real). */
private fun packageFor(context: Context, app: BlockedApp): String {
    val candidates = detectors.filterValues { it.first == app.key }.keys
    return candidates.firstOrNull { runCatching { context.packageManager.getApplicationInfo(it, 0) }.isSuccess }
        ?: candidates.first()
}

@Composable
private fun VerticalContentPanel(on: Set<String>, serviceOn: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val reelsMode by remember { Settings.reelsMode(context) }.collectAsState(initial = ReelsMode.ALL)
    val exploreBlocked by remember { Settings.exploreBlocked(context) }.collectAsState(initial = false)
    val gate = strictGate()
    var choosingReels by rememberSaveable { mutableStateOf(false) }
    Panel(modifier, padding = 4.dp) {
        BlockedApp.entries.forEachIndexed { i, app ->
            val pkg = remember(app) { packageFor(context, app) }
            val checked = app.key in on
            val hasModes = app == BlockedApp.INSTAGRAM && checked
            if (i > 0) Divider()
            Row(
                Modifier
                    .fillMaxWidth()
                    .then(if (hasModes) Modifier.pressable { choosingReels = true } else Modifier)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppIcon(pkg, app.label, 40.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(app.label, style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
                    AnimatedContent(checked to serviceOn, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "sub") { (c, s) ->
                        Text(
                            when {
                                !c -> stringResource(R.string.home_vertical_allowed)
                                !s -> stringResource(R.string.home_vertical_no_accessibility)
                                hasModes -> stringResource(reelsMode.label)
                                else -> stringResource(R.string.home_vertical_stops)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    if (hasModes) Text(stringResource(R.string.home_vertical_change), style = MaterialTheme.typography.labelMedium, color = colors.primary)
                }
                Toggle(checked, app.label, { on -> gate(!on) { scope.launch { Settings.setVerticalBlocked(context, app, on) } } })
            }
        }
    }
    if (choosingReels) {
        ReelsModeSheet(
            reelsMode,
            exploreBlocked,
            onExplore = { on -> gate(!on) { scope.launch { Settings.setExploreBlocked(context, on) } } },
            onDismiss = { choosingReels = false },
        ) {
            choosingReels = false
            // Entre los demás modos no hay uno más duro: cualquier cambio cuenta como relajar.
            gate(it != reelsMode && it != ReelsMode.ALL) { scope.launch { Settings.setReelsMode(context, it) } }
        }
    }
}

/** Ayuda para cuando un filtro falla: prepara un informe técnico que el usuario comparte si quiere. */
@Composable
private fun DiagnosisAction() {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    var open by rememberSaveable { mutableStateOf(false) }
    val report = Diagnosis.report
    TextAction(if (report == null) stringResource(R.string.home_diag_problem) else stringResource(R.string.home_diag_view)) { open = true }
    if (!open) return
    BottomSheet({ open = false }) {
        Text(
            if (report == null) stringResource(R.string.home_diag_title) else stringResource(R.string.home_diag_ready),
            style = MaterialTheme.typography.titleLarge,
            color = colors.onSurface,
            modifier = Modifier.asHeading(),
        )
        Text(
            if (report == null) {
                stringResource(R.string.home_diag_how)
            } else {
                stringResource(R.string.home_diag_privacy)
            },
            style = MaterialTheme.typography.bodyLarge,
            color = colors.onSurfaceVariant,
        )
        if (!Settings.isServiceEnabled(context) && Permissions.advancedProtectionOn(context)) {
            Text(stringResource(R.string.onb_advanced_protection), style = MaterialTheme.typography.bodyLarge, color = colors.error)
        }
        if (report == null) {
            PrimaryButton(stringResource(R.string.home_diag_start), { Diagnosis.start(); open = false }, Modifier.fillMaxWidth())
        } else {
            Text(
                report,
                Modifier.fillMaxWidth().height(200.dp).verticalScroll(rememberScrollState()),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
            PrimaryButton(
                stringResource(R.string.home_diag_share),
                {
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, report)
                    context.startActivity(Intent.createChooser(send, null))
                },
                Modifier.fillMaxWidth(),
            )
            QuietButton(stringResource(R.string.home_diag_delete), { Diagnosis.clear(); open = false }, Modifier.fillMaxWidth())
        }
    }
}

/** Qué se cierra en Instagram, y el acceso para limpiar a quién se sigue. */
@Composable
private fun ReelsModeSheet(
    current: ReelsMode,
    exploreBlocked: Boolean,
    onExplore: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onSelect: (ReelsMode) -> Unit,
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    BottomSheet(onDismiss) {
        Text(stringResource(R.string.home_reels_title), Modifier.asHeading(), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ReelsMode.entries.forEach { OptionRow(stringResource(it.label), stringResource(it.explain), it == current, { onSelect(it) }) }
        }
        SwitchRow(stringResource(R.string.home_explore_title), stringResource(R.string.home_explore_explain), exploreBlocked, onExplore)
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.onb_cleanup_title), style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
            Text(stringResource(R.string.onb_cleanup_body), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            Text(stringResource(R.string.onb_cleanup_step1), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        QuietButton(stringResource(R.string.onb_cleanup_action), { Permissions.openInstagram(context) }, Modifier.fillMaxWidth())
    }
}

@Composable
private fun TimersPanel(timers: List<Timer>, onOpenApps: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    if (timers.isEmpty()) {
        EmptyState(Glyph.TIMER, stringResource(R.string.home_timers_empty_title), stringResource(R.string.home_timers_empty_body), stringResource(R.string.home_timers_empty_action), onOpenApps, modifier)
        return
    }
    Panel(modifier, padding = 4.dp) {
        timers.forEachIndexed { i, t ->
            if (i > 0) Divider()
            val over = t.fraction >= 1f
            val left = (t.limitMin - t.usedMin).coerceAtLeast(0)
            Row(
                Modifier.fillMaxWidth().pressable(onClick = onOpenApps).padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppIcon(t.pkg, t.label, 40.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            t.label,
                            Modifier.padding(end = 8.dp),
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            if (over) stringResource(R.string.home_timer_out) else pluralStringResource(R.plurals.home_timer_left, left, left),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (over) colors.error else colors.onSurfaceVariant,
                        )
                    }
                    ProgressBar(
                        t.fraction,
                        color = if (t.fraction >= 0.9f) colors.error else colors.primary,
                        track = colors.surfaceContainerHighest,
                    )
                    Text(stringResource(R.string.home_timer_today, t.usedMin, t.limitMin), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun BlockedPanel(blocked: List<Pair<String, String>>, onOpenApps: () -> Unit, modifier: Modifier = Modifier) {
    if (blocked.isEmpty()) {
        EmptyState(Glyph.LOCK, stringResource(R.string.home_blocked_empty_title), stringResource(R.string.home_blocked_empty_body), stringResource(R.string.home_blocked_empty_action), onOpenApps, modifier)
        return
    }
    val colors = MaterialTheme.colorScheme
    Panel(modifier, padding = 0.dp) {
        Row(
            Modifier
                .fillMaxWidth()
                .fadeEdges()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            blocked.forEach { (pkg, label) ->
                Column(
                    Modifier.width(64.dp).pressable(onClick = onOpenApps),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box {
                        AppIcon(pkg, label, 52.dp, Modifier.graphicsLayer { alpha = 0.55f })
                        Box(
                            Modifier
                                .align(Alignment.BottomEnd)
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(colors.onSurface)
                                .border(2.dp, colors.surfaceContainer, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) { GlyphIcon(Glyph.LOCK, colors.surface, size = 12.dp) }
                    }
                    Text(
                        label,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun EmptyState(glyph: Glyph, title: String, body: String, action: String, onAction: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Panel(modifier) {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(colors.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) { GlyphIcon(glyph, colors.onSurfaceVariant, size = 20.dp) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
                Text(body, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier.actionTarget(20.sp).pressable(CircleShape, onClick = onAction).padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(action, style = MaterialTheme.typography.labelLarge, color = colors.primary)
                    GlyphIcon(Glyph.ARROW, colors.primary, size = 16.dp)
                }
            }
        }
    }
}

@Composable
private fun PrivacyNote(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        GlyphIcon(Glyph.SHIELD, colors.onSurfaceVariant, size = 16.dp)
        Text(
            stringResource(R.string.home_privacy),
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
        )
        val context = LocalContext.current
        TextAction(stringResource(R.string.consent_privacy)) { openPrivacyPolicy(context) }
    }
}

/** La OFL pide que su texto viaje con la letra Manrope. */
@Composable
private fun FontLicense(modifier: Modifier = Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }
    Box(modifier) { TextAction(stringResource(R.string.home_font_license)) { open = true } }
    if (!open) return
    val resources = LocalContext.current.resources
    val text = remember { resources.openRawResource(R.raw.manrope_ofl).bufferedReader().use { it.readText() } }
    AlertDialog(
        onDismissRequest = { open = false },
        confirmButton = { TextAction(stringResource(R.string.home_font_license_close)) { open = false } },
        title = { Text(stringResource(R.string.home_font_license)) },
        text = { Text(text, Modifier.verticalScroll(rememberScrollState()), style = MaterialTheme.typography.bodySmall) },
    )
}

@Composable
internal fun TextAction(text: String, onClick: () -> Unit) {
    Text(
        text,
        Modifier.actionTarget(16.sp).widthIn(min = 48.dp).pressable(CircleShape, onClick = onClick).wrapContentSize().padding(horizontal = 8.dp, vertical = 4.dp),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
fun Divider(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(horizontal = 16.dp).height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
}

/** Botón fijo abajo, sobre un velo del color del fondo para que el contenido se funda al pasar por debajo. */
@Composable
private fun BottomAction(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val bg = MaterialTheme.colorScheme.background
    Box(
        modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(bg.copy(alpha = 0f), bg.copy(alpha = 0.92f), bg)))
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(start = 16.dp, end = 16.dp, top = 32.dp, bottom = 16.dp)
            .enter(7),
    ) {
        PrimaryButton(stringResource(R.string.home_manage_apps), onClick, Modifier.fillMaxWidth(), glyph = Glyph.ARROW)
    }
}

/** Máscara que desvanece los bordes de un carrusel horizontal. */
fun Modifier.fadeEdges(): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val edge = 24.dp.toPx() / size.width
        drawRect(
            Brush.horizontalGradient(
                0f to Color.Transparent,
                edge to Color.Black,
                1f - edge to Color.Black,
                1f to Color.Transparent,
            ),
            blendMode = BlendMode.DstIn,
        )
    }
