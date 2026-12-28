package io.github.sergioliste364.step0

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.sergioliste364.step0.focus.withArticle
import io.github.sergioliste364.step0.limits.STRICT_WINDOW_MS
import io.github.sergioliste364.step0.limits.Strict
import io.github.sergioliste364.step0.limits.StrictPhase
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Date

/**
 * Filtro para los cambios de configuración: `gate(relaja) { cambio }`. Con el modo estricto cerrado,
 * un cambio que relaja no se aplica y sale la hoja para pedirlo.
 */
@Composable
fun strictGate(): (Boolean, () -> Unit) -> Unit {
    val context = LocalContext.current
    // null: aún no se ha leído. Hasta entonces no se deja relajar nada.
    val state by remember { Settings.strict(context) }.collectAsState(initial = null)
    var asking by rememberSaveable { mutableStateOf(false) }
    val strict = state
    if (asking && strict != null) StrictSheet(strict) { asking = false }
    return { loosens, change ->
        when (strict?.phase(System.currentTimeMillis())) {
            StrictPhase.OFF, StrictPhase.OPEN -> change()
            else -> if (loosens) asking = true else change()
        }
    }
}

/** Interruptor del panel. Encenderlo es inmediato; apagarlo también cuenta como relajar. */
@Composable
fun StrictPanel(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val strict by remember { Settings.strict(context) }.collectAsState(initial = Strict())
    val now by clock()
    val gate = strictGate()
    Panel(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Que cueste relajar los límites", style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
                Text(
                    when (strict.phase(now)) {
                        StrictPhase.OFF -> "Endurecer es inmediato. Relajar exige esperar media hora."
                        StrictPhase.LOCKED -> "Activado. Para relajar algo, espera media hora."
                        StrictPhase.WAITING -> "Podrás hacer cambios a ${timeText(strict.opensAtMs)}."
                        StrictPhase.OPEN -> "Cambios abiertos hasta ${timeText(strict.opensAtMs + STRICT_WINDOW_MS)}."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(12.dp))
            Toggle(strict.on, "Modo estricto", { on -> gate(!on) { scope.launch { Settings.editStrict(context) { Strict(on, emergencyMs = it.emergencyMs) } } } })
        }
    }
}

@Composable
private fun StrictSheet(strict: Strict, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val now by clock()
    val phase = strict.phase(now)
    BottomSheet(onDismiss) {
        Text(
            when (phase) {
                StrictPhase.WAITING -> "Ya queda menos"
                StrictPhase.OPEN, StrictPhase.OFF -> "Ya puedes hacer cambios"
                StrictPhase.LOCKED -> "Modo estricto activado"
            },
            style = MaterialTheme.typography.titleLarge,
            color = colors.onSurface,
        )
        Text(
            when (phase) {
                StrictPhase.WAITING -> "Podrás cambiarlo a ${timeText(strict.opensAtMs)}, durante 10 minutos."
                StrictPhase.OPEN, StrictPhase.OFF -> "Cierra esto y repite el cambio."
                StrictPhase.LOCKED -> "Este cambio relaja tus límites. Pídelo ahora y podrás hacerlo dentro de media hora, durante 10 minutos."
            },
            style = MaterialTheme.typography.bodyLarge,
            color = colors.onSurfaceVariant,
        )
        if (phase == StrictPhase.LOCKED) {
            PrimaryButton(
                "Pedir el cambio",
                { scope.launch { Settings.editStrict(context) { it.request(System.currentTimeMillis()) } } },
                Modifier.fillMaxWidth(),
            )
        } else {
            PrimaryButton("Vale", onDismiss, Modifier.fillMaxWidth())
        }
        if (phase == StrictPhase.LOCKED || phase == StrictPhase.WAITING) {
            if (strict.canUseEmergency(now)) {
                QuietButton(
                    "Es una emergencia (una vez por semana)",
                    { scope.launch { Settings.editStrict(context) { it.useEmergency(System.currentTimeMillis()) } } },
                    Modifier.fillMaxWidth(),
                )
            } else {
                Text(
                    "Ya has usado la salida de emergencia de esta semana.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
}

/** La hora, al segundo, para que los textos cambien solos. */
@Composable
private fun clock() = produceState(System.currentTimeMillis()) {
    while (true) {
        delay(1_000)
        value = System.currentTimeMillis()
    }
}

@Composable
private fun timeText(ms: Long): String = withArticle(DateFormat.getTimeFormat(LocalContext.current).format(Date(ms)))
