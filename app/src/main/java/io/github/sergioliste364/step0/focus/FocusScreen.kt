package io.github.sergioliste364.step0.focus

import android.content.Context
import android.text.format.DateFormat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import io.github.sergioliste364.step0.AppIcon
import io.github.sergioliste364.step0.AppInfo
import io.github.sergioliste364.step0.BottomSheet
import io.github.sergioliste364.step0.CardShape
import io.github.sergioliste364.step0.Divider
import io.github.sergioliste364.step0.EmptyState
import io.github.sergioliste364.step0.Glyph
import io.github.sergioliste364.step0.GlyphIcon
import io.github.sergioliste364.step0.IconButton
import io.github.sergioliste364.step0.Ink
import io.github.sergioliste364.step0.LoadingList
import io.github.sergioliste364.step0.MinutesPicker
import io.github.sergioliste364.step0.Panel
import io.github.sergioliste364.step0.PrimaryButton
import io.github.sergioliste364.step0.ProgressBar
import io.github.sergioliste364.step0.QuietButton
import io.github.sergioliste364.step0.SearchField
import io.github.sergioliste364.step0.SecondaryButton
import io.github.sergioliste364.step0.SectionTitle
import io.github.sergioliste364.step0.Segmented
import io.github.sergioliste364.step0.StepButton
import io.github.sergioliste364.step0.Toggle
import io.github.sergioliste364.step0.appLabel
import io.github.sergioliste364.step0.launchableApps
import io.github.sergioliste364.step0.matches
import io.github.sergioliste364.step0.onboarding.Permissions
import io.github.sergioliste364.step0.pressable
import io.github.sergioliste364.step0.strictGate
import io.github.sergioliste364.step0.today
import io.github.sergioliste364.step0.vertical.BlockedApp
import io.github.sergioliste364.step0.vertical.detectors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.ZoneId
import java.util.Date

/** Espera para terminar antes de tiempo cuando se ha pedido que cueste. */
private const val STRICT_WAIT_S = 60

/** "las 16:00", "la 1:30". */
private fun timeText(context: Context, ms: Long): String = withArticle(DateFormat.getTimeFormat(context).format(Date(ms)))

/** 754000 -> "12:34"; con horas, "1:02:34". */
private fun countdown(ms: Long): String {
    val s = (ms + 999) / 1000
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%02d:%02d".format(s / 60, s % 60)
}

/** La hora, actualizada cada segundo mientras se ve la pantalla. */
@Composable
private fun rememberNow(): Long {
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            value = System.currentTimeMillis()
            delay(1_000 - value % 1_000)
        }
    }
    return now
}

private fun phaseTitle(session: Session, phase: Phase) = when {
    phase.kind == PhaseKind.REST -> "Descanso"
    session.pomodoro != null -> "Concentración, ronda ${phase.round}"
    else -> "Concentración"
}

// ---------- Tarjeta del panel ----------

/** Acceso a la concentración desde el panel; con una sesión en marcha, enseña la cuenta atrás. */
@Composable
fun FocusCard(onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val data by remember { FocusStore.data(context) }.collectAsState(initial = null)
    val now = rememberNow()
    val zone = ZoneId.systemDefault()
    val session = data?.active(now, zone)
    val phase = session?.phaseAt(now)
    val next = data?.schedules?.mapNotNull { it.nextStart(now, zone) }?.minOrNull()
    Row(
        modifier
            .fillMaxWidth()
            .pressable(onClick = onOpen)
            .background(colors.primary)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        GlyphIcon(if (phase?.kind == PhaseKind.REST) Glyph.LEAF else Glyph.BOLT, colors.onPrimary)
        Column(Modifier.weight(1f)) {
            Text(
                if (session != null && phase != null) phaseTitle(session, phase) else "Concentrarme",
                style = MaterialTheme.typography.titleMedium,
                color = colors.onPrimary,
            )
            Text(
                when {
                    session != null -> "Hasta ${timeText(context, session.endMs)}"
                    next != null && next - now < 24 * 60 * MINUTE -> "Próximo horario a ${timeText(context, next)}"
                    else -> "Bloquea todo menos lo que necesitas"
                },
                style = MaterialTheme.typography.bodySmall,
                color = colors.onPrimary.copy(alpha = 0.85f),
            )
        }
        if (phase != null) Text(countdown(phase.endMs - now), style = MaterialTheme.typography.titleLarge, color = colors.onPrimary)
        else GlyphIcon(Glyph.ARROW, colors.onPrimary, size = 20.dp)
    }
}

// ---------- Pantalla ----------

private enum class Picking { ALLOWED, BLOCKED, REST }

@Composable
fun FocusScreen(ready: Boolean, notificationsOn: Boolean, onFix: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val stored by remember { FocusStore.data(context) }.collectAsState(initial = null)
    val worked by remember { FocusStore.worked(context) }.collectAsState(initial = emptyMap())
    val now = rememberNow()
    val data = stored
    if (data == null) {
        Box(Modifier.fillMaxSize().background(colors.background)) // cargando (instantáneo)
        return
    }
    val session = data.active(now, ZoneId.systemDefault())
    val phase = session?.phaseAt(now)

    Column(
        Modifier
            .fillMaxSize()
            .background(colors.background)
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 16.dp)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        IconButton(Glyph.BACK, "Volver", onBack)
        if (session != null && phase != null) {
            ActiveSession(data.config, session, phase, now) {
                scope.launch { FocusStore.stop(context, data, System.currentTimeMillis()) }
            }
        } else {
            Setup(data, ready, notificationsOn, now, onFix)
        }
        WorkedPanel(worked)
    }
}

/** Tiempo concentrado: cuenta el trabajo, no los descansos. */
@Composable
private fun WorkedPanel(worked: Map<Long, Long>) {
    val day = today()
    val todayMin = ((worked[day] ?: 0) / MINUTE).toInt()
    val weekMin = (worked.filterKeys { it > day - 7 }.values.sum() / MINUTE).toInt()
    if (weekMin == 0) return
    val colors = MaterialTheme.colorScheme
    SectionTitle("Tiempo concentrado")
    Panel {
        Row {
            listOf("Hoy" to todayMin, "Últimos 7 días" to weekMin).forEach { (label, minutes) ->
                Column(Modifier.weight(1f)) {
                    Text(durationText(minutes), style = MaterialTheme.typography.headlineSmall, color = colors.onSurface)
                    Text(label, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
            }
        }
    }
}

// ---------- Sesión en marcha ----------

@Composable
private fun ActiveSession(config: FocusConfig, session: Session, phase: Phase, now: Long, onStop: () -> Unit) {
    val context = LocalContext.current
    val ink = Ink
    var stopping by rememberSaveable { mutableStateOf(false) }
    val rest = phase.kind == PhaseKind.REST

    Column(
        Modifier.fillMaxWidth().clip(CardShape).background(ink.surface).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(phaseTitle(session, phase), style = MaterialTheme.typography.titleMedium, color = ink.muted)
        Text(countdown(phase.endMs - now), style = MaterialTheme.typography.displayMedium, color = ink.content)
        Spacer(Modifier.height(4.dp))
        ProgressBar(
            (now - phase.startMs).toFloat() / (phase.endMs - phase.startMs),
            color = ink.accent,
            track = ink.raised,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            when {
                phase.endMs == session.endMs -> "Terminas a ${timeText(context, session.endMs)}."
                rest -> "Vuelves a ${timeText(context, phase.endMs)}. Terminas a ${timeText(context, session.endMs)}."
                else -> "Descanso a ${timeText(context, phase.endMs)}. Terminas a ${timeText(context, session.endMs)}."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = ink.muted,
        )
    }

    val open = when {
        rest && config.restApps.isNotEmpty() -> config.restApps
        config.scope == Scope.ALL_EXCEPT -> config.allowed
        else -> emptySet()
    }
    if (open.isNotEmpty()) {
        SectionTitle(if (rest) "Para descansar" else "Apps permitidas")
        AppLinks(open)
    } else if (rest) {
        Text(
            "Deja el móvil un momento: levántate, bebe agua o mira por la ventana.",
            Modifier.padding(horizontal = 4.dp),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    QuietButton("Terminar antes", { if (session.strict) stopping = true else onStop() }, Modifier.fillMaxWidth())
    if (stopping) StopSheet(onDismiss = { stopping = false }, onStop = { stopping = false; onStop() })
}

/** Iconos para abrir directamente las apps que se pueden usar ahora. */
@Composable
private fun AppLinks(pkgs: Set<String>) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val apps = remember(pkgs) { pkgs.map { AppInfo(it, appLabel(context, it)) }.sortedBy { it.label.lowercase() } }
    Panel(padding = 12.dp) {
        apps.chunked(4).forEach { line ->
            Row(Modifier.fillMaxWidth()) {
                line.forEach { app ->
                    Column(
                        Modifier
                            .weight(1f)
                            .pressable {
                                runCatching { context.startActivity(context.packageManager.getLaunchIntentForPackage(app.pkg)) }
                            }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AppIcon(app.pkg, app.label, 48.dp)
                        Text(
                            app.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                repeat(4 - line.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Un minuto para pensárselo. Si se cierra la hoja, la espera empieza de nuevo. */
@Composable
private fun StopSheet(onDismiss: () -> Unit, onStop: () -> Unit) {
    var left by remember { mutableIntStateOf(STRICT_WAIT_S) }
    LaunchedEffect(Unit) {
        while (left > 0) {
            delay(1_000)
            left--
        }
    }
    BottomSheet(onDismiss) {
        Text("¿Seguro que quieres parar?", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
        Text(
            "Pediste que costara salir. Espera un minuto y, si aún quieres, termina la sesión.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        PrimaryButton("Seguir con la sesión", onDismiss, Modifier.fillMaxWidth())
        QuietButton(if (left > 0) "Terminar en $left s" else "Terminar", { if (left == 0) onStop() }, Modifier.fillMaxWidth())
    }
}

// ---------- Preparar la sesión ----------

@Composable
private fun Setup(data: FocusData, ready: Boolean, notificationsOn: Boolean, now: Long, onFix: () -> Unit) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    // Se edita aquí y se guarda a la vez: pulsar rápido no pierde toques mientras se escribe en disco.
    var config by remember { mutableStateOf(data.config) }
    fun change(new: FocusConfig) {
        config = new
        scope.launch { FocusStore.saveConfig(context, new) }
    }
    var picking by rememberSaveable { mutableStateOf<Picking?>(null) }
    var editing by remember { mutableStateOf<Schedule?>(null) }
    val gate = strictGate()

    Column(Modifier.padding(horizontal = 4.dp)) {
        Text("Concentración", style = MaterialTheme.typography.headlineLarge, color = colors.onBackground)
        Text(
            "Elige cuánto rato y qué se bloquea. Al acabar, todo vuelve a la normalidad.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
        )
    }

    Segmented(
        listOf("Sesión", "Pomodoro"),
        if (config.usePomodoro) 1 else 0,
        { change(config.copy(usePomodoro = it == 1)) },
    )
    val total = if (config.usePomodoro) config.pomodoro.totalMinutes else config.minutes
    val summary = "${durationText(total)}, hasta ${timeText(context, now + total * MINUTE)}"
    if (config.usePomodoro) {
        PomodoroPanel(config.pomodoro, summary) { change(config.copy(pomodoro = it)) }
    } else {
        MinutesPicker(config.minutes, summary, listOf(30, 60, 120, 180, 240)) { change(config.copy(minutes = it)) }
    }

    SectionTitle("Qué se bloquea")
    Segmented(
        listOf("Todo menos...", "Solo estas"),
        config.scope.ordinal,
        { change(config.copy(scope = Scope.entries[it])) },
    )
    Panel(padding = 4.dp) {
        if (config.scope == Scope.ALL_EXCEPT) {
            AppsRow("Apps permitidas", "Teléfono, Reloj y Ajustes siempre funcionan", config.allowed.size) { picking = Picking.ALLOWED }
        } else {
            AppsRow("Apps bloqueadas", "El resto del móvil sigue igual", config.blocked.size) { picking = Picking.BLOCKED }
        }
        Divider()
        AppsRow("Apps de descanso", "Solo se abren en las pausas del Pomodoro", config.restApps.size) { picking = Picking.REST }
        Divider()
        SettingRow("Que cueste salir", "Para terminar antes hay que esperar un minuto") {
            Toggle(config.strict, "Que cueste salir", { change(config.copy(strict = it)) })
        }
    }

    val nothing = config.scope == Scope.ONLY && config.blocked.isEmpty()
    when {
        !ready -> SecondaryButton("Falta un permiso para poder bloquear", onFix, Modifier.fillMaxWidth())
        nothing -> SecondaryButton("Elige qué apps bloquear", { picking = Picking.BLOCKED }, Modifier.fillMaxWidth())
        else -> PrimaryButton(
            "Empezar",
            { scope.launch { FocusStore.saveConfig(context, config); FocusStore.start(context, config.newSession(System.currentTimeMillis())) } },
            Modifier.fillMaxWidth(),
            glyph = Glyph.BOLT,
        )
    }
    AnimatedVisibility(!notificationsOn) {
        QuietButton(
            "Activar avisos de descanso y final",
            { Permissions.openNotificationSettings(context) },
            Modifier.fillMaxWidth(),
        )
    }

    SectionTitle("Horarios")
    if (data.schedules.isEmpty()) {
        EmptyState(
            Glyph.TIMER,
            "Sin horarios",
            "Por ejemplo, de lunes a viernes de 16:00 a 19:00. Se activa solo y bloquea lo que has elegido arriba.",
            "Añadir un horario",
            { editing = newSchedule() },
        )
    } else {
        Panel(padding = 4.dp) {
            data.schedules.forEachIndexed { i, s ->
                if (i > 0) Divider()
                SettingRow(
                    "${clockText(s.start)} a ${clockText(s.end)}",
                    daysText(s.days) + if (s.pomodoro) ", con Pomodoro" else "",
                    onClick = { editing = s },
                ) {
                    Toggle(s.enabled, "Horario de ${clockText(s.start)} a ${clockText(s.end)}", { scope.launch { FocusStore.saveSchedule(context, s.copy(enabled = it)) } })
                }
            }
        }
        SecondaryButton("Añadir un horario", { editing = newSchedule() }, Modifier.fillMaxWidth())
    }

    picking?.let { what ->
        val (title, selected) = when (what) {
            Picking.ALLOWED -> "Apps permitidas" to config.allowed
            Picking.BLOCKED -> "Apps bloqueadas" to config.blocked
            Picking.REST -> "Apps de descanso" to config.restApps
        }
        AppsSheet(title, selected, onDismiss = { picking = null }) { apps ->
            // Un TikTok de descanso se salta su filtro: cuenta como relajar.
            val opensTikTok = what == Picking.REST && (apps - config.restApps).any { detectors[it]?.first == BlockedApp.TIKTOK.key }
            gate(opensTikTok) {
                change(
                    when (what) {
                        Picking.ALLOWED -> config.copy(allowed = apps)
                        Picking.BLOCKED -> config.copy(blocked = apps)
                        Picking.REST -> config.copy(restApps = apps)
                    },
                )
            }
        }
    }
    editing?.let { s ->
        ScheduleSheet(
            s,
            isNew = data.schedules.none { it.id == s.id },
            onDismiss = { editing = null },
            onDelete = { scope.launch { FocusStore.deleteSchedule(context, s.id) }; editing = null },
            onSave = { scope.launch { FocusStore.saveSchedule(context, it) }; editing = null },
        )
    }
}

private fun newSchedule() = Schedule(System.currentTimeMillis(), DayOfWeek.entries.take(5).toSet(), 16 * 60, 19 * 60)

@Composable
private fun PomodoroPanel(p: Pomodoro, summary: String, onChange: (Pomodoro) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Panel(padding = 4.dp) {
        Stepper("Concentración", "${p.work} min", p.work, 5..120, 5) { onChange(p.copy(work = it)) }
        Divider()
        Stepper("Descanso", "${p.rest} min", p.rest, 1..30, 1) { onChange(p.copy(rest = it)) }
        Divider()
        Stepper("Descanso largo", "${p.longRest} min, cada $LONG_REST_EVERY rondas", p.longRest, 5..60, 5) { onChange(p.copy(longRest = it)) }
        Divider()
        Stepper("Rondas", "${p.rounds}", p.rounds, 1..12, 1) { onChange(p.copy(rounds = it)) }
    }
    Text(
        summary,
        Modifier.padding(horizontal = 4.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = colors.onSurfaceVariant,
    )
}

@Composable
private fun Stepper(title: String, value: String, current: Int, range: IntRange, step: Int, onChange: (Int) -> Unit) {
    SettingRow(title, value) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StepButton(false, "Menos ${title.lowercase()}") { onChange((current - step).coerceIn(range)) }
            StepButton(true, "Más ${title.lowercase()}") { onChange((current + step).coerceIn(range)) }
        }
    }
}

@Composable
private fun AppsRow(title: String, body: String, count: Int, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    SettingRow(title, body, onClick) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("$count", style = MaterialTheme.typography.titleSmall, color = colors.primary)
            GlyphIcon(Glyph.ARROW, colors.outline, size = 16.dp)
        }
    }
}

@Composable
private fun SettingRow(title: String, body: String, onClick: (() -> Unit)? = null, trailing: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.pressable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
            Text(body, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        trailing()
    }
}

// ---------- Hojas ----------

/** Elegir varias apps. Las elegidas al abrir salen primero. */
@Composable
internal fun AppsSheet(title: String, selected: Set<String>, onDismiss: () -> Unit, onChange: (Set<String>) -> Unit) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    var query by rememberSaveable { mutableStateOf("") }
    val apps by produceState<List<AppInfo>?>(null) {
        value = withContext(Dispatchers.IO) {
            val essentials = FocusStore.essentials(context)
            launchableApps(context).filter { it.pkg !in essentials }.sortedBy { it.pkg !in selected }
        }
    }
    BottomSheet(onDismiss, scroll = false) {
        Column(Modifier.fillMaxHeight(0.88f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = colors.onSurface)
            SearchField(query, { query = it })
            val list = apps
            if (list == null) {
                Box(Modifier.weight(1f)) { LoadingList() }
            } else {
                LazyColumn(Modifier.weight(1f)) {
                    items(list.filter { matches(it.label, query) }, key = { it.pkg }) { app ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AppIcon(app.pkg, app.label, 40.dp)
                            Spacer(Modifier.width(16.dp))
                            Text(
                                app.label,
                                Modifier.weight(1f),
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Toggle(
                                app.pkg in selected,
                                app.label,
                                { onChange(if (it) selected + app.pkg else selected - app.pkg) },
                            )
                        }
                    }
                }
            }
            PrimaryButton("Listo", onDismiss, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun ScheduleSheet(
    initial: Schedule,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
    onSave: (Schedule) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var days by remember { mutableStateOf(initial.days) }
    var pomodoro by remember { mutableStateOf(initial.pomodoro) }
    var start by remember { mutableIntStateOf(initial.start) }
    var end by remember { mutableIntStateOf(initial.end) }
    // true: se está eligiendo la hora de inicio; false: la de fin.
    var pickingStart by remember { mutableStateOf<Boolean?>(null) }
    BottomSheet(onDismiss, scroll = false) {
        Column(
            Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                if (isNew) "Nuevo horario" else "Editar horario",
                style = MaterialTheme.typography.titleLarge,
                color = colors.onSurface,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                DayOfWeek.entries.forEach { d ->
                    val on = d in days
                    Box(
                        Modifier
                            .size(44.dp)
                            .pressable(CircleShape, role = Role.Checkbox) { days = if (on) days - d else days + d }
                            .semantics { selected = on }
                            .background(if (on) colors.primary else colors.surfaceContainerHigh),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            dayLetter(d),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (on) colors.onPrimary else colors.onSurfaceVariant,
                        )
                    }
                }
            }
            Panel(padding = 4.dp) {
                TimeRow("Desde", start) { pickingStart = true }
                Divider()
                TimeRow("Hasta", end) { pickingStart = false }
            }
            if (end <= start) {
                Text(
                    if (end == start) "La hora de inicio y la de fin no pueden ser la misma." else "Termina al día siguiente.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
            Panel(padding = 4.dp) {
                SettingRow("Con Pomodoro", "Usa tus tiempos y tus apps de descanso") {
                    Toggle(pomodoro, "Con Pomodoro", { pomodoro = it })
                }
            }
        }
        PrimaryButton(
            "Guardar",
            { onSave(initial.copy(days = days, start = start, end = end, pomodoro = pomodoro)) },
            Modifier.fillMaxWidth(),
            enabled = days.isNotEmpty() && start != end,
        )
        if (!isNew) QuietButton("Eliminar horario", onDelete, Modifier.fillMaxWidth())
    }
    pickingStart?.let { isStart ->
        ClockDialog(if (isStart) "Desde" else "Hasta", if (isStart) start else end, { pickingStart = null }) {
            if (isStart) start = it else end = it
            pickingStart = null
        }
    }
}

@Composable
private fun TimeRow(label: String, minutes: Int, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().pressable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
        Text(clockText(minutes), style = MaterialTheme.typography.headlineSmall, color = colors.primary)
    }
}

/** La hora se elige en un reloj: los campos de Material para teclearla no dejan escribir encima. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ClockDialog(title: String, minutes: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val state = rememberTimePickerState(minutes / 60, minutes % 60, is24Hour = true)
    Dialog(onDismiss) {
        Column(
            Modifier
                .clip(CardShape)
                .background(colors.surfaceContainerLow)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(title, Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleLarge, color = colors.onSurface)
            Spacer(Modifier.height(16.dp))
            TimePicker(state)
            PrimaryButton("Listo", { onPick(state.hour * 60 + state.minute) }, Modifier.fillMaxWidth())
        }
    }
}
