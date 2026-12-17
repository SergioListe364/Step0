package io.github.sergioliste364.step0

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Solo depuración: pone una regla desde adb para las pruebas en el emulador.
 * adb shell am broadcast -n <paquete>/.DebugRuleReceiver --es pkg <app> --ei rule 0
 * adb shell am broadcast -n <paquete>/.DebugRuleReceiver --es flag welcome_seen
 */
class DebugRuleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pkg = intent.getStringExtra("pkg")
        val flag = intent.getStringExtra("flag")
        val rule = if (intent.hasExtra("rule")) intent.getIntExtra("rule", 0) else null
        val result = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (pkg != null) Settings.setRule(context.applicationContext, pkg, rule)
                if (flag != null) Settings.setFlag(context.applicationContext, flag)
            } finally {
                result.finish()
            }
        }
    }
}
