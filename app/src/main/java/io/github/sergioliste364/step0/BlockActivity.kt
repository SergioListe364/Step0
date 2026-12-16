package io.github.sergioliste364.step0

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.sergioliste364.step0.limits.formatMinutes

/** Pantalla que tapa una app bloqueada o con el límite de hoy agotado. */
class BlockActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val pkg = intent.getStringExtra(EXTRA_PKG).orEmpty()
        val limitReached = intent.getBooleanExtra(EXTRA_LIMIT_REACHED, false)
        val used = intent.getLongExtra(EXTRA_USED_MS, 0)
        val label = appLabel(this, pkg)

        setContent {
            MaterialTheme {
                BackHandler { goHome() }
                Surface(Modifier.fillMaxSize()) {
                    Column(
                        Modifier.fillMaxSize().padding(32.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            if (limitReached) "Has alcanzado tu límite de hoy" else "Esta app está bloqueada",
                            style = MaterialTheme.typography.headlineMedium,
                            textAlign = TextAlign.Center,
                        )
                        Text(label, style = MaterialTheme.typography.titleLarge)
                        if (limitReached) Text("Usado hoy: ${formatMinutes(used)}")
                        Button(onClick = ::goHome) { Text("Volver al inicio") }
                    }
                }
            }
        }
    }

    private fun goHome() {
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }

    companion object {
        const val EXTRA_PKG = "pkg"
        const val EXTRA_LIMIT_REACHED = "limit_reached"
        const val EXTRA_USED_MS = "used_ms"
    }
}
