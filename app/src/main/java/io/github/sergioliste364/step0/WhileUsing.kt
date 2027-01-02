package io.github.sergioliste364.step0

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

private val stretchOptions = listOf(5, 15, 30, 60)

/** Lo que Step0 enseña con una app abierta: el aviso de rato largo y el contador. */
@Composable
fun WhileUsingPanel(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val stretch by remember { Settings.stretchMinutes(context) }.collectAsState(initial = 0)
    val counter by remember { Settings.counter(context) }.collectAsState(initial = false)
    val gate = strictGate()
    fun setStretch(minutes: Int) {
        // Apagarlo o espaciarlo más es relajar.
        gate(stretch > 0 && (minutes == 0 || minutes > stretch)) { scope.launch { Settings.setStretchMinutes(context, minutes) } }
    }
    Panel(modifier, padding = 4.dp) {
        SwitchRow(stringResource(R.string.home_stretch_title), stringResource(R.string.home_stretch_explain), stretch > 0) { setStretch(if (it) 15 else 0) }
        AnimatedVisibility(stretch > 0) {
            Segmented(
                stretchOptions.map { "$it min" },
                stretchOptions.indexOfFirst { it >= stretch }.coerceAtLeast(0),
                { setStretch(stretchOptions[it]) },
                Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
            )
        }
        Divider()
        SwitchRow(stringResource(R.string.home_counter_title), stringResource(R.string.home_counter_explain), counter) { on ->
            scope.launch { Settings.setCounter(context, on) }
        }
    }
}

@Composable
internal fun SwitchRow(title: String, body: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
            Text(body, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Toggle(checked, title, onChange)
    }
}
