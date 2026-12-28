package io.github.sergioliste364.step0

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.sergioliste364.step0.focus.FocusStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId

/** Guardar la configuración en un archivo y recuperarla. */
@Composable
fun BackupSection(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val gate = strictGate()
    // Copia leída y pendiente de confirmar.
    var pending by remember { mutableStateOf<Map<String, Any>?>(null) }

    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            val saved = runCatching { write(context, uri, exportBackup(context)) }.isSuccess
            toast(context, if (saved) resources.getString(R.string.backup_saved) else resources.getString(R.string.backup_save_failed))
        }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            pending = runCatching { read(context, uri) }.getOrNull()?.let(::decode)
            if (pending == null) toast(context, resources.getString(R.string.backup_not_step0))
        }
    }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(stringResource(R.string.backup_title))
        Panel {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    stringResource(R.string.backup_explain),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
                SecondaryButton(stringResource(R.string.backup_save), { save.launch("step0-${LocalDate.now()}.json") }, Modifier.fillMaxWidth())
                // Algunos gestores de archivos no reconocen el tipo de un .json.
                SecondaryButton(stringResource(R.string.backup_restore), { open.launch(arrayOf("*/*")) }, Modifier.fillMaxWidth())
            }
        }
    }

    pending?.let { values ->
        BottomSheet({ pending = null }) {
            Text(stringResource(R.string.backup_restore), Modifier.asHeading(), style = MaterialTheme.typography.titleLarge, color = colors.onSurface)
            Text(
                stringResource(R.string.backup_replace_explain),
                style = MaterialTheme.typography.bodyLarge,
                color = colors.onSurfaceVariant,
            )
            PrimaryButton(
                stringResource(R.string.backup_replace),
                {
                    pending = null
                    // Puede relajar límites: con el modo estricto cerrado no se aplica.
                    gate(true) {
                        scope.launch {
                            // Una sesión que no se puede cortar tampoco se corta cambiando su configuración.
                            val session = FocusStore.data(context).first().active(System.currentTimeMillis(), ZoneId.systemDefault())
                            if (session?.strict == true) {
                                toast(context, resources.getString(R.string.backup_wait_focus))
                                return@launch
                            }
                            val done = runCatching { importBackup(context, values) }.isSuccess
                            toast(context, if (done) resources.getString(R.string.backup_restored) else resources.getString(R.string.backup_restore_failed))
                        }
                    }
                },
                Modifier.fillMaxWidth(),
            )
            QuietButton(stringResource(R.string.backup_cancel), { pending = null }, Modifier.fillMaxWidth())
        }
    }
}

private suspend fun write(context: Context, uri: Uri, text: String) = withContext(Dispatchers.IO) {
    // "wt": si el archivo ya existía, no deben quedar restos al final.
    context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray()) }
}

/** Lee como mucho un byte más del límite: lo justo para que [decode] lo rechace. */
private suspend fun read(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
    context.contentResolver.openInputStream(uri)!!.use { input ->
        val buffer = ByteArray(BACKUP_MAX_BYTES + 1)
        var size = 0
        while (size < buffer.size) {
            val n = input.read(buffer, size, buffer.size - size)
            if (n < 0) break
            size += n
        }
        String(buffer, 0, size)
    }
}

private fun toast(context: Context, text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
