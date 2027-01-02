package io.github.sergioliste364.step0

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.sergioliste364.step0.focus.FocusScreen
import io.github.sergioliste364.step0.onboarding.OnboardingScreen
import io.github.sergioliste364.step0.onboarding.Permissions
import io.github.sergioliste364.step0.onboarding.Step
import io.github.sergioliste364.step0.onboarding.firstPending
import io.github.sergioliste364.step0.usage.UsageScreen
import io.github.sergioliste364.step0.vertical.VerticalContentBlockerService
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { Step0Theme { App() } }
    }

    /** Con todo configurado, al salir de Step0 su tarjeta desaparece de recientes. */
    var removeOnLeave = false

    /** Si es Step0 quien abre Ajustes o el selector de archivos, hay que poder volver. */
    private var openedOther = false

    @Suppress("OVERRIDE_DEPRECATION", "DEPRECATION")
    override fun startActivityForResult(intent: Intent, requestCode: Int, options: Bundle?) {
        openedOther = true
        super.startActivityForResult(intent, requestCode, options)
    }

    override fun onResume() {
        super.onResume()
        openedOther = false
    }

    override fun onStop() {
        super.onStop()
        if (removeOnLeave && !openedOther && !isChangingConfigurations) finishAndRemoveTask()
    }
}

@Composable
private fun App() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // Todas a la vez: con una sin cargar, el asistente saldría a quien ya lo terminó.
    val flags by remember { Settings.flags(context, FLAGS) }.collectAsState(initial = null)
    var resumes by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        resumes++
        onPauseOrDispose {}
    }
    val done = flags ?: return // aún cargando
    val base = remember(done, resumes) {
        Permissions.state(
            context,
            welcomeSeen = WELCOME in done,
            restrictedConfirmed = RESTRICTED in done,
            notificationsAsked = NOTIFICATIONS_ASKED in done,
            vendorConfirmed = VENDOR_DONE in done,
            newInstall = NEW_INSTALL in done,
            cleanupAsked = CLEANUP_ASKED in done,
        )
    }
    // Activada en Ajustes pero sin correr: Android la paró. Se mira con margen por si aún está arrancando.
    val stuck by produceState(false, base, resumes) {
        value = false
        if (base.accessibilityOn) {
            delay(2_000)
            value = Settings.isServiceEnabled(context) && !VerticalContentBlockerService.running
        }
    }
    val state = base.copy(serviceStuck = stuck)
    // Terminado el asistente, instalar Instagram más tarde no lo vuelve a abrir.
    val finished = firstPending(state) == Step.DONE
    LaunchedEffect(finished) { if (finished) Settings.setFlag(context, CLEANUP_ASKED) }
    var screen by rememberSaveable {
        mutableStateOf(if (firstPending(state) != Step.DONE) Screen.ONBOARDING else Screen.HOME)
    }
    // Con todo configurado, Step0 no sale en recientes: muchas marcas fuerzan el cierre de lo que
    // se desliza ahí, y Android apaga la accesibilidad de una app cerrada a la fuerza.
    // Durante el asistente sí sale, para poder volver desde Ajustes.
    // En Xiaomi, Samsung y Oppo no: allí lo que protege es fijar la tarjeta en recientes
    // (candado / "Mantener abierta" / "Bloquear"), y para eso hace falta que salga.
    val hideFromRecents = screen != Screen.ONBOARDING && state.vendor == null
    LaunchedEffect(hideFromRecents) {
        setExcludeFromRecents(context, hideFromRecents)
        (context as? MainActivity)?.removeOnLeave = hideFromRecents
    }
    var lifeFromOnboarding by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = screen == Screen.APPS || screen == Screen.LIFE || screen == Screen.FOCUS || screen == Screen.USAGE) {
        screen = if (screen == Screen.LIFE && lifeFromOnboarding) Screen.ONBOARDING else Screen.HOME
    }

    AnimatedContent(
        targetState = screen,
        transitionSpec = {
            if (initialState == Screen.ONBOARDING || targetState == Screen.ONBOARDING) {
                // Del asistente al panel (y al revés): fundido con un ligero zoom.
                (fadeIn(tween(400, delayMillis = 80)) + scaleIn(tween(500), initialScale = 0.94f)) togetherWith
                    (fadeOut(tween(200)) + scaleOut(tween(300), targetScale = 1.04f))
            } else {
                // Entre pantallas: la nueva entra desde el lado y la anterior se aparta un poco.
                val forward = targetState.ordinal > initialState.ordinal
                (slideInHorizontally(softSpring()) { if (forward) it else -it / 4 } + fadeIn(tween(250))) togetherWith
                    (slideOutHorizontally(softSpring()) { if (forward) -it / 4 else it } + fadeOut(tween(250)))
            }.using(SizeTransform(clip = false))
        },
        label = "pantalla",
    ) { current ->
        when (current) {
            Screen.ONBOARDING -> OnboardingScreen(
                state = state,
                onWelcomeSeen = { scope.launch { welcomeDone(context) } },
                onRestrictedConfirmed = { scope.launch { Settings.setFlag(context, RESTRICTED) } },
                onVendorConfirmed = { scope.launch { Settings.setFlag(context, VENDOR_DONE) } },
                onNotificationsAsked = {
                    scope.launch { Settings.setFlag(context, NOTIFICATIONS_ASKED) }
                    WeeklyReport.schedule(context)
                },
                onCleanupAsked = { scope.launch { Settings.setFlag(context, CLEANUP_ASKED) } },
                onClose = { screen = Screen.HOME },
                onOpenApps = { screen = Screen.APPS },
                onOpenCalculator = { lifeFromOnboarding = true; screen = Screen.LIFE },
            )
            Screen.HOME -> HomeScreen(
                state,
                onFix = { screen = Screen.ONBOARDING },
                onOpenApps = { screen = Screen.APPS },
                onOpenFocus = { screen = Screen.FOCUS },
                onOpenCalculator = { lifeFromOnboarding = false; screen = Screen.LIFE },
                onOpenUsage = { screen = Screen.USAGE },
            )
            Screen.FOCUS -> FocusScreen(
                ready = state.accessibilityOn && !state.serviceStuck,
                notificationsOn = state.notificationsAllowed,
                onFix = { screen = Screen.ONBOARDING },
                onBack = { screen = Screen.HOME },
            )
            Screen.USAGE -> UsageScreen(onBack = { screen = Screen.HOME })
            Screen.APPS -> AppsScreen(onBack = { screen = Screen.HOME })
            Screen.LIFE -> {
                val daily by remember { Settings.dailyScreenMinutes(context) }.collectAsState(initial = null)
                val back = if (lifeFromOnboarding) Screen.ONBOARDING else Screen.HOME
                ScreenTimeCalculator(daily, stringResource(if (lifeFromOnboarding) R.string.ui_start else R.string.ui_save), onBack = { screen = back }) {
                    scope.launch {
                        Settings.setDailyScreenMinutes(context, it)
                        if (lifeFromOnboarding) welcomeDone(context)
                    }
                    screen = back
                }
            }
        }
    }
}

/** Pantallas, en orden de profundidad (para el sentido de la transición). */
private enum class Screen { ONBOARDING, HOME, APPS, FOCUS, LIFE, USAGE }

private const val WELCOME = "welcome_seen"
/** Solo la tiene quien pasó la bienvenida desde que existe: quien actualiza no ve lo de instalación nueva. */
private const val NEW_INSTALL = "new_install"
private const val CLEANUP_ASKED = "cleanup_asked"
private const val RESTRICTED = "restricted_confirmed"
private const val NOTIFICATIONS_ASKED = "notifications_asked"
// La clave se queda como estaba para no volver a preguntar a quien ya lo hizo en Xiaomi.
private const val VENDOR_DONE = "xiaomi_done"

private val FLAGS = listOf(WELCOME, RESTRICTED, NOTIFICATIONS_ASKED, VENDOR_DONE, NEW_INSTALL, CLEANUP_ASKED)

private suspend fun welcomeDone(context: Context) {
    Settings.startReelsMode(context)
    Settings.setFlag(context, NEW_INSTALL)
    Settings.setFlag(context, WELCOME)
}

private fun setExcludeFromRecents(context: Context, exclude: Boolean) = runCatching {
    context.getSystemService(ActivityManager::class.java).appTasks.forEach { it.setExcludeFromRecents(exclude) }
}
