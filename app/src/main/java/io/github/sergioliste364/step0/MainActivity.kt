package io.github.sergioliste364.step0

import android.content.Intent
import android.os.Bundle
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
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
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
import io.github.sergioliste364.step0.onboarding.OnboardingScreen
import io.github.sergioliste364.step0.onboarding.PermState
import io.github.sergioliste364.step0.onboarding.Permissions
import io.github.sergioliste364.step0.onboarding.Step
import io.github.sergioliste364.step0.onboarding.firstPending
import io.github.sergioliste364.step0.onboarding.missingPermission
import io.github.sergioliste364.step0.vertical.BlockedApp
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { Step0Theme { App() } }
    }
}

@Composable
private fun App() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val welcomeSeen by remember { Settings.flag(context, WELCOME) }.collectAsState(initial = null)
    val restrictedConfirmed by remember { Settings.flag(context, RESTRICTED) }.collectAsState(initial = false)
    var resumes by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        resumes++
        onPauseOrDispose {}
    }
    val seen = welcomeSeen ?: return // aún cargando
    val state = remember(seen, restrictedConfirmed, resumes) { Permissions.state(context, seen, restrictedConfirmed) }
    var onboarding by rememberSaveable { mutableStateOf(firstPending(state) != Step.DONE) }

    if (onboarding) {
        OnboardingScreen(
            state = state,
            onWelcomeSeen = { scope.launch { Settings.setFlag(context, WELCOME) } },
            onRestrictedConfirmed = { scope.launch { Settings.setFlag(context, RESTRICTED) } },
            onClose = { onboarding = false },
        )
    } else {
        HomeScreen(state, onFix = { onboarding = true })
    }
}

private const val WELCOME = "welcome_seen"
private const val RESTRICTED = "restricted_confirmed"

@Composable
private fun HomeScreen(state: PermState, onFix: () -> Unit) {
    Scaffold { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Step0", style = MaterialTheme.typography.headlineLarge)
            if (missingPermission(state)) MissingPermissionBanner(onFix)
            VerticalContentCard(state.accessibilityOn)
            LimitsCards()
        }
    }
}

@Composable
private fun MissingPermissionBanner(onFix: () -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Falta un permiso: Step0 no puede bloquear nada hasta que lo actives.",
                Modifier.weight(1f),
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            TextButton(onClick = onFix) { Text("Arreglar") }
        }
    }
}

@Composable
private fun VerticalContentCard(serviceOn: Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val blocked by remember { Settings.verticalBlocked(context) }.collectAsState(initial = emptySet())

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Contenido vertical", style = MaterialTheme.typography.titleMedium)
            Text(
                if (serviceOn) "Activo" else "En pausa: falta el permiso de accesibilidad",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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
