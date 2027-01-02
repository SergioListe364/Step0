package io.github.sergioliste364.step0

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.sergioliste364.step0.focus.FocusConfig
import io.github.sergioliste364.step0.focus.FocusStore
import io.github.sergioliste364.step0.focus.Pomodoro
import io.github.sergioliste364.step0.limits.Group
import io.github.sergioliste364.step0.limits.Strict
import io.github.sergioliste364.step0.vertical.ReelsMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Solo depuración: pone una regla desde adb para las pruebas en el emulador.
 * adb shell am broadcast -n <paquete>/.DebugRuleReceiver --es pkg <app> --ei rule 0
 * adb shell am broadcast -n <paquete>/.DebugRuleReceiver --es flag welcome_seen
 * adb shell am broadcast -n <paquete>/.DebugRuleReceiver --ez demo true --es used_pkg <app> --ei used_min 12
 * adb shell am broadcast -n <paquete>/.DebugRuleReceiver --ei focus_min 10 --es allowed <app>
 * adb shell am broadcast -n <paquete>/.DebugRuleReceiver --ei work 1 --ei rest 1 --ei rounds 2 --es rest_app <app>
 * adb shell am broadcast -n <paquete>/.DebugRuleReceiver --ez focus_stop true
 * adb shell am broadcast -n <paquete>/.DebugRuleReceiver --es reels FRIENDS
 * adb shell am broadcast -n <paquete>/.DebugRuleReceiver --es pause <app> --ez on true
 * adb shell am broadcast -n <paquete>/.DebugRuleReceiver --ez strict true
 * adb shell am broadcast -n <paquete>/.DebugRuleReceiver --es opens <app> --ei max 2
 * adb shell am broadcast -n <paquete>/.DebugRuleReceiver --es group <app>,<app> --ei min 1   ("-": sin grupos)
 * adb shell am broadcast -n <paquete>/.DebugRuleReceiver --ei stretch 1 --ez counter true
 *   (demo: semana de ejemplo para las capturas; used_*: minutos ya usados hoy de una app)
 */
class DebugRuleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pkg = intent.getStringExtra("pkg")
        val flag = intent.getStringExtra("flag")
        val rule = if (intent.hasExtra("rule")) intent.getIntExtra("rule", 0) else null
        val demo = intent.getBooleanExtra("demo", false)
        val usedPkg = intent.getStringExtra("used_pkg")
        val usedMin = intent.getIntExtra("used_min", 0)
        val result = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext
                if (pkg != null) Settings.setRule(context.applicationContext, pkg, rule, intent.getIntExtra("weekend", 0).takeIf { it > 0 })
                if (flag != null) Settings.setFlag(context.applicationContext, flag)
                if (demo) {
                    listOf(6, 9, 4, 11, 7, 8, 5).forEachIndexed { i, n -> Settings.setStops(app, today() - 6 + i, n) }
                    Settings.setDailyScreenMinutes(app, 210)
                }
                val now = System.currentTimeMillis()
                if (intent.hasExtra("focus_min") || intent.hasExtra("work")) {
                    val config = FocusConfig(
                        allowed = setOfNotNull(intent.getStringExtra("allowed")),
                        restApps = setOfNotNull(intent.getStringExtra("rest_app")),
                        minutes = intent.getIntExtra("focus_min", 60),
                        usePomodoro = intent.hasExtra("work"),
                        pomodoro = Pomodoro(
                            work = intent.getIntExtra("work", 25),
                            rest = intent.getIntExtra("rest", 5),
                            rounds = intent.getIntExtra("rounds", 4),
                        ),
                    )
                    FocusStore.saveConfig(app, config)
                    FocusStore.start(app, config.newSession(now))
                }
                if (intent.getBooleanExtra("focus_stop", false)) FocusStore.stop(app, FocusStore.data(app).first(), now)
                if (intent.hasExtra("stretch")) Settings.setStretchMinutes(app, intent.getIntExtra("stretch", 0))
                if (intent.hasExtra("counter")) Settings.setCounter(app, intent.getBooleanExtra("counter", false))
                if (intent.hasExtra("explore")) Settings.setExploreBlocked(app, intent.getBooleanExtra("explore", false))
                intent.getStringExtra("reels")?.let { Settings.setReelsMode(app, ReelsMode.valueOf(it)) }
                intent.getStringExtra("pause")?.let { Settings.setPaused(app, it, intent.getBooleanExtra("on", true)) }
                intent.getStringExtra("opens")?.let { Settings.setMaxOpens(app, it, intent.getIntExtra("max", 0).takeIf { n -> n > 0 }) }
                intent.getStringExtra("group")?.let { apps ->
                    val group = Group(1, "Prueba", intent.getIntExtra("min", 1), apps.split(",").toSet())
                    Settings.editGroups(app) { if (apps == "-") emptyList() else listOf(group) }
                }
                if (intent.hasExtra("strict")) Settings.editStrict(app) { Strict(intent.getBooleanExtra("strict", false)) }
                if (usedPkg != null) {
                    val usage = Settings.usage(context.applicationContext).first()
                    usage.add(usedPkg, usedMin * 60_000L, today())
                    Settings.saveUsage(context.applicationContext, usage)
                }
            } finally {
                result.finish()
            }
        }
    }
}
