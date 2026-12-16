package io.github.sergioliste364.step0

import android.content.Intent
import android.os.Bundle
import android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.sergioliste364.step0.limits.BLOCKED
import io.github.sergioliste364.step0.limits.DailyUsage
import io.github.sergioliste364.step0.limits.formatMinutes
import io.github.sergioliste364.step0.vertical.BlockedApp
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { MaterialTheme { HomeScreen() } }
    }
}

@Composable
fun HomeScreen() {
    Scaffold { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Step0", style = MaterialTheme.typography.headlineLarge)
            VerticalContentCard()
            LimitsCards()
        }
    }
}

@Composable
private fun VerticalContentCard() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var serviceOn by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        serviceOn = Settings.isServiceEnabled(context)
        onPauseOrDispose {}
    }
    val blocked by remember { Settings.verticalBlocked(context) }.collectAsState(initial = emptySet())

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Contenido vertical", style = MaterialTheme.typography.titleMedium)
            Text(
                if (serviceOn) "Servicio de accesibilidad activo" else "Servicio de accesibilidad desactivado",
                style = MaterialTheme.typography.bodyMedium,
            )
            if (!serviceOn) {
                Button(onClick = { context.startActivity(Intent(ACTION_ACCESSIBILITY_SETTINGS)) }) {
                    Text("Activar en Ajustes")
                }
            }
            BlockedApp.entries.forEach { app ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(app.label, Modifier.weight(1f))
                    Switch(
                        checked = app.key in blocked,
                        onCheckedChange = { on -> scope.launch { Settings.setVerticalBlocked(context, app, on) } },
                    )
                }
            }
        }
    }
}

@Composable
private fun LimitsCards() {
    val context = LocalContext.current
    val rules by remember { Settings.rules(context) }.collectAsState(initial = emptyMap())
    val usage by remember { Settings.usage(context) }.collectAsState(initial = DailyUsage(today()))
    val openApps = { context.startActivity(Intent(context, AppsActivity::class.java)) }
    val blocked = rules.filterValues { it == BLOCKED }.keys
    val limited = rules.filterValues { it > 0 }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Apps bloqueadas", style = MaterialTheme.typography.titleMedium)
            Text(
                if (blocked.isEmpty()) "Ninguna" else blocked.joinToString { appLabel(context, it) },
                style = MaterialTheme.typography.bodyMedium,
            )
            Button(onClick = openApps) { Text("Elegir apps") }
        }
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Temporizadores", style = MaterialTheme.typography.titleMedium)
            if (limited.isEmpty()) Text("Ninguno", style = MaterialTheme.typography.bodyMedium)
            limited.forEach { (pkg, minutes) ->
                val used = usage.usedMs(pkg, today())
                Text("${appLabel(context, pkg)}: ${formatMinutes(used)} de $minutes min hoy")
            }
            Button(onClick = openApps) { Text("Poner límites") }
        }
    }
}
