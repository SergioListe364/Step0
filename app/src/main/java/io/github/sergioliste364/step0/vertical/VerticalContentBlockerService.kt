package io.github.sergioliste364.step0.vertical

import android.accessibilityservice.AccessibilityService
import android.app.AlarmManager
import android.content.res.Configuration
import android.graphics.Rect
import android.media.AudioManager
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.text.format.DateFormat
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import android.widget.Toast
import io.github.sergioliste364.step0.BlockKind
import io.github.sergioliste364.step0.BlockOverlay
import io.github.sergioliste364.step0.CounterOverlay
import io.github.sergioliste364.step0.R
import io.github.sergioliste364.step0.Settings
import io.github.sergioliste364.step0.Step0Widget
import io.github.sergioliste364.step0.WeeklyReport
import io.github.sergioliste364.step0.appLabel
import io.github.sergioliste364.step0.focus.FocusData
import io.github.sergioliste364.step0.focus.FocusNotification
import io.github.sergioliste364.step0.focus.FocusStore
import io.github.sergioliste364.step0.focus.Phase
import io.github.sergioliste364.step0.focus.PhaseKind
import io.github.sergioliste364.step0.focus.Scope
import io.github.sergioliste364.step0.focus.Session
import io.github.sergioliste364.step0.focus.withArticle
import io.github.sergioliste364.step0.limits.DailyUsage
import io.github.sergioliste364.step0.limits.Group
import io.github.sergioliste364.step0.limits.Opens
import io.github.sergioliste364.step0.limits.Stretch
import io.github.sergioliste364.step0.limits.Verdict
import io.github.sergioliste364.step0.limits.ruleOn
import io.github.sergioliste364.step0.limits.shouldWarn
import io.github.sergioliste364.step0.limits.verdict
import io.github.sergioliste364.step0.today
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.Date
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Único servicio de Step0:
 * - Saca al usuario de Reels, Shorts, TikTok, Spotlight... y le enseña la pantalla de parada, en la app o en el navegador.
 * - Bloquea apps y cuenta su tiempo de uso diario.
 * - En una sesión de concentración, cierra lo que no toca en cada fase.
 * No guarda ni envía nada de lo que ve en pantalla; solo el tiempo de uso por app, en el móvil.
 */
class VerticalContentBlockerService : AccessibilityService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main + CoroutineExceptionHandler { _, _ -> })
    private val handler = Handler(Looper.getMainLooper())

    @Volatile private var verticalOn: Set<String> = emptySet()
    @Volatile private var reelsMode = ReelsMode.ALL
    @Volatile private var exploreBlocked = false
    /** Solo se toca desde [detectThread]. */
    private val reelsGuard = InstagramReelsGuard()
    private val exploreGuard = ExploreGuard()
    private var rules: Map<String, Int> = emptyMap()
    private var weekend: Map<String, Int> = emptyMap()
    private var usage = DailyUsage(today())
    private var groups: List<Group> = emptyList()
    private var maxOpens: Map<String, Int> = emptyMap()
    private var opens = Opens(DailyUsage(today()))
    /** Apps con pausa, y hasta cuándo se pueden usar las que se ha elegido abrir (elapsedRealtime). */
    private var paused: Set<String> = emptySet()
    private val openUntil = mutableMapOf<String, Long>()
    private val stretch = Stretch()
    private var stretchMin = 0
    private var counterOn = false

    @Volatile private var focus = FocusData()
    private var focusSession: Session? = null
    @Volatile private var focusPhase: Phase? = null
    /** Cuándo toca volver a mirar la concentración (hora del reloj). */
    private var focusNextMs = Long.MAX_VALUE
    /** Apps que se pueden bloquear al concentrarse; se vacía en cada fase por si se instala algo. */
    private val blockable = mutableMapOf<String, Boolean>()
    private var lastBackMs = 0L

    /** App con regla que está en primer plano, y cuándo se contó por última vez. */
    private var current: String? = null
    private var lastTick = 0L
    private var lastSave = 0L
    private val warned = mutableSetOf<String>()

    /** Hilo aparte para leer la pantalla: si una app tiene mucha interfaz, no bloquea el servicio. */
    private val detectThread = HandlerThread("step0-detect").apply { start() }
    private val detectHandler = Handler(detectThread.looper)
    private val detecting = AtomicBoolean(false)
    @Volatile private var lastFocusMs = 0L
    private val overlay by lazy { BlockOverlay(this) }
    private val counter by lazy { CounterOverlay(this) }
    private var lastClosedPkg: String? = null
    private var lastClosedAt = 0L

    override fun onServiceConnected() {
        running = true
        Step0Widget.refresh(this)
        WeeklyReport.schedule(this)
        // Si el proceso murió en plena sesión, su aviso puede haberse quedado; si sigue en marcha, vuelve a salir.
        FocusNotification.end(this, completed = false)
        // Si el móvil estaba apagado el lunes, el informe sale ahora.
        if (LocalDate.now().dayOfWeek != DayOfWeek.MONDAY || LocalTime.now().hour >= 10) {
            scope.launch { WeeklyReport.show(this@VerticalContentBlockerService) }
        }
        scope.launch {
            Settings.verticalBlocked(this@VerticalContentBlockerService).collect { verticalOn = it }
        }
        scope.launch {
            Settings.reelsMode(this@VerticalContentBlockerService).collect { reelsMode = it }
        }
        scope.launch {
            Settings.exploreBlocked(this@VerticalContentBlockerService).collect { exploreBlocked = it }
        }
        scope.launch {
            Settings.stretchMinutes(this@VerticalContentBlockerService).collect { stretchMin = it }
        }
        scope.launch {
            Settings.counter(this@VerticalContentBlockerService).collect {
                counterOn = it
                if (!it) counter.hide()
            }
        }
        scope.launch {
            // Primero lo ya usado hoy: si se empezara a contar antes, al guardar se perdería.
            usage = Settings.usage(this@VerticalContentBlockerService).first()
            opens = Opens(Settings.opens(this@VerticalContentBlockerService).first())
            launch {
                Settings.groups(this@VerticalContentBlockerService).collect {
                    groups = it
                    listen()
                    Step0Widget.refresh(this@VerticalContentBlockerService)
                }
            }
            launch {
                Settings.weekend(this@VerticalContentBlockerService).collect {
                    weekend = it
                    Step0Widget.refresh(this@VerticalContentBlockerService)
                }
            }
            launch {
                Settings.maxOpens(this@VerticalContentBlockerService).collect {
                    maxOpens = it
                    listen()
                }
            }
            launch {
                Settings.rules(this@VerticalContentBlockerService).collect {
                    rules = it
                    listen()
                    Step0Widget.refresh(this@VerticalContentBlockerService)
                }
            }
            launch {
                Settings.paused(this@VerticalContentBlockerService).collect {
                    paused = it
                    listen()
                }
            }
            FocusStore.data(this@VerticalContentBlockerService).collect {
                focus = it
                runCatching { refreshFocus() }
            }
        }
    }

    /**
     * Solo recibimos eventos de las apps que importan. Con "todo menos..." importan todas,
     * pero únicamente mientras dura la sesión y solo se mira qué app es.
     */
    private fun listen() {
        val packages = detectors.keys + browsers.keys + rules.keys + groups.flatMap { it.apps } + maxOpens.keys + paused +
            focus.config.blocked + focus.config.restApps
        val all = focusPhase != null && focus.config.scope == Scope.ALL_EXCEPT
        serviceInfo = serviceInfo.apply { packageNames = if (all) null else packages.toTypedArray() }
    }

    // --- Concentración ---

    private val focusAlarm = AlarmManager.OnAlarmListener { runCatching { refreshFocus() } }

    /** Mira en qué fase estamos, avisa si ha cambiado y programa el próximo cambio. */
    private fun refreshFocus() {
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val before = focusSession
        val oldPhase = focusPhase
        val session = focus.active(now, zone)
        val phase = session?.phaseAt(now)
        focusSession = session
        focusPhase = phase
        blockable.clear()
        listen()

        if (before != null && phase != oldPhase) {
            scope.launch { FocusStore.addWork(this@VerticalContentBlockerService, before, now) }
        }
        // La sesión a mano ha terminado (quizá con el móvil apagado): se apunta y se borra.
        focus.manual?.takeIf { now >= it.endMs }?.let { done ->
            scope.launch { FocusStore.finish(this@VerticalContentBlockerService, done) }
        }
        if (phase != oldPhase) {
            if (phase != null && session != null) FocusNotification.show(this, session, phase)
            else FocusNotification.end(this, completed = before != null && now >= before.endMs)
            Step0Widget.refresh(this)
            // La app que ya estaba abierta también cuenta.
            rootInActiveWindow?.packageName?.toString()?.let(::onForeground)
        }

        focusNextMs = focus.nextChange(now, zone) ?: Long.MAX_VALUE
        val alarms = getSystemService(AlarmManager::class.java)
        alarms.cancel(focusAlarm)
        if (focusNextMs != Long.MAX_VALUE) {
            // Con un listener no hace falta el permiso de alarmas exactas.
            alarms.setExact(AlarmManager.RTC_WAKEUP, focusNextMs, "step0-focus", focusAlarm, handler)
        }
    }

    /** ¿Se cierra esta app en la fase [kind]? */
    private fun focusBlocks(pkg: String, kind: PhaseKind): Boolean =
        focus.config.blocks(pkg, kind, focusSession?.pomodoro != null) &&
            blockable.getOrPut(pkg) { FocusStore.canBlock(this, pkg) }

    /** Apps cuyo tiempo se cuenta. */
    private fun timed(pkg: String) = pkg in rules || groups.any { pkg in it.apps }

    /** Apps que hay que vigilar mientras están abiertas: con límites, con pausa, con aviso de rato largo, o que se cierran en alguna fase. */
    private fun watched(pkg: String): Boolean =
        timed(pkg) || pkg in maxOpens || pkg in paused || stretchMin > 0 && pkg in detectors || focusPhase != null && focusBlocks(pkg, PhaseKind.WORK)

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        // Un fallo aquí haría que Android pare el servicio para siempre: nunca dejamos que escape.
        try {
            val pkg = event.packageName?.toString() ?: return
            // Por si la alarma llega tarde (móvil en reposo).
            if (System.currentTimeMillis() >= focusNextMs) refreshFocus()
            // Cualquier evento de una app con regla cuenta como "en uso": así se vuelve a contar
            // tras bajar la cortina de notificaciones, que no genera un cambio de ventana.
            if (pkg != current && watched(pkg) &&
                (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && !isLoosePane(event) ||
                    rootInActiveWindow?.packageName?.toString() == pkg)
            ) {
                onForeground(pkg)
            }
            if (event.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED && pkg == INSTAGRAM) onInstagramScroll(event)
            val app = detectors[pkg]
            val addressBar = browsers[pkg]?.takeIf { verticalOn.isNotEmpty() }
            if ((addressBar != null || app != null && app.first in verticalOn && !isRestApp(pkg, app.first)) &&
                detecting.compareAndSet(false, true)
            ) {
                detectHandler.post {
                    try {
                        if (addressBar != null) blockSite(pkg, addressBar) else blockVertical(pkg)
                    } catch (_: Exception) {
                    } finally {
                        detecting.set(false)
                    }
                }
            }
        } catch (_: Exception) {
        }
    }

    /**
     * Un panel suelto, no una pantalla que se abre: el feed de Google pegado al escritorio avisa cada vez
     * que se vuelve al inicio, aunque no se vea. Si está a la vista, se nota porque es la ventana activa.
     */
    private fun isLoosePane(event: AccessibilityEvent) = event.className?.startsWith("android.widget.") == true

    // --- Bloqueo y temporizador de apps ---

    private fun onForeground(pkg: String) {
        if (pkg == current) return
        stopCounting()
        if (!watched(pkg)) return
        current = pkg
        lastTick = SystemClock.elapsedRealtime()
        // Con la pantalla apagada no se enseña nada: taparía la de bloqueo del móvil.
        if (!interactive() || enforce(pkg)) handler.postDelayed(tick, TICK_MS)
    }

    private fun interactive() = getSystemService(PowerManager::class.java).isInteractive

    /** En pantalla dividida la app puede estar a la vista sin ser la ventana activa. */
    private fun visible(pkg: String) = windows.any {
        it.type == AccessibilityWindowInfo.TYPE_APPLICATION && !it.isInPictureInPictureMode &&
            it.root?.packageName?.toString() == pkg
    }

    private val tick = object : Runnable {
        override fun run() = try { step() } catch (_: Exception) { Unit }

        private fun step() {
            val pkg = current ?: return
            val now = SystemClock.elapsedRealtime()
            val front = rootInActiveWindow?.packageName?.toString()
            // Pantalla apagada, cortina de notificaciones o Step0 encima: la app sigue debajo, pero no se usa.
            val on = interactive()
            if (!on || front == null || front == SYSTEM_UI || front == packageName) {
                // Mirar un aviso no es salir de la app: al volver no cuenta como abrirla otra vez.
                if (on && pkg in maxOpens) opens.keep(pkg, now)
                if (!on || front != null) counter.hide()
                lastTick = now
                handler.postDelayed(this, TICK_MS)
                return
            }
            if (front != pkg && !visible(pkg)) {
                stopCounting()
                return
            }
            if (timed(pkg)) usage.add(pkg, now - lastTick, today())
            stretch.add(pkg, now - lastTick, now)
            lastTick = now
            if (now - lastSave > SAVE_MS) save()
            if (enforce(pkg)) handler.postDelayed(this, TICK_MS)
        }
    }

    /** Devuelve false si la app ha quedado bloqueada. */
    private fun enforce(pkg: String): Boolean {
        val rule = ruleOn(rules[pkg], weekend[pkg], today())
        val used = usage.usedMs(pkg, today())
        val v = verdict(rule, used)
        val phase = focusPhase?.takeIf { focusBlocks(pkg, it.kind) }
        val mine = groups.filter { pkg in it.apps }
        val group = mine.firstOrNull { verdict(it.minutesOn(today()), it.usedMs(usage, today())) != Verdict.ALLOWED }
        val now = SystemClock.elapsedRealtime()
        val tooMany = opens.exhausted(pkg, maxOpens[pkg], now, today())
        if (v == Verdict.ALLOWED && phase == null && group == null && !tooMany) {
            if (shouldWarn(rule, used)) warn(pkg, appLabel(this, pkg))
            mine.forEach { if (shouldWarn(it.minutesOn(today()), it.usedMs(usage, today()))) warn("grupo ${it.id}", it.name) }
            if (pkg in paused && SystemClock.elapsedRealtime() >= (openUntil[pkg] ?: 0) && !inCall()) {
                stopCounting()
                askPause(pkg, BlockKind.PAUSE) { openUntil[pkg] = SystemClock.elapsedRealtime() + PAUSE_OPEN_MS }
                return false
            }
            val stretchMs = stretch.ms(pkg, now)
            if (stretchMin > 0 && stretchMs >= stretchMin * 60_000L && !inCall()) {
                stopCounting()
                val using = opens.inUse(pkg, now)
                askPause(pkg, BlockKind.STRETCH, stretchMs) {
                    if (using) opens.resume(pkg, SystemClock.elapsedRealtime())
                }
                stretch.reset(pkg)
                return false
            }
            if (pkg in maxOpens && opens.use(pkg, now, today())) saveOpens()
            showCounter(pkg, rule, used, mine)
            return true
        }
        stopCounting()
        countStop()
        // Primero al inicio (siempre funciona), y encima la pantalla de Step0.
        goHome()
        // Recién cerrada la pantalla, a la app aún le pueden llegar eventos mientras se va al inicio:
        // basta con volver al inicio, sin abrirla otra vez encima del escritorio.
        if (pkg == lastClosedPkg && SystemClock.uptimeMillis() - lastClosedAt < REOPEN_GAP_MS) return false
        // Al cerrarla, otra vez al inicio: si la app aún se estaba abriendo, no queda debajo.
        val kind = when {
            phase?.kind == PhaseKind.WORK -> BlockKind.FOCUS
            phase?.kind == PhaseKind.REST -> BlockKind.REST
            v == Verdict.BLOCKED -> BlockKind.BLOCKED
            v == Verdict.LIMIT_REACHED -> BlockKind.LIMIT
            group != null -> BlockKind.GROUP
            else -> BlockKind.OPENS
        }
        val note = when (kind) {
            BlockKind.GROUP -> group?.name
            BlockKind.OPENS -> maxOpens[pkg]?.let { resources.getQuantityString(R.plurals.block_times, it, it) }
            else -> phase?.let { focusNote(it) }
        }
        val shownMs = if (kind == BlockKind.GROUP && group != null) group.usedMs(usage, today()) else used
        overlay.show(pkg, kind, shownMs, note) { leave(pkg) }
        return false
    }

    /** De todos los límites de la app, el que antes se acaba. */
    private fun showCounter(pkg: String, rule: Int?, used: Long, mine: List<Group>) {
        if (!counterOn || !timed(pkg)) return
        val limits = listOfNotNull(rule?.let { used to it }) + mine.map { it.usedMs(usage, today()) to it.minutesOn(today()) }
        val (ms, max) = limits.minBy { (ms, max) -> max * 60_000L - ms }
        counter.show(getString(R.string.widget_used, (ms / 60_000).toInt(), max))
    }

    /** Aviso de que queda un minuto, una vez al día por app o grupo. */
    private fun warn(id: String, name: String) {
        if (warned.add("${usage.day}:$id")) Toast.makeText(this, getString(R.string.block_one_minute_left, name), Toast.LENGTH_LONG).show()
    }

    private fun saveOpens() {
        val snapshot = DailyUsage(opens.count.day, opens.count.snapshot())
        saving.launch { Settings.saveOpens(this@VerticalContentBlockerService, snapshot) }
    }

    /** La pausa no puede tapar los botones de una llamada o videollamada. */
    private fun inCall() = getSystemService(AudioManager::class.java).mode != AudioManager.MODE_NORMAL

    private fun leave(pkg: String) {
        lastClosedPkg = pkg
        lastClosedAt = SystemClock.uptimeMillis()
        goHome()
    }

    /** La app se queda debajo, tal como se abrió (por ejemplo, en el chat de una notificación). */
    private fun askPause(pkg: String, kind: BlockKind, usedMs: Long = 0, onOpen: () -> Unit = {}) {
        // Recién descartada, aún llegan eventos suyos mientras se va al inicio.
        if (pkg == lastClosedPkg && SystemClock.uptimeMillis() - lastClosedAt < REOPEN_GAP_MS) return goHome()
        overlay.show(
            pkg,
            kind,
            usedMs,
            onOpen = {
                onOpen()
                handler.postDelayed({ runCatching { resume(pkg) } }, 400)
            },
        ) {
            countStop()
            leave(pkg)
        }
    }

    /** Tras la pausa: se vuelve a contar, y si se había ido al inicio con la pausa delante, se abre. */
    private fun resume(pkg: String) {
        if (rootInActiveWindow?.packageName?.toString() == pkg) onForeground(pkg)
        else packageManager.getLaunchIntentForPackage(pkg)?.let(::startActivity)
    }

    private fun focusNote(phase: Phase): String {
        val until = withArticle(DateFormat.getTimeFormat(this).format(Date(phase.endMs)))
        val text = when {
            phase.kind == PhaseKind.REST -> R.string.block_note_back
            phase.endMs == focusSession?.endMs -> R.string.block_note_end
            else -> R.string.block_note_break
        }
        return getString(text, until)
    }

    /** TikTok es todo vídeo vertical: si es una app de descanso, en el descanso se deja abrir. */
    private fun isRestApp(pkg: String, key: String): Boolean =
        key == BlockedApp.TIKTOK.key && focusPhase?.kind == PhaseKind.REST && pkg in focus.config.restApps

    /**
     * Al inicio. Se repite pasado un momento: si la app bloqueada aún estaba con la animación
     * de apertura, el primer "inicio" a veces no llega a sacarla.
     */
    private fun goHome() {
        performGlobalAction(GLOBAL_ACTION_HOME)
        handler.postDelayed({ performGlobalAction(GLOBAL_ACTION_HOME) }, 600)
    }

    private fun stopCounting() {
        if (current == null) return
        handler.removeCallbacks(tick)
        counter.hide()
        current = null
        save()
    }

    private fun save() {
        lastSave = SystemClock.elapsedRealtime()
        val snapshot = DailyUsage(usage.day, usage.snapshot())
        saving.launch {
            Settings.saveUsage(this@VerticalContentBlockerService, snapshot)
            Step0Widget.refresh(this@VerticalContentBlockerService)
        }
    }

    // --- Contenido vertical ---

    private fun blockVertical(pkg: String) {
        val (key, detector) = detectors[pkg] ?: return
        if (key !in verticalOn) return
        val root = rootInActiveWindow ?: return
        if (root.packageName?.toString() != pkg) return
        val screen = NodeAdapter(root, Rect().also(root::getBoundsInScreen))
        val instagram = if (pkg == INSTAGRAM) instagramScreen(screen) else null
        val now = SystemClock.uptimeMillis()
        if (instagram != null && exploreBlocked) {
            exploreGuard.tap(instagram, isExploreGrid(screen), now)?.let { click(root, it) || click(root, FEED_TAB_ID) }
        }
        val close = if (instagram != null) reelsGuard.shouldClose(instagram, reelsMode, now, showsFollowButton(screen))
        else detector.isVertical(screen)
        Diagnosis.capture(screen, close) {
            "$pkg ${runCatching { packageManager.getPackageInfo(pkg, 0).versionName }.getOrNull()}"
        }
        // En la pestaña Reels, "atrás" puede cerrar Instagram: mejor pasar a la de inicio.
        if (close) leaveVertical(pkg) { instagram == InstagramScreen.REELS_TAB && click(root, FEED_TAB_ID) }
    }

    /**
     * En un navegador se lee la barra de direcciones, y solo cuando no se está escribiendo en ella. Si está
     * escondida, se busca el reproductor de Shorts por su nombre interno.
     * La dirección se compara aquí mismo y se olvida.
     */
    private fun blockSite(pkg: String, addressBar: List<String>) {
        val root = rootInActiveWindow ?: return
        if (root.packageName?.toString() != pkg) return
        val bar = addressBar.firstNotNullOfOrNull { id ->
            root.findAccessibilityNodeInfosByViewId(id).firstOrNull { it.isVisibleToUser }
        }
        if (bar == null) {
            // Al deslizar, el navegador esconde la barra y YouTube cambia de vídeo sin volver a enseñarla.
            if (BlockedApp.YOUTUBE.key in verticalOn && root.find(WEB_SHORTS)?.isVisibleToUser == true) leaveVertical(pkg)
            return
        }
        if (bar.isFocused) return
        val box = if (bar.text == null && bar.contentDescription == null) bar.find(FIREFOX_URL) ?: return else bar
        val site = verticalSite((box.text ?: box.contentDescription ?: return).toString()) ?: return
        if (site.key in verticalOn) leaveVertical(pkg)
    }

    /** Los IDs de Compose y de las páginas web no se encuentran con findAccessibilityNodeInfosByViewId: hay que recorrerlo. */
    private fun AccessibilityNodeInfo.find(id: String, webDepth: Int = 4): AccessibilityNodeInfo? {
        if (viewIdResourceName == id) return this
        // Dentro de una página, solo los primeros niveles: puede tener miles de elementos.
        val left = if (webDepth < 4 || className == "android.webkit.WebView") webDepth - 1 else webDepth
        if (left > 0) for (i in 0 until childCount) getChild(i)?.find(id, left)?.let { return it }
        return null
    }

    /** Sale con "atrás", o con [instead] si lo consigue; si no basta, al inicio. */
    private fun leaveVertical(pkg: String, instead: () -> Boolean = { false }) {
        val now = System.currentTimeMillis()
        when (chooseAction(now, lastBackMs)) {
            Exit.BACK -> {
                if (!instead()) performGlobalAction(GLOBAL_ACTION_BACK)
                lastBackMs = now
                showFocus(pkg)
            }
            Exit.HOME -> { performGlobalAction(GLOBAL_ACTION_HOME); lastBackMs = 0L; showFocus(pkg) }
            Exit.WAIT -> Unit
        }
    }

    private fun click(root: AccessibilityNodeInfo, id: String): Boolean =
        root.findAccessibilityNodeInfosByViewId(id)
            .any { it.isVisibleToUser && it.performAction(AccessibilityNodeInfo.ACTION_CLICK) }

    /** Deslizar dentro del visor de reels. El que se desplaza puede ser el visor o la lista que lleva dentro. */
    private fun onInstagramScroll(event: AccessibilityEvent) {
        val source = event.source ?: return
        val index = event.fromIndex
        detectHandler.post {
            runCatching {
                if (source.viewIdResourceName == REELS_PAGER_ID || source.parent?.viewIdResourceName == REELS_PAGER_ID) {
                    reelsGuard.onPagerScrolled(index, SystemClock.uptimeMillis())
                    // Aquí mismo: la comprobación de este evento se salta si ya había otra en marcha.
                    if (BlockedApp.INSTAGRAM.key in verticalOn) blockVertical(INSTAGRAM)
                }
            }
        }
    }

    private var lastStopMs = 0L

    /** Para el informe semanal. Una parada cada pocos segundos como mucho, para no contar dos veces. */
    private fun countStop() {
        handler.post {
            val now = SystemClock.elapsedRealtime()
            if (now - lastStopMs < FOCUS_GAP_MS) return@post
            lastStopMs = now
            scope.launch {
                Settings.addStop(this@VerticalContentBlockerService)
                Step0Widget.refresh(this@VerticalContentBlockerService)
            }
        }
    }

    /** Tras salir del vídeo, una pantalla breve de parada en vez de sacarte sin más. */
    private fun showFocus(pkg: String) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastFocusMs < FOCUS_GAP_MS) return
        lastFocusMs = now
        countStop()
        // Con un pequeño margen, para que el "atrás" llegue a la app y no a esta pantalla.
        handler.postDelayed({
            runCatching { overlay.show(pkg, BlockKind.VERTICAL) }
        }, 350)
    }

    /** Al cambiar el idioma, la notificación y el widget se vuelven a escribir. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val language = newConfig.locales.toLanguageTags()
        if (language == shownLanguage) return
        shownLanguage = language
        val session = focusSession
        val phase = focusPhase
        if (session != null && phase != null) FocusNotification.show(this, session, phase)
        Step0Widget.refresh(this)
    }

    private var shownLanguage: String? = null

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        running = false
        Step0Widget.refresh(this)
        runCatching { overlay.hide() }
        runCatching { stopCounting() }
        runCatching { getSystemService(AlarmManager::class.java).cancel(focusAlarm) }
        scope.cancel()
        detectThread.quitSafely()
        super.onDestroy()
    }

    companion object {
        /** El servicio está conectado y funcionando (para avisar si Android lo ha parado). */
        @Volatile var running = false
            private set

        /** Aparte, para que lo último contado se guarde aunque el servicio se esté cerrando. */
        private val saving = CoroutineScope(SupervisorJob() + Dispatchers.Main + CoroutineExceptionHandler { _, _ -> })

        private const val SYSTEM_UI = "com.android.systemui"
        private const val TICK_MS = 1_000L
        private const val SAVE_MS = 30_000L
        private const val FOCUS_GAP_MS = 3_000L
        private const val PAUSE_OPEN_MS = 5 * 60_000L
        private const val REOPEN_GAP_MS = 1_500L
        private const val INSTAGRAM = "com.instagram.android"
    }
}

/** Adapta AccessibilityNodeInfo a ScreenNode; los hijos se leen solo si hacen falta. */
private class NodeAdapter(private val node: AccessibilityNodeInfo, private val screen: Rect) : ScreenNode {
    private val bounds by lazy { Rect().also(node::getBoundsInScreen) }
    override val viewId get() = node.viewIdResourceName
    override val className get() = node.className?.toString()
    override val contentDescription get() = node.contentDescription?.toString()
    override val isSelected get() = node.isSelected
    override val isScrollable get() = node.isScrollable
    override val isLongClickable get() = node.isLongClickable
    override val widthFraction get() = bounds.width().toFloat() / screen.width().coerceAtLeast(1)
    override val heightFraction get() = bounds.height().toFloat() / screen.height().coerceAtLeast(1)
    override val children get() = (0 until node.childCount).asSequence()
        .mapNotNull { node.getChild(it) }
        .filter { it.isVisibleToUser }
        .map { NodeAdapter(it, screen) }

    override fun visibleByViewId(fullId: String) =
        node.findAccessibilityNodeInfosByViewId(fullId).asSequence()
            .filter { it.isVisibleToUser }
            .map { NodeAdapter(it, screen) }
}
