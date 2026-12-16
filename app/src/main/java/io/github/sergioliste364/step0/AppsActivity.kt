package io.github.sergioliste364.step0

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.sergioliste364.step0.limits.BLOCKED
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Elegir por app: sin límite, bloqueada o límite diario. */
class AppsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { MaterialTheme { AppsScreen() } }
    }
}

@Composable
private fun AppsScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val apps by produceState(emptyList<AppInfo>()) {
        value = withContext(Dispatchers.IO) { launchableApps(context) }
    }
    val rules by remember { Settings.rules(context) }.collectAsState(initial = emptyMap())
    var query by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<AppInfo?>(null) }

    Scaffold { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
            Text("Apps", style = MaterialTheme.typography.headlineMedium)
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Buscar") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            )
            LazyColumn {
                items(apps.filter { it.label.contains(query, ignoreCase = true) }, key = { it.pkg }) { app ->
                    Column(Modifier.fillMaxWidth().clickable { editing = app }.padding(vertical = 12.dp)) {
                        Text(app.label, style = MaterialTheme.typography.bodyLarge)
                        Text(ruleText(rules[app.pkg]), style = MaterialTheme.typography.bodySmall)
                    }
                    HorizontalDivider()
                }
            }
        }
    }

    editing?.let { app ->
        RuleDialog(
            app = app,
            current = rules[app.pkg],
            onDismiss = { editing = null },
            onSave = { rule ->
                scope.launch { Settings.setRule(context, app.pkg, rule) }
                editing = null
            },
        )
    }
}

private val presets = listOf(5, 15, 30, 60, 120)

@Composable
private fun RuleDialog(app: AppInfo, current: Int?, onDismiss: () -> Unit, onSave: (Int?) -> Unit) {
    // "custom" = minutos escritos a mano
    var choice by remember { mutableStateOf(if (current == null || current == BLOCKED || current in presets) current?.toString() else "custom") }
    var custom by remember { mutableStateOf(if (choice == "custom") current.toString() else "") }

    val options = listOf(null to "Sin límite", BLOCKED.toString() to "Bloqueada") +
        presets.map { it.toString() to "$it min al día" } + ("custom" to "Personalizado")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(app.label) },
        text = {
            Column {
                options.forEach { (value, text) ->
                    Row(
                        Modifier.fillMaxWidth().clickable { choice = value },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = choice == value, onClick = { choice = value })
                        Text(text)
                    }
                }
                if (choice == "custom") {
                    OutlinedTextField(
                        value = custom,
                        onValueChange = { custom = it.filter(Char::isDigit).take(4) },
                        label = { Text("Minutos al día") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                    )
                }
            }
        },
        confirmButton = {
            val rule = if (choice == "custom") custom.toIntOrNull()?.takeIf { it > 0 } else choice?.toInt()
            TextButton(
                enabled = choice != "custom" || rule != null,
                onClick = { onSave(rule) },
            ) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
