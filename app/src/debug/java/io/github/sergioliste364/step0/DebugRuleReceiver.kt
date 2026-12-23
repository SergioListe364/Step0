package io.github.sergioliste364.step0

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Solo depuración: pone una regla desde adb para las pruebas en el emulador.
 * adb shell am broadcast -n <paquete>/.DebugRuleReceiver --es pkg <app> --ei rule 0
 * adb shell am broadcast -n <paquete>/.DebugRuleReceiver --es flag welcome_seen
 * adb shell am broadcast -n <paquete>/.DebugRuleReceiver --ez demo true --es used_pkg <app> --ei used_min 12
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
                if (pkg != null) Settings.setRule(context.applicationContext, pkg, rule)
                if (flag != null) Settings.setFlag(context.applicationContext, flag)
                if (demo) {
                    val app = context.applicationContext
                    listOf(6, 9, 4, 11, 7, 8, 5).forEachIndexed { i, n -> Settings.setStops(app, today() - 6 + i, n) }
                    Settings.setDailyScreenMinutes(app, 210)
                }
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
